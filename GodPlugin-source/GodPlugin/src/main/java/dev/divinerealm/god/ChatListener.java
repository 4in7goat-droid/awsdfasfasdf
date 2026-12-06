package dev.divinerealm.god;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Optional: lets gods hear typed chat too. Off by default (chat.enabled: false), because the
 * gods are meant to be talked to through voice chat.
 */
final class ChatListener implements Listener {

    private final GodPlugin plugin;
    private final GodManager manager;

    ChatListener(GodPlugin plugin, GodManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!plugin.getConfig().getBoolean("chat.enabled", false)) return;
        Player player = event.getPlayer();
        String text = PlainTextComponentSerializer.plainText().serialize(event.message());

        // chat events are async; do the rest on the main thread
        Bukkit.getScheduler().runTask(plugin, () -> manager.hear(player, text));
    }
}
