package dev.divinerealm.god;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/** Reads responses.yml: what each god sounds like and what it answers to. */
final class ResponseBook {

    private record Trigger(List<Pattern> patterns, List<String> replies) {
    }

    private record Entry(GodVoice voice, List<Trigger> triggers, List<String> fallback) {
    }

    private final Map<String, Entry> entries = new HashMap<>();
    /** the last line each god said to each player, so it never repeats itself twice in a row */
    private final Map<String, String> lastLine = new ConcurrentHashMap<>();

    ResponseBook(FileConfiguration yml) {
        for (String god : yml.getKeys(false)) {
            ConfigurationSection s = yml.getConfigurationSection(god);
            if (s == null) continue;

            GodVoice voice = new GodVoice(
                    s.getString("name", capitalize(god)),
                    color(s.getString("name-color"), NamedTextColor.WHITE),
                    color(s.getString("text-color"), NamedTextColor.WHITE),
                    s.getBoolean("show-name", true));

            List<Trigger> triggers = new ArrayList<>();
            for (Map<?, ?> m : s.getMapList("triggers")) {
                List<Pattern> patterns = new ArrayList<>();
                for (String kw : strings(m.get("keywords"))) {
                    String k = kw.trim().toLowerCase(Locale.ROOT);
                    if (k.isEmpty()) continue;
                    // whole word / phrase match, ignoring case
                    patterns.add(Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(k) + "(?![\\p{L}\\p{N}])"));
                }
                List<String> replies = strings(m.get("replies"));
                if (!patterns.isEmpty() && !replies.isEmpty()) {
                    triggers.add(new Trigger(patterns, replies));
                }
            }
            entries.put(god.toLowerCase(Locale.ROOT), new Entry(voice, triggers, s.getStringList("fallback")));
        }
    }

    GodVoice voice(String god) {
        Entry e = entries.get(god);
        return e != null ? e.voice() : new GodVoice(capitalize(god), NamedTextColor.WHITE, NamedTextColor.WHITE, true);
    }

    /** Picks what the god answers to a message. First matching trigger wins. */
    String reply(String god, String message, String playerName) {
        Entry e = entries.get(god);
        if (e == null) return "...";

        String lower = message.toLowerCase(Locale.ROOT);
        List<String> pool = e.fallback();
        outer:
        for (Trigger t : e.triggers()) {
            for (Pattern p : t.patterns()) {
                if (p.matcher(lower).find()) {
                    pool = t.replies();
                    break outer;
                }
            }
        }
        if (pool.isEmpty()) return "...";
        String key = god + "|" + playerName;
        String previous = lastLine.get(key);
        String line = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        if (pool.size() > 1) {
            for (int i = 0; i < 6 && line.equals(previous); i++) {
                line = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
            }
        }
        lastLine.put(key, line);
        return line.replace("{player}", playerName);
    }

    private static List<String> strings(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List<?> list) {
            for (Object item : list) out.add(String.valueOf(item));
        } else if (o instanceof String s) {
            out.add(s);
        }
        return out;
    }

    private static TextColor color(String s, TextColor fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        TextColor c = t.startsWith("#") ? TextColor.fromHexString(t) : NamedTextColor.NAMES.value(t.toLowerCase(Locale.ROOT));
        return c != null ? c : fallback;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
