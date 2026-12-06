package dev.divinerealm.god;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public final class GodManager {

    public enum SpawnResult { SPAWNED, RITUAL_STARTED, ALREADY_EXISTS, PENDING, UNKNOWN, FAILED }

    /** The seven gods. The name is what you type in /god. */
    private static final Set<String> GODS = new LinkedHashSet<>(
            List.of("envy", "greed", "wrath", "lust", "gluttony", "pride", "sloth"));

    private record Running(GodAnimator animator, BukkitTask task) {
    }

    private final GodPlugin plugin;
    private final NamespacedKey godKey;
    private final Map<String, Running> animators = new HashMap<>();
    /** gods whose summoning ritual is still going on */
    private final Map<String, SummonRitual> pending = new HashMap<>();
    private final File dataFile;
    private final YamlConfiguration data;
    private final ActionBarSpeaker speaker;
    private ResponseBook book;

    GodManager(GodPlugin plugin) {
        this.plugin = plugin;
        this.godKey = new NamespacedKey(plugin, "god");
        this.dataFile = new File(plugin.getDataFolder(), "gods.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
        this.speaker = new ActionBarSpeaker(plugin);
        this.book = loadBook();
    }

    // ---------------------------------------------------------------- lookups

    public Set<String> godNames() {
        return GODS;
    }

    public boolean isKnown(String name) {
        return GODS.contains(name);
    }

    public boolean exists(String name) {
        return data.contains("gods." + name);
    }

    /** layered (real 3D models, default), textures (one flat picture) or blocks (vanilla blocks, no pack). */
    private String currentMode() {
        String m = plugin.getConfig().getString("appearance", "layered").toLowerCase(Locale.ROOT);
        return switch (m) {
            case "blocks" -> "blocks";
            case "textures" -> "textures";
            default -> "layered";
        };
    }

    /** Default width in blocks of a god (config texture-scale). */
    double defaultScale() {
        return Math.max(0.5, plugin.getConfig().getDouble("texture-scale", 11.0));
    }

    /** The width a spawned god was given (or the default). */
    public double scaleOf(String god) {
        return data.getDouble("gods." + god + ".scale", defaultScale());
    }

    /** How high the center floats for a given width: the configured height, scaled with the size. */
    private double heightFor(String god, String mode, double scale) {
        double base = plugin.getConfig().getDouble("heights." + god, mode.equals("blocks") ? 3.2 : 5.2);
        return base * scale / defaultScale();
    }

    private GodModel modelFor(String god, String mode) {
        return modelFor(god, mode, defaultScale());
    }

    private GodModel modelFor(String god, String mode, double blocks) {
        FileConfiguration cfg = plugin.getConfig();
        float scale = (float) blocks;

        if (mode.equals("layered")) {
            double height = heightFor(god, mode, blocks);
            LayerModel m = LayerModel.load(plugin, god, scale, height, true, 0, 0f);
            if (m != null) return m;
            plugin.getLogger().warning("No layer data for " + god + ", using the flat picture instead.");
            mode = "textures";
        }
        if (mode.equals("textures")) {
            double height = heightFor(god, mode, blocks);
            return new SpriteModel("godplugin:" + god, scale, height);
        }
        double height = cfg.getDouble("heights." + god, 3.2);
        return new SeraphModel(SeraphModel.paletteFor(god), height);
    }

    /** The small version of a god that a morphed player wears. It rides the player, always facing the viewer. */
    GodModel morphModel(String god, float scale, float yOffset) {
        LayerModel m = LayerModel.load(plugin, god, scale, 0.0, false, 0, yOffset);
        if (m != null) return m;
        return new SpriteModel("godplugin:" + god, scale, 0.0);
    }

    /** Default width in blocks of a morph costume (config morph.scale). */
    double defaultMorphScale() {
        return Math.max(0.3, plugin.getConfig().getDouble("morph.scale", 4.5));
    }

    /** Smallest and biggest size accepted anywhere (blocks wide). */
    static final double MIN_SIZE = 0.5;
    static final double MAX_SIZE = 80.0;

    /**
     * Reads a size typed by a person: "6" = 6 blocks wide, "x2" or "2x" = twice the default.
     * @return blocks, or null if it can't be read / is out of range
     */
    static Double parseSize(String text, double defaultBlocks) {
        String t = text.trim().toLowerCase(Locale.ROOT);
        try {
            double v;
            if (t.startsWith("x")) v = Double.parseDouble(t.substring(1)) * defaultBlocks;
            else if (t.endsWith("x")) v = Double.parseDouble(t.substring(0, t.length() - 1)) * defaultBlocks;
            else v = Double.parseDouble(t);
            if (Double.isNaN(v) || v < MIN_SIZE || v > MAX_SIZE) return null;
            return v;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    GodColors colors(String god) {
        return GodColors.of(god, plugin.getConfig());
    }

    // ---------------------------------------------------------------- talking

    private Location centerOf(String god) {
        ConfigurationSection sec = data.getConfigurationSection("gods." + god);
        if (sec == null) return null;
        World world = Bukkit.getWorld(sec.getString("world", ""));
        if (world == null) return null;
        return new Location(world, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"));
    }

    /** Is any spawned god close enough to hear this player? (Main thread.) */
    boolean godCanHear(Player player) {
        return pickGod(player, "") != null;
    }

    /**
     * Somebody said something near the gods (through voice chat, or chat if you turned that on).
     * Of the gods within listen-radius, the one named in the message answers, otherwise the
     * nearest one. Out of range = silence. Must run on the main thread.
     */
    void hear(Player player, String message) {
        String god = pickGod(player, message);
        if (god == null) return;

        Running run = animators.get(god);
        if (run != null) run.animator().excite();

        if (plugin.getConfig().getBoolean("voice.log-heard", true)) {
            plugin.getLogger().info(player.getName() + " said to " + god + ": " + message);
        }

        String reply = book.reply(god, message, player.getName());
        GodVoice voice = book.voice(god);
        long delay = Math.max(0L, plugin.getConfig().getLong("speech.reply-delay-ticks", 20L));

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && exists(god)) {
                speaker.say(player, voice, reply);
            }
        }, delay);
    }

    private String pickGod(Player player, String message) {
        double radius = plugin.getConfig().getDouble("listen-radius", 48.0);
        String lower = message.toLowerCase(Locale.ROOT);

        ConfigurationSection gods = data.getConfigurationSection("gods");
        if (gods == null) return null;

        String nearest = null;
        double nearestDist = Double.MAX_VALUE;
        String named = null;
        double namedDist = Double.MAX_VALUE;

        for (String god : gods.getKeys(false)) {
            Location center = centerOf(god);
            if (center == null || !center.getWorld().equals(player.getWorld())) continue;

            double dist = center.distance(player.getLocation());
            if (dist > radius) continue;

            if (dist < nearestDist) {
                nearest = god;
                nearestDist = dist;
            }
            if (mentions(lower, god) && dist < namedDist) {
                named = god;
                namedDist = dist;
            }
        }
        return named != null ? named : nearest;
    }

    private static boolean mentions(String lower, String god) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(god) + "(?![\\p{L}\\p{N}])")
                .matcher(lower).find();
    }

    /** /god <name> say <text>: works whether or not the god is spawned. @return how many players saw it */
    public int say(String god, CommandSender sender, String text) {
        List<Player> audience = sayAudience(god, sender);
        GodVoice voice = book.voice(god);
        for (Player p : audience) {
            speaker.say(p, voice, text);
        }
        Running run = animators.get(god);
        if (run != null) run.animator().excite();
        return audience.size();
    }

    private List<Player> sayAudience(String god, CommandSender sender) {
        String mode = plugin.getConfig().getString("say-audience", "sender").toLowerCase(Locale.ROOT);

        if (mode.equals("all")) {
            return new ArrayList<>(Bukkit.getOnlinePlayers());
        }
        if (mode.equals("nearby")) {
            Location at = centerOf(god);
            if (at != null) {
                double radius = plugin.getConfig().getDouble("say-nearby-radius", 32.0);
                List<Player> near = new ArrayList<>(at.getWorld().getNearbyPlayers(at, radius));
                if (!near.isEmpty()) return near;
            }
        }

        // default ("sender"), and the fallback for "nearby"
        if (sender instanceof Player p) return List.of(p);
        Location at = centerOf(god);
        if (at != null) {
            List<Player> near = new ArrayList<>(at.getWorld().getNearbyPlayers(at, 32.0));
            if (!near.isEmpty()) return near;
        }
        return List.of();
    }

    // ---------------------------------------------------------------- config / pack

    /** Re-reads config.yml and responses.yml. */
    void reload() {
        plugin.reloadConfig();
        this.book = loadBook();
    }

    private ResponseBook loadBook() {
        File file = new File(plugin.getDataFolder(), "responses.yml");
        if (!file.exists()) {
            plugin.saveResource("responses.yml", false);
        }
        return new ResponseBook(YamlConfiguration.loadConfiguration(file));
    }

    /** Offers the player the texture pack from config.yml (resource-pack.url). */
    boolean sendPack(Player player) {
        FileConfiguration cfg = plugin.getConfig();
        String url = cfg.getString("resource-pack.url", "").trim();
        if (url.isEmpty() || currentMode().equals("blocks") || !player.isOnline()) return false;

        String sha1 = cfg.getString("resource-pack.sha1", "").trim();
        boolean required = cfg.getBoolean("resource-pack.required", false);
        String prompt = cfg.getString("resource-pack.prompt", "").trim();
        player.setResourcePack(url, sha1.isEmpty() ? null : sha1, required,
                prompt.isEmpty() ? null : Component.text(prompt));
        return true;
    }

    // ---------------------------------------------------------------- spawning

    /** Called on startup: gods already in the world start moving again. */
    void resumeAll() {
        ConfigurationSection gods = data.getConfigurationSection("gods");
        if (gods == null) return;

        for (String name : gods.getKeys(false)) {
            ConfigurationSection sec = gods.getConfigurationSection(name);
            if (!isKnown(name) || sec == null) continue;

            World world = Bukkit.getWorld(sec.getString("world", ""));
            if (world == null) continue;

            // rebuild the same model the god was spawned with (older saves were block gods)
            GodModel model = modelFor(name, sec.getString("mode", "blocks"), sec.getDouble("scale", defaultScale()));
            ModelBuilder builder = new ModelBuilder();
            model.build(builder);

            List<UUID> ids = new ArrayList<>();
            for (String s : sec.getStringList("entities")) {
                try {
                    ids.add(UUID.fromString(s));
                } catch (IllegalArgumentException ignored) {
                    // bad uuid in the file, skip it
                }
            }
            if (ids.size() != builder.defs().size()) {
                plugin.getLogger().warning(name + " in gods.yml doesn't match its model; "
                        + "it won't animate. Run /god kill " + name + " and summon it again.");
                continue;
            }

            Location center = new Location(world, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"));
            startAnimation(name, model, center, builder.defs(), ids, 0.0);
        }
    }

    /**
     * /god spawn: starts the summoning ritual (particles spin for summon.duration-ticks, then explode
     * and the god appears). With summon.ritual: false the god appears at once.
     * feet = the ground point under the spot where the god will appear.
     */
    public SpawnResult summon(String name, Location feet, Player summoner, Double size) {
        if (!isKnown(name)) return SpawnResult.UNKNOWN;
        if (exists(name)) return SpawnResult.ALREADY_EXISTS;
        if (pending.containsKey(name)) return SpawnResult.PENDING;

        FileConfiguration cfg = plugin.getConfig();
        int ticks = cfg.getInt("summon.duration-ticks", 200);
        if (!cfg.getBoolean("summon.ritual", true) || ticks <= 0) {
            return spawnNow(name, feet, true, size);
        }

        double blocks = size != null ? size : defaultScale();
        GodModel model = modelFor(name, currentMode(), blocks);
        Location center = feet.clone().add(0, model.centerHeight(), 0);
        double radius = cfg.getDouble("summon.radius", 5.0) * blocks / defaultScale();

        SummonRitual ritual = new SummonRitual(plugin, center, colors(name), ticks, radius, () -> {
            pending.remove(name);
            SpawnResult result = spawnNow(name, feet, true, size);
            if (summoner != null && summoner.isOnline()) {
                if (result == SpawnResult.SPAWNED) {
                    summoner.sendMessage(Component.text(capitalize(name) + " has awakened.", NamedTextColor.GREEN));
                } else {
                    summoner.sendMessage(Component.text("The ritual failed (see console).", NamedTextColor.RED));
                }
            }
        });
        pending.put(name, ritual);
        ritual.start();
        return SpawnResult.RITUAL_STARTED;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Puts the god into the world right now. */
    private SpawnResult spawnNow(String name, Location feet, boolean popIn, Double size) {
        if (exists(name)) return SpawnResult.ALREADY_EXISTS;

        String mode = currentMode();
        double blocks = size != null ? size : defaultScale();
        GodModel model = modelFor(name, mode, blocks);

        Location center = feet.clone().add(0, model.centerHeight(), 0);
        center.setYaw(0f);   // the pieces are posed through their transformations, not the entity's yaw
        center.setPitch(0f);

        FileConfiguration cfg = plugin.getConfig();
        boolean animate = cfg.getBoolean("animation.enabled", true);
        double intro = popIn && animate ? cfg.getDouble("summon.pop-in-seconds", 1.6) : 0.0;
        float grow = intro > 0.0 ? 0f : 1f;

        ModelBuilder builder = new ModelBuilder();
        List<Display> spawned = new ArrayList<>();
        try {
            model.build(builder);
            for (PieceDef def : builder.defs()) {
                Transformation initial = model.pose(def, new GodModel.Pose(0.0, 0f, grow, 0f));
                spawned.add(spawnPiece(center, model, def, initial, godKey, name, true));
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().severe("Failed to build " + name + ": " + ex);
            for (Display d : spawned) d.remove();
            return SpawnResult.FAILED;
        }

        List<UUID> ids = new ArrayList<>();
        List<String> idStrings = new ArrayList<>();
        for (Display d : spawned) {
            ids.add(d.getUniqueId());
            idStrings.add(d.getUniqueId().toString());
        }

        String base = "gods." + name + ".";
        data.set(base + "world", center.getWorld().getName());
        data.set(base + "x", center.getX());
        data.set(base + "y", center.getY());
        data.set(base + "z", center.getZ());
        data.set(base + "mode", mode);
        data.set(base + "scale", blocks);
        data.set(base + "entities", idStrings);
        save();

        startAnimation(name, model, center, builder.defs(), ids, intro);
        return SpawnResult.SPAWNED;
    }

    /**
     * Spawns one display entity for a piece. Used for gods and for the costume a morphed player wears.
     *
     * @param tagKey key stored on the entity so it can be found again
     */
    Display spawnPiece(Location at, GodModel model, PieceDef def, Transformation initial,
                       NamespacedKey tagKey, String tag, boolean persistent) {
        if (def.itemModel() != null) {
            ItemStack stack = new ItemStack(Material.PAPER);
            NamespacedKey itemModel = NamespacedKey.fromString(def.itemModel());
            stack.editMeta(meta -> meta.setItemModel(itemModel));
            return at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setItemStack(stack);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setBillboard(model.billboard());
                common(d, def, initial, tagKey, tag, persistent);
            });
        }

        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setBlock(def.material().createBlockData());
            common(d, def, initial, tagKey, tag, persistent);
        });
    }

    private void common(Display d, PieceDef def, Transformation initial, NamespacedKey tagKey, String tag,
                        boolean persistent) {
        d.setTransformation(initial);
        d.setViewRange(3.0f);
        d.setPersistent(persistent);
        if (def.layer() != null) {
            int dim = def.layer().dim();
            d.setBrightness(new Display.Brightness(dim, dim));
        } else if (def.glow()) {
            d.setBrightness(new Display.Brightness(15, 15));
        }
        d.getPersistentDataContainer().set(tagKey, PersistentDataType.STRING, tag);
    }

    private void startAnimation(String name, GodModel model, Location center,
                                List<PieceDef> defs, List<UUID> ids, double introSeconds) {
        stopAnimation(name);
        FileConfiguration cfg = plugin.getConfig();
        if (!cfg.getBoolean("animation.enabled", true)) return;
        int interval = Math.max(1, cfg.getInt("animation.update-ticks", 6));
        double turn = cfg.getDouble("animation.turn-speed", 70.0);
        GodColors aura = cfg.getBoolean("aura.enabled", true) ? colors(name) : null;
        double auraRadius = scaleOf(name) * 0.42;
        GodAnimator animator = new GodAnimator(model, defs, ids, () -> center, interval, introSeconds, turn, aura, auraRadius);
        animators.put(name, new Running(animator, animator.runTaskTimer(plugin, interval, interval)));
    }

    private void stopAnimation(String name) {
        Running run = animators.remove(name);
        if (run != null) run.task().cancel();
    }

    public enum ResizeResult { OK, NOT_SPAWNED, UNSUPPORTED, FAILED }

    /** Makes a spawned god bigger or smaller right away, keeping it standing on the same spot. */
    public ResizeResult resize(String name, double blocks) {
        ConfigurationSection sec = data.getConfigurationSection("gods." + name);
        Location old = centerOf(name);
        if (sec == null || old == null) return ResizeResult.NOT_SPAWNED;

        String mode = sec.getString("mode", "blocks");
        if (mode.equals("blocks")) return ResizeResult.UNSUPPORTED;

        double oldScale = sec.getDouble("scale", defaultScale());
        double feetY = old.getY() - heightFor(name, mode, oldScale);
        GodModel model = modelFor(name, mode, blocks);
        Location center = new Location(old.getWorld(), old.getX(), feetY + model.centerHeight(), old.getZ());

        ModelBuilder builder = new ModelBuilder();
        model.build(builder);
        List<UUID> ids = new ArrayList<>();
        for (String s : sec.getStringList("entities")) {
            try {
                ids.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
                // bad uuid in the file
            }
        }
        if (ids.size() != builder.defs().size()) return ResizeResult.FAILED;

        old.getWorld().getChunkAt(center);   // make sure its entities can be reached
        for (int i = 0; i < ids.size(); i++) {
            Entity e = Bukkit.getEntity(ids.get(i));
            if (!(e instanceof Display d)) return ResizeResult.FAILED;
            d.teleport(center);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(0);
            d.setTransformation(model.pose(builder.defs().get(i), new GodModel.Pose(0.0, 0f, 1f, 0f)));
        }

        data.set("gods." + name + ".scale", blocks);
        data.set("gods." + name + ".x", center.getX());
        data.set("gods." + name + ".y", center.getY());
        data.set("gods." + name + ".z", center.getZ());
        save();
        startAnimation(name, model, center, builder.defs(), ids, 0.0);
        return ResizeResult.OK;
    }

    /** @return how many entities were removed (0 = nothing found) */
    public int kill(String name) {
        int removed = 0;

        SummonRitual ritual = pending.remove(name);
        if (ritual != null) {
            ritual.cancel();
            removed++;
        }

        stopAnimation(name);

        ConfigurationSection sec = data.getConfigurationSection("gods." + name);
        if (sec != null) {
            World world = Bukkit.getWorld(sec.getString("world", ""));
            if (world != null) {
                // Load the chunks around the god so its entities can be reached.
                int cx = ((int) Math.floor(sec.getDouble("x"))) >> 4;
                int cz = ((int) Math.floor(sec.getDouble("z"))) >> 4;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        world.getChunkAt(cx + dx, cz + dz);
                    }
                }
            }
            for (String s : sec.getStringList("entities")) {
                try {
                    Entity e = Bukkit.getEntity(UUID.fromString(s));
                    if (e != null && e.isValid()) {
                        e.remove();
                        removed++;
                    }
                } catch (IllegalArgumentException ignored) {
                    // bad uuid in the file, skip it
                }
            }
        }

        // Safety net: sweep loaded chunks for anything still tagged with this god.
        for (World world : Bukkit.getWorlds()) {
            for (Display d : world.getEntitiesByClass(Display.class)) {
                if (!d.isValid()) continue;
                String tag = d.getPersistentDataContainer().get(godKey, PersistentDataType.STRING);
                if (name.equals(tag)) {
                    d.remove();
                    removed++;
                }
            }
        }

        data.set("gods." + name, null);
        save();
        return removed;
    }

    private void save() {
        try {
            plugin.getDataFolder().mkdirs();
            data.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save gods.yml: " + ex.getMessage());
        }
    }
}
