package dev.offbrandidiot.serverlogger.discord;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Reads config/mcmw-discord.properties, shared by AdminWatch and ServerLogger.
 * Creates a blank template the first time. Discord stays off until bot_token is filled in.
 */
public final class DiscordConfig {
    public static final String FILE_NAME = "mcmw-discord.properties";

    public final String botToken;
    public final String adminWatchChannelId;
    public final String serverChatChannelId;

    private DiscordConfig(String token, String admin, String chat) {
        this.botToken = token;
        this.adminWatchChannelId = admin;
        this.serverChatChannelId = chat;
    }

    public boolean hasToken() { return !botToken.isEmpty(); }

    public static DiscordConfig load(org.slf4j.Logger log) {
        Path file = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        Properties p = new Properties();
        try {
            if (!Files.exists(file)) {
                writeTemplate(file);
                log.info("Created {} - fill in your MCMW bot token and channel IDs, then restart.", file);
            }
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            }
        } catch (IOException e) {
            log.error("Could not read {}: {}", file, e.toString());
        }
        return new DiscordConfig(
                p.getProperty("bot_token", "").trim(),
                p.getProperty("admin_watch_channel_id", "").trim(),
                p.getProperty("server_chat_channel_id", "").trim());
    }

    private static void writeTemplate(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("""
                    # MCMW Discord bot settings - shared by AdminWatch and ServerLogger.
                    # Setup guide: https://github.com/OffbrandIdiot/AdminWatch#discord-setup
                    #
                    # KEEP THIS FILE PRIVATE. Anyone with the bot token controls your bot.

                    # The bot token from the Discord Developer Portal (Bot tab -> Reset Token)
                    bot_token=

                    # Right-click #admin-watch in Discord -> Copy Channel ID  (used by AdminWatch)
                    admin_watch_channel_id=

                    # Right-click #server-chat in Discord -> Copy Channel ID  (used by ServerLogger)
                    server_chat_channel_id=
                    """);
        }
    }
}
