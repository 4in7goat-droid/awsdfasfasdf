package dev.divinerealm.god;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shows a god's words on a player's hotbar (action bar): typed out letter by letter,
 * held while the player reads, then cleared. Long text is split into pages.
 */
final class ActionBarSpeaker {

    private final GodPlugin plugin;
    private final Map<UUID, BukkitTask> active = new HashMap<>();

    ActionBarSpeaker(GodPlugin plugin) {
        this.plugin = plugin;
    }

    void say(Player target, GodVoice voice, String text) {
        cancel(target.getUniqueId());

        FileConfiguration cfg = plugin.getConfig();
        int maxLine = Math.max(16, cfg.getInt("speech.max-line-length", 56));
        int typeTicks = Math.max(1, cfg.getInt("speech.type-ticks-per-char", 1));
        int holdBase = Math.max(0, cfg.getInt("speech.hold-base-ticks", 30));
        double holdPerChar = Math.max(0.0, cfg.getDouble("speech.hold-ticks-per-char", 1.0));

        int budget = voice.showName() ? Math.max(12, maxLine - voice.name().length() - 2) : maxLine;
        List<String> pages = paginate(text, budget);
        if (pages.isEmpty()) return;

        Run run = new Run(target.getUniqueId(), voice, pages, typeTicks, holdBase, holdPerChar);
        active.put(target.getUniqueId(), run.runTaskTimer(plugin, 0L, 1L));
    }

    private void cancel(UUID id) {
        BukkitTask old = active.remove(id);
        if (old != null) old.cancel();
    }

    static List<String> paginate(String text, int budget) {
        List<String> pages = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String raw : text.trim().split("\\s+")) {
            String word = raw;
            if (word.isEmpty()) continue;
            while (word.length() > budget) { // a single huge word: cut it
                if (cur.length() > 0) {
                    pages.add(cur.toString());
                    cur.setLength(0);
                }
                pages.add(word.substring(0, budget));
                word = word.substring(budget);
            }
            if (cur.length() == 0) {
                cur.append(word);
            } else if (cur.length() + 1 + word.length() <= budget) {
                cur.append(' ').append(word);
            } else {
                pages.add(cur.toString());
                cur.setLength(0);
                cur.append(word);
            }
        }
        if (cur.length() > 0) pages.add(cur.toString());
        return pages;
    }

    private final class Run extends BukkitRunnable {
        private final UUID id;
        private final GodVoice voice;
        private final List<String> pages;
        private final int typeTicks;
        private final int holdBase;
        private final double holdPerChar;

        private int index = 0;
        private int shown = 0;
        private int tick = 0;
        private int holdLeft = -1;

        Run(UUID id, GodVoice voice, List<String> pages, int typeTicks, int holdBase, double holdPerChar) {
            this.id = id;
            this.voice = voice;
            this.pages = pages;
            this.typeTicks = typeTicks;
            this.holdBase = holdBase;
            this.holdPerChar = holdPerChar;
        }

        @Override
        public void run() {
            Player p = Bukkit.getPlayer(id);
            if (p == null) {
                finish();
                return;
            }

            String page = pages.get(index);

            if (shown < page.length()) { // typing
                if (++tick >= typeTicks) {
                    tick = 0;
                    shown++;
                }
                p.sendActionBar(compose(page.substring(0, shown)));
                if (shown >= page.length()) {
                    holdLeft = holdBase + (int) Math.round(page.length() * holdPerChar);
                }
                return;
            }

            // holding: the action bar fades after ~3s, so refresh it every second
            if (holdLeft % 20 == 0) {
                p.sendActionBar(compose(page));
            }
            if (--holdLeft <= 0) {
                index++;
                shown = 0;
                tick = 0;
                if (index >= pages.size()) {
                    p.sendActionBar(Component.empty());
                    finish();
                }
            }
        }

        private Component compose(String visible) {
            Component c = Component.empty();
            if (voice.showName()) {
                c = c.append(Component.text(voice.name(), voice.nameColor()))
                        .append(Component.text(": ", NamedTextColor.DARK_GRAY));
            }
            return c.append(Component.text(visible, voice.textColor()));
        }

        private void finish() {
            BukkitTask mine = active.get(id);
            if (mine != null && mine.getTaskId() == getTaskId()) {
                active.remove(id);
            }
            cancel();
        }
    }
}
