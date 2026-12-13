package dev.offbrandidiot.serverlogger.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;

/**
 * Minimal Discord Gateway (websocket) client. Only job: receive new messages in one channel
 * and hand (author name, text) to the callback. Reconnects automatically.
 */
public final class DiscordGateway implements WebSocket.Listener {
    private static final String URL = "wss://gateway.discord.gg/?v=10&encoding=json";
    /** GUILD_MESSAGES (1<<9) + MESSAGE_CONTENT (1<<15) */
    private static final int INTENTS = (1 << 9) | (1 << 15);

    private final String token;
    private final String channelId;
    private final BiConsumer<String, String> onMessage;
    private final org.slf4j.Logger log;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ScheduledExecutorService sched = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MCMW-Discord-Gateway");
        t.setDaemon(true);
        return t;
    });
    private final StringBuilder buffer = new StringBuilder();
    private final AtomicBoolean reconnecting = new AtomicBoolean(false);

    private volatile WebSocket socket;
    private volatile ScheduledFuture<?> heartbeat;
    private volatile Integer lastSeq;
    private volatile boolean stopped;

    public DiscordGateway(String token, String channelId, BiConsumer<String, String> onMessage, org.slf4j.Logger log) {
        this.token = token;
        this.channelId = channelId;
        this.onMessage = onMessage;
        this.log = log;
    }

    public void start() {
        connect();
    }

    public void stop() {
        stopped = true;
        cancelHeartbeat();
        WebSocket ws = socket;
        if (ws != null) ws.sendClose(WebSocket.NORMAL_CLOSURE, "server stopping");
        sched.shutdownNow();
    }

    private void connect() {
        if (stopped) return;
        reconnecting.set(false);
        lastSeq = null;
        http.newWebSocketBuilder().buildAsync(URI.create(URL), this).exceptionally(e -> {
            log.warn("[ServerLogger] Could not connect to Discord: {}", e.toString());
            scheduleReconnect();
            return null;
        });
    }

    private void scheduleReconnect() {
        cancelHeartbeat();
        if (stopped || !reconnecting.compareAndSet(false, true)) return;
        try {
            sched.schedule(this::connect, 5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    private void cancelHeartbeat() {
        ScheduledFuture<?> hb = heartbeat;
        if (hb != null) hb.cancel(false);
    }

    private synchronized void sendJson(JsonObject o) {
        WebSocket ws = socket;
        if (ws == null) return;
        try {
            ws.sendText(o.toString(), true).join();
        } catch (Exception e) {
            log.debug("[ServerLogger] send failed: {}", e.toString());
        }
    }

    private void sendHeartbeat() {
        JsonObject o = new JsonObject();
        o.addProperty("op", 1);
        if (lastSeq == null) o.add("d", com.google.gson.JsonNull.INSTANCE);
        else o.addProperty("d", lastSeq);
        sendJson(o);
    }

    private void identify() {
        JsonObject props = new JsonObject();
        props.addProperty("os", "linux");
        props.addProperty("browser", "mcmw-serverlogger");
        props.addProperty("device", "mcmw-serverlogger");
        JsonObject d = new JsonObject();
        d.addProperty("token", token);
        d.addProperty("intents", INTENTS);
        d.add("properties", props);
        JsonObject o = new JsonObject();
        o.addProperty("op", 2);
        o.add("d", d);
        sendJson(o);
    }

    // ---------------- WebSocket.Listener ----------------

    @Override
    public void onOpen(WebSocket ws) {
        socket = ws;
        ws.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
        buffer.append(data);
        if (last) {
            String text = buffer.toString();
            buffer.setLength(0);
            try {
                handle(text);
            } catch (Exception e) {
                log.warn("[ServerLogger] Bad gateway message: {}", e.toString());
            }
        }
        ws.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
        socket = null;
        cancelHeartbeat();
        if (stopped) return null;
        switch (code) {
            case 4004 -> {
                log.error("[ServerLogger] Discord says the bot token is invalid. Fix bot_token in config/mcmw-discord.properties and restart.");
                return null;
            }
            case 4014 -> {
                log.error("[ServerLogger] 'Message Content Intent' is OFF. Turn it on: Discord Developer Portal -> MCMW -> Bot -> Privileged Gateway Intents, then restart.");
                return null;
            }
            default -> {
                log.info("[ServerLogger] Discord connection closed ({}), reconnecting...", code);
                scheduleReconnect();
            }
        }
        return null;
    }

    @Override
    public void onError(WebSocket ws, Throwable error) {
        socket = null;
        log.warn("[ServerLogger] Discord connection error: {}", error.toString());
        scheduleReconnect();
    }

    private void handle(String text) {
        JsonObject msg = JsonParser.parseString(text).getAsJsonObject();
        int op = msg.get("op").getAsInt();
        JsonElement s = msg.get("s");
        if (s != null && !s.isJsonNull()) lastSeq = s.getAsInt();

        switch (op) {
            case 10 -> { // HELLO
                long interval = msg.getAsJsonObject("d").get("heartbeat_interval").getAsLong();
                cancelHeartbeat();
                heartbeat = sched.scheduleAtFixedRate(this::sendHeartbeat, (long) (interval * Math.random()), interval, TimeUnit.MILLISECONDS);
                identify();
            }
            case 1 -> sendHeartbeat(); // server asked for a heartbeat now
            case 7, 9 -> { // RECONNECT / INVALID_SESSION
                WebSocket ws = socket;
                if (ws != null) ws.sendClose(4000, "reconnect");
                else scheduleReconnect();
            }
            case 0 -> dispatch(msg.get("t").getAsString(), msg.getAsJsonObject("d"));
            default -> { }
        }
    }

    private void dispatch(String type, JsonObject d) {
        if (type.equals("READY")) {
            log.info("[ServerLogger] Connected to Discord as {}.", d.getAsJsonObject("user").get("username").getAsString());
            return;
        }
        if (!type.equals("MESSAGE_CREATE")) return;
        if (!channelId.equals(d.get("channel_id").getAsString())) return;

        JsonObject author = d.getAsJsonObject("author");
        if (author.has("bot") && author.get("bot").getAsBoolean()) return; // ignore bots (incl. ourselves)
        if (d.has("webhook_id")) return;

        String name = author.get("username").getAsString();
        if (author.has("global_name") && !author.get("global_name").isJsonNull()) name = author.get("global_name").getAsString();
        if (d.has("member")) {
            JsonObject member = d.getAsJsonObject("member");
            if (member.has("nick") && !member.get("nick").isJsonNull()) name = member.get("nick").getAsString();
        }

        String content = d.get("content").getAsString();
        if (d.has("attachments") && d.getAsJsonArray("attachments").size() > 0) {
            content = content.isEmpty() ? "[attachment]" : content + " [attachment]";
        }
        if (content.isBlank()) return;
        if (content.length() > 256) content = content.substring(0, 253) + "...";
        onMessage.accept(name, content);
    }
}
