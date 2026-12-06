package dev.divinerealm.god;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Offers the texture pack to players when they join (if resource-pack.url is set). */
final class JoinListener implements Listener {

    private final GodPlugin plugin;
    private final GodManager manager;

    JoinListener(GodPlugin plugin, GodManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> manager.sendPack(player), 40L);
    }
}
