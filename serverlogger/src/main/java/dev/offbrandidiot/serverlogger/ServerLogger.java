package dev.offbrandidiot.serverlogger;

import com.mojang.logging.LogUtils;
import dev.offbrandidiot.serverlogger.discord.DiscordConfig;
import dev.offbrandidiot.serverlogger.discord.DiscordGateway;
import dev.offbrandidiot.serverlogger.discord.DiscordRest;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

/**
 * Two-way bridge between Minecraft chat and the #server-chat Discord channel, using the MCMW bot.
 * Minecraft -> Discord: chat, joins/leaves, deaths, server start/stop.
 * Discord -> Minecraft: messages typed in #server-chat show up in game chat.
 */
@Mod(ServerLogger.MOD_ID)
public final class ServerLogger {
    public static final String MOD_ID = "serverlogger";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static DiscordRest rest;
    private static DiscordGateway gateway;
    private static String channel = "";

    public ServerLogger(IEventBus modBus) {
        DiscordConfig cfg = DiscordConfig.load(LOGGER);
        if (!cfg.hasToken() || cfg.serverChatChannelId.isEmpty()) {
            LOGGER.warn("[ServerLogger] Not set up yet: fill in bot_token and server_chat_channel_id in config/{} and restart.", DiscordConfig.FILE_NAME);
            return;
        }
        channel = cfg.serverChatChannelId;
        rest = new DiscordRest(cfg.botToken, LOGGER);
        final String token = cfg.botToken;

        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            MinecraftServer server = e.getServer();
            rest.send(channel, "✅ **Server started**");
            gateway = new DiscordGateway(token, channel,
                    (name, text) -> server.execute(() -> fromDiscord(server, name, text)), LOGGER);
            gateway.start();
        });

        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> {
            if (gateway != null) gateway.stop();
            rest.sendAndWait(channel, "🛑 **Server stopped**");
            rest.shutdown();
        });

        NeoForge.EVENT_BUS.addListener((ServerChatEvent e) ->
                rest.send(channel, "**" + DiscordRest.escape(e.getUsername()) + "**: " + DiscordRest.escape(e.getRawText())));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) ->
                rest.send(channel, "📥 **" + DiscordRest.escape(e.getEntity().getGameProfile().getName()) + "** joined the server"));

        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) ->
                rest.send(channel, "📤 **" + DiscordRest.escape(e.getEntity().getGameProfile().getName()) + "** left the server"));

        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                rest.send(channel, "💀 " + DiscordRest.escape(p.getCombatTracker().getDeathMessage().getString()));
            }
        });
    }

    /** Show a Discord message in game chat. Runs on the server thread. */
    private static void fromDiscord(MinecraftServer server, String name, String text) {
        LOGGER.info("[Discord] {}: {}", name, text);
        Component msg = Component.literal("[Discord] ").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD)
                .append(Component.literal(name).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(": " + text).withStyle(ChatFormatting.WHITE));
        server.getPlayerList().broadcastSystemMessage(msg, false);
    }
}
