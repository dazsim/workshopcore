package com.workshopcraft.workshopcore.machine;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Core's server settings, read from config/workshopcore-server.properties when the mod loads (written with defaults if
 * missing). Only the server reads them; nothing is synced to clients.
 */
public final class CoreConfig {
    public static final String FILE = "workshopcore-server.properties";
    private static final Logger LOG = LoggerFactory.getLogger("workshopcore");

    /** Window for judging foreign energy, in seconds (1-20). A side is not judged until its window has filled. */
    public static volatile int foreignWindowSeconds = 4;
    /** Headroom added to the LV and MV limits for foreign energy, in percent (0-100). */
    public static volatile int foreignHeadroomPercent = 25;
    /** Fallback when a core has not set its own overvoltage rule. Default BLOW. */
    private static volatile Overvoltage overvoltage = Overvoltage.BLOW;
    /** Global scale for radiation damage and max-health loss. Default 1.0. */
    private static volatile float radiationMultiplier = 1.0F;

    private CoreConfig() {
    }

    public static int foreignWindowTicks() {
        return foreignWindowSeconds * 20;
    }

    /** The server's overvoltage rule for cores that have not set their own. */
    public static Overvoltage overvoltage() {
        return overvoltage;
    }

    /** Reads dir/{@link #FILE}, clamping each value to its range, and writes the file back with every key. */
    public static void load(Path dir) {
        final Path file = dir.resolve(FILE);
        final Properties p = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException | IllegalArgumentException ignored) {
            }
        }
        foreignWindowSeconds = read(p, "foreignWindowSeconds", 4, 1, 20);
        foreignHeadroomPercent = read(p, "foreignHeadroomPercent", 25, 0, 100);
        overvoltage = readOvervoltage(p);
        radiationMultiplier = readFloat(p, "radiationMultiplier", 1.0F, 0.0F, 10.0F);
        try {
            Files.createDirectories(dir);
            try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                w.write("# Workshop Core server settings\n");
                w.write("# Energy from other mods' cables is judged per side on its average FE/t over this many seconds (1-20).\n");
                w.write("foreignWindowSeconds=" + foreignWindowSeconds + "\n");
                w.write("# Headroom on the LV (1000) and MV (8000) limits for that average, in percent (0-100).\n");
                w.write("foreignHeadroomPercent=" + foreignHeadroomPercent + "\n");
                w.write("# What a machine does when fed above its voltage if the core has not set its own rule: BLOW or REFUSE.\n");
                w.write("overvoltage=" + overvoltage.name() + "\n");
                w.write("# Scales Core radiation damage and max-health reduction. 1 is the default profile as written.\n");
                w.write("radiationMultiplier=" + radiationMultiplier + "\n");
            }
        } catch (IOException ignored) {
        }
    }

    /** Global radiation severity scale. 0 disables Core damage and max-health loss. */
    public static float radiationMultiplier() {
        return radiationMultiplier;
    }

    private static int read(Properties p, String key, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(p.getProperty(key, "").trim())));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float readFloat(Properties p, String key, float def, float min, float max) {
        try {
            return Math.max(min, Math.min(max, Float.parseFloat(p.getProperty(key, "").trim())));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Overvoltage readOvervoltage(Properties p) {
        final String raw = p.getProperty("overvoltage", "").trim();
        if (raw.isEmpty()) return Overvoltage.BLOW;
        try {
            return Overvoltage.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            LOG.warn("Invalid overvoltage '{}' in {}, using BLOW", raw, FILE);
            return Overvoltage.BLOW;
        }
    }
}
