package dev.offbrandidiot.adminwatch;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import dev.offbrandidiot.adminwatch.discord.DiscordConfig;
import dev.offbrandidiot.adminwatch.discord.DiscordRest;
import dev.offbrandidiot.adminwatch.discord.ReportingConfig;
import org.slf4j.Logger;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod(AdminWatch.MOD_ID)
public final class AdminWatch {
    public static final String MOD_ID = "adminwatch";
    public static final String SOURCE_URL = "https://github.com/OffbrandIdiot/AdminWatch";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** How long to wait after a player joins before showing the notice, so other mods' join messages appear first. 100 ticks = 5 seconds. */
    public static final int JOIN_NOTICE_DELAY_TICKS = 100;

    /** Players waiting for their join notice -> ticks left. */
    private static final Map<UUID, Integer> PENDING_NOTICES = new ConcurrentHashMap<>();

    /** Optional Discord logging to #admin-watch (null when not configured). */
    private static DiscordRest discord;
    private static String adminChannel = "";

    /** Which events to report (config/mcmw-reporting.properties). */
    public static ReportingConfig reporting;

    public AdminWatch(IEventBus modBus) {
        reporting = ReportingConfig.load(LOGGER);
        DiscordConfig cfg = DiscordConfig.load(LOGGER);
        if (cfg.hasToken() && !cfg.adminWatchChannelId.isEmpty()) {
            discord = new DiscordRest(cfg.botToken, LOGGER);
            adminChannel = cfg.adminWatchChannelId;
            LOGGER.info("[AdminWatch] Discord logging enabled.");
        } else {
            LOGGER.info("[AdminWatch] Discord logging off (no bot_token / admin_watch_channel_id in config/{}).", DiscordConfig.FILE_NAME);
        }
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { if (discord != null) discord.shutdown(); });
        NeoForge.EVENT_BUS.addListener(AdminWatch::onPlayerJoin);
        NeoForge.EVENT_BUS.addListener(AdminWatch::onPlayerLeave);
        NeoForge.EVENT_BUS.addListener(AdminWatch::onServerTick);
    }

    private static MutableComponent prefix() {
        return Component.literal("[AdminWatch] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    private static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PENDING_NOTICES.put(player.getUUID(), JOIN_NOTICE_DELAY_TICKS);
        }
    }

    private static void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING_NOTICES.remove(event.getEntity().getUUID());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING_NOTICES.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Integer>> it = PENDING_NOTICES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            int left = e.getValue() - 1;
            if (left > 0) { e.setValue(left); continue; }
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player != null) sendJoinNotice(player);
        }
    }

    private static void sendJoinNotice(ServerPlayer player) {
        MutableComponent link = Component.literal(SOURCE_URL).withStyle(Style.EMPTY
                .withColor(ChatFormatting.AQUA).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, SOURCE_URL))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Open the source code"))));
        player.sendSystemMessage(prefix()
                .append(Component.literal("This server runs AdminWatch. Every command typed by an operator or the console is announced to all players. Source: ").withStyle(ChatFormatting.YELLOW))
                .append(link));
    }

    /** True if this is the /stop command (with or without a slash). */
    public static boolean isStop(String cmd) {
        String c = cmd.trim().toLowerCase(Locale.ROOT);
        if (c.startsWith("/")) c = c.substring(1);
        return c.equals("stop") || c.startsWith("stop ");
    }

    /** True for /op and /deop - these change who has admin powers, so they get highlighted. */
    private static boolean isOpChange(String cmd) {
        String c = cmd.toLowerCase(Locale.ROOT);
        return c.startsWith("/op ") || c.startsWith("/deop ");
    }

    /** Broadcasts a manually-run privileged command to every player, the log, and Discord. Must be called on the server thread. */
    public static void announce(MinecraftServer server, String who, String command) {
        String cmd = command.startsWith("/") ? command : "/" + command;
        boolean opChange = isOpChange(cmd);
        LOGGER.info("[AdminWatch] {} ran: {}", who, cmd);

        MutableComponent msg = prefix();
        if (opChange) msg.append(Component.literal("OP CHANGE! ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        msg.append(Component.literal(who).withStyle(ChatFormatting.RED))
                .append(Component.literal(" ran: ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(cmd).withStyle(opChange ? ChatFormatting.RED : ChatFormatting.WHITE));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(msg);
        }

        if (discord != null) {
            String code = "`" + cmd.replace("`", "'") + "`";
            String line = opChange
                    ? "\uD83D\uDEA8 **OP CHANGE** \u2014 **" + DiscordRest.escape(who) + "** ran " + code
                    : "**" + DiscordRest.escape(who) + "** ran " + code;
            discord.send(adminChannel, line);
        }
    }
}
