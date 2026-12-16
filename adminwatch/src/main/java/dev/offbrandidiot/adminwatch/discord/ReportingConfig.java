package dev.offbrandidiot.adminwatch.discord;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Reads config/mcmw-reporting.properties, shared by AdminWatch and ServerLogger.
 * Decides which events get reported. Everything is reported unless turned off here.
 */
public final class ReportingConfig {
    public static final String FILE_NAME = "mcmw-reporting.properties";

    /** ServerLogger: post "Server started" to #server-chat. */
    public final boolean reportServerStart;
    /** ServerLogger: post "Server stopped" to #server-chat. */
    public final boolean reportServerStop;
    /** AdminWatch: announce the console running /stop. */
    public final boolean reportConsoleStop;

    private ReportingConfig(Properties p) {
        reportServerStart = bool(p, "report_server_start");
        reportServerStop = bool(p, "report_server_stop");
        reportConsoleStop = bool(p, "report_console_stop");
    }

    private static boolean bool(Properties p, String key) {
        return !p.getProperty(key, "true").trim().equalsIgnoreCase("false");
    }

    public static ReportingConfig load(org.slf4j.Logger log) {
        Path file = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        Properties p = new Properties();
        try {
            if (!Files.exists(file)) writeTemplate(file);
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            }
        } catch (IOException e) {
            log.error("Could not read {}: {}", file, e.toString());
        }
        return new ReportingConfig(p);
    }

    private static void writeTemplate(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write("""
                    # MCMW reporting settings - shared by AdminWatch and ServerLogger.
                    # true = report it, false = stay quiet. Restart the server after changing.

                    # ServerLogger: post "Server started" in #server-chat
                    report_server_start=true

                    # ServerLogger: post "Server stopped" in #server-chat
                    report_server_stop=true

                    # AdminWatch: announce when the server console runs /stop (in game and #admin-watch)
                    report_console_stop=true
                    """);
        }
    }
}
