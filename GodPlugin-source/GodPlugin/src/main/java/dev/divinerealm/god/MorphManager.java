package dev.divinerealm.god;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Transformation;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /morph and /unmorph. A morphed player is made invisible (body, armor, held item and name tag)
 * and wears a smaller copy of the god: its picture pieces ride the player as passengers, so they
 * follow every step without any teleporting. The morph is remembered across relogs and restarts.
 */
final class MorphManager implements Listener {

    /** Passengers sit this far above a standing player's feet. */
    private static final double RIDER_ATTACH_Y = 1.8;
    private static final String TEAM_NAME = "godmorph";
    private static final EquipmentSlot[] GEAR = {
            EquipmentSlot.HAND, EquipmentSlot.OFF_HAND, EquipmentSlot.HEAD,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final class Active {
        final String god;
        final double size;
        final List<Display> pieces = new ArrayList<>();
        BukkitTask animation;
        BukkitTask keeper;
        boolean addedInvisibility;
        String previousTeam; // name of the team the player was in, null = none

        Active(String god, double size) {
            this.god = god;
            this.size = size;
        }
    }

    private final GodPlugin plugin;
    private final GodManager gods;
    private final NamespacedKey morphKey;
    private final File file;
    private final YamlConfiguration saved;
    private final Map<UUID, Active> active = new HashMap<>();

    MorphManager(GodPlugin plugin, GodManager gods) {
        this.plugin = plugin;
        this.gods = gods;
        this.morphKey = new NamespacedKey(plugin, "morph");
        this.file = new File(plugin.getDataFolder(), "morphs.yml");
        this.saved = YamlConfiguration.loadConfiguration(file);
    }

    // ------------------------------------------------------------------ commands

    boolean isMorphed(Player player) {
        return active.containsKey(player.getUniqueId());
    }

    /** Turns the player into the god (switching if already morphed). */
    boolean morph(Player target, String god, Double size) {
        if (!gods.isKnown(god)) return false;
        double blocks = size != null ? size : gods.defaultMorphScale();
        boolean ok = apply(target, god, blocks, true);
        if (ok) {
            saved.set("morphs." + target.getUniqueId(), null);
            saved.set("morphs." + target.getUniqueId() + ".god", god);
            saved.set("morphs." + target.getUniqueId() + ".size", blocks);
            save();
        }
        return ok;
    }

    /** Changes the size of a morphed player's costume. @return false if the player is not morphed */
    boolean resize(Player target, double blocks) {
        Active a = active.get(target.getUniqueId());
        if (a == null) return false;
        return morph(target, a.god, blocks);
    }

    /** God and size remembered for this player, or null. Understands the older "uuid: god" format. */
    private String savedGod(UUID id) {
        String v = saved.getString("morphs." + id + ".god");
        return v != null ? v : saved.getString("morphs." + id);
    }

    private double savedSize(UUID id) {
        return saved.getDouble("morphs." + id + ".size", gods.defaultMorphScale());
    }

    /** @return false when the player was not morphed */
    boolean unmorph(Player target) {
        UUID id = target.getUniqueId();
        boolean was = active.containsKey(id) || saved.contains("morphs." + id);
        if (!was) return false;

        Active a = active.get(id);
        if (a != null) {
            Location at = target.getLocation().add(0, 1, 0);
            strip(target);
            SummonRitual.blast(plugin, at, gods.colors(a.god), 3.0, 10, 3f);
        }
        saved.set("morphs." + id, null);
        save();
        return true;
    }

    /** Called when the plugin shuts down: take every costume off. */
    void shutdown() {
        for (UUID id : new ArrayList<>(active.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) strip(p);
        }
        active.clear();
    }

    // ------------------------------------------------------------------ building the costume

    private boolean apply(Player target, String god, double size, boolean withEffect) {
        strip(target);

        FileConfiguration cfg = plugin.getConfig();
        // blocks above the player's feet; grows and shrinks with the costume
        float height = (float) Math.max(0.9, cfg.getDouble("morph.height", 2.4) * size / gods.defaultMorphScale());
        GodModel model = gods.morphModel(god, (float) size, height - (float) RIDER_ATTACH_Y);

        ModelBuilder builder = new ModelBuilder();
        model.build(builder);

        Active a = new Active(god, size);
        Location at = target.getLocation();
        try {
            for (PieceDef def : builder.defs()) {
                Transformation initial = model.pose(def, new GodModel.Pose(0.0, 0f, 1f, 0f));
                Display d = gods.spawnPiece(at, model, def, initial, morphKey, god, false);
                a.pieces.add(d);
                target.addPassenger(d);
                target.hideEntity(plugin, d);   // you don't see your own costume, only others do
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().severe("Failed to morph " + target.getName() + " into " + god + ": " + ex);
            for (Display d : a.pieces) d.remove();
            return false;
        }

        // hide the real player
        if (!target.hasPotionEffect(PotionEffectType.INVISIBILITY)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                    PotionEffect.INFINITE_DURATION, 0, false, false, false));
            a.addedInvisibility = true;
        }
        hideNameTag(target, a);
        hideGear(target);

        // animate it
        List<UUID> ids = new ArrayList<>();
        for (Display d : a.pieces) ids.add(d.getUniqueId());
        int interval = Math.max(1, cfg.getInt("animation.update-ticks", 6));
        GodAnimator animator = new GodAnimator(model, builder.defs(), ids, target::getLocation, interval, 0.0,
                cfg.getDouble("animation.turn-speed", 70.0),
                cfg.getBoolean("aura.enabled", true) ? gods.colors(god) : null, size * 0.45);
        a.animation = animator.runTaskTimer(plugin, interval, interval);

        // keep it all in place
        UUID id = target.getUniqueId();
        a.keeper = new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                Player p = Bukkit.getPlayer(id);
                Active cur = active.get(id);
                if (p == null || cur != a) {
                    cancel();
                    return;
                }
                for (Display d : a.pieces) {
                    if (!d.isValid()) {   // chunk reloaded, or something removed it: rebuild everything
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            Player again = Bukkit.getPlayer(id);
                            if (again != null && active.get(id) == a) apply(again, god, size, false);
                        });
                        cancel();
                        return;
                    }
                    if (!p.getPassengers().contains(d)) {
                        p.addPassenger(d);
                    }
                }
                if (!p.hasPotionEffect(PotionEffectType.INVISIBILITY)) {   // drank milk, etc.
                    p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                            PotionEffect.INFINITE_DURATION, 0, false, false, false));
                    a.addedInvisibility = true;
                }
                if (runs++ % 2 == 0) hideGear(p);
            }
        }.runTaskTimer(plugin, 10L, 10L);

        active.put(id, a);

        if (withEffect) {
            SummonRitual.blast(plugin, at.clone().add(0, 1, 0), gods.colors(god), 3.0, 10, 3f);
        }
        return true;
    }

    /** Removes the costume and gives the player their body back. Does not forget the morph. */
    private void strip(Player target) {
        Active a = active.remove(target.getUniqueId());
        if (a == null) return;

        if (a.animation != null) a.animation.cancel();
        if (a.keeper != null) a.keeper.cancel();
        for (Display d : a.pieces) {
            if (d.isValid()) d.remove();
        }
        if (a.addedInvisibility) {
            target.removePotionEffect(PotionEffectType.INVISIBILITY);
        }
        restoreNameTag(target, a);
        showGear(target);
    }

    // ------------------------------------------------------------------ hiding the real player

    private void hideNameTag(Player p, Active a) {
        try {
            Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
            Team previous = sb.getEntryTeam(p.getName());
            a.previousTeam = previous == null ? null : previous.getName();

            Team team = sb.getTeam(TEAM_NAME);
            if (team == null) {
                team = sb.registerNewTeam(TEAM_NAME);
                team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
            }
            team.addEntry(p.getName());
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Could not hide the name tag of " + p.getName() + ": " + ex.getMessage());
        }
    }

    private void restoreNameTag(Player p, Active a) {
        try {
            Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
            Team team = sb.getTeam(TEAM_NAME);
            if (team != null) team.removeEntry(p.getName());
            if (a.previousTeam != null) {
                Team prev = sb.getTeam(a.previousTeam);
                if (prev != null) prev.addEntry(p.getName());
            }
        } catch (RuntimeException ignored) {
            // scoreboard went away, nothing to restore
        }
    }

    /** Tells everyone who can see the player that they hold and wear nothing. */
    private void hideGear(Player p) {
        ItemStack air = new ItemStack(Material.AIR);
        for (Player viewer : p.getTrackedBy()) {
            for (EquipmentSlot slot : GEAR) {
                viewer.sendEquipmentChange(p, slot, air);
            }
        }
    }

    private void showGear(Player p) {
        for (Player viewer : p.getTrackedBy()) {
            for (EquipmentSlot slot : GEAR) {
                viewer.sendEquipmentChange(p, slot, p.getInventory().getItem(slot));
            }
        }
    }

    // ------------------------------------------------------------------ events

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        String god = savedGod(p.getUniqueId());
        if (god == null) return;
        double size = savedSize(p.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) apply(p, god, size, false);
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        strip(event.getPlayer());   // the morph stays saved; it comes back when they rejoin
    }

    /** Teleporting knocks passengers off (and into another world they get left behind): rebuild. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player p = event.getPlayer();
        Active a = active.get(p.getUniqueId());
        if (a == null) return;
        String god = a.god;
        double size = a.size;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && active.containsKey(p.getUniqueId())) apply(p, god, size, false);
        }, 3L);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getPlayer();
        if (!plugin.getConfig().getBoolean("morph.remove-on-death", true)) return;
        if (!active.containsKey(p.getUniqueId())) return;
        strip(p);
        saved.set("morphs." + p.getUniqueId(), null);
        save();
    }

    private void save() {
        try {
            plugin.getDataFolder().mkdirs();
            saved.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save morphs.yml: " + ex.getMessage());
        }
    }
}
