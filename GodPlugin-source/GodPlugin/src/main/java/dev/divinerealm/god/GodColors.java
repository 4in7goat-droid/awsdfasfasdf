package dev.divinerealm.god;

import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;
import java.util.Map;

/** The two colors a god's particles use. Defaults match the artwork; override in config.yml (colors:). */
record GodColors(Color primary, Color secondary) {

    private static final Map<String, int[]> DEFAULTS = Map.of(
            "envy", new int[]{0x2EE65A, 0xC2FFD0},
            "greed", new int[]{0xFFC21A, 0xFFF3B0},
            "wrath", new int[]{0xE0182D, 0xFF8A5C},
            "lust", new int[]{0xFF2FA8, 0xFFB8E8},
            "gluttony", new int[]{0xFF8A1F, 0xFFD9A0},
            "pride", new int[]{0xB45CFF, 0xFFD54D},
            "sloth", new int[]{0x8C6BFF, 0xD6CCFF});

    static GodColors of(String god, FileConfiguration cfg) {
        int[] d = DEFAULTS.getOrDefault(god.toLowerCase(Locale.ROOT), new int[]{0xFFFFFF, 0xCCCCCC});
        Color primary = Color.fromRGB(d[0]);
        Color secondary = Color.fromRGB(d[1]);

        ConfigurationSection sec = cfg.getConfigurationSection("colors." + god);
        if (sec != null) {
            primary = parse(sec.getString("primary"), primary);
            secondary = parse(sec.getString("secondary"), secondary);
        }
        return new GodColors(primary, secondary);
    }

    private static Color parse(String hex, Color fallback) {
        if (hex == null) return fallback;
        String h = hex.trim();
        if (h.startsWith("#")) h = h.substring(1);
        try {
            return Color.fromRGB(Integer.parseInt(h, 16) & 0xFFFFFF);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
