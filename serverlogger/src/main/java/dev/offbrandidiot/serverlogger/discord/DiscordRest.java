package dev.offbrandidiot.serverlogger.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Posts messages to Discord channels as the bot, one at a time on a background thread (respects rate limits). */
public final class DiscordRest {
    private final String token;
    private final org.slf4j.Logger log;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ExecutorService queue = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MCMW-Discord-Sender");
        t.setDaemon(true);
        return t;
    });

    public DiscordRest(String token, org.slf4j.Logger log) {
        this.token = token;
        this.log = log;
    }

    /** Queue a message; returns immediately. */
    public void send(String channelId, String content) {
        if (channelId == null || channelId.isEmpty()) return;
        queue.submit(() -> post(channelId, content));
    }

    /** Send and wait up to 5 seconds (used when the server is shutting down). */
    public void sendAndWait(String channelId, String content) {
        if (channelId == null || channelId.isEmpty()) return;
        try {
            queue.submit(() -> post(channelId, content)).get(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    private void post(String channelId, String content) {
        if (content.length() > 2000) content = content.substring(0, 1997) + "...";
        JsonObject body = new JsonObject();
        body.addProperty("content", content);
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray()); // never ping @everyone / roles / users
        body.add("allowed_mentions", mentions);

        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create("https://discord.com/api/v10/channels/" + channelId + "/messages"))
                        .timeout(Duration.ofSeconds(15))
                        .header("Authorization", "Bot " + token)
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "DiscordBot (https://github.com/OffbrandIdiot/AdminWatch, 1.0)")
                        .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                        .build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                int code = res.statusCode();
                if (code == 429) {
                    double wait = JsonParser.parseString(res.body()).getAsJsonObject().get("retry_after").getAsDouble();
                    Thread.sleep((long) (wait * 1000) + 250);
                    continue;
                }
                if (code == 401) log.error("[MCMW] Discord rejected the bot token. Check bot_token in config/mcmw-discord.properties.");
                else if (code == 403) log.error("[MCMW] The bot can't post in channel {}. Give it View Channel + Send Messages there.", channelId);
                else if (code == 404) log.error("[MCMW] Discord channel {} not found. Check the channel ID in config/mcmw-discord.properties.", channelId);
                else if (code >= 300) log.warn("[MCMW] Discord returned {}: {}", code, res.body());
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("[MCMW] Could not reach Discord: {}", e.toString());
                return;
            }
        }
    }

    /** Escape Discord markdown so player names/messages show literally. */
    public static String escape(String s) {
        return s.replaceAll("([\\\\*_~`|>])", "\\\\$1");
    }

    public void shutdown() {
        queue.shutdown();
    }
}
