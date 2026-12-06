package dev.divinerealm.god;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class GodPlugin extends JavaPlugin {

    private GodManager manager;
    private MorphManager morphs;
    private VoiceControl voice;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        upgradeConfig();
        manager = new GodManager(this);
        morphs = new MorphManager(this, manager);

        GodCommand command = new GodCommand(this, manager);
        PluginCommand god = getCommand("god");
        if (god == null) {
            getLogger().severe("Command 'god' missing from plugin.yml");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        god.setExecutor(command);
        god.setTabCompleter(command);

        MorphCommand morphCommand = new MorphCommand(manager, morphs);
        for (String name : new String[]{"morph", "unmorph"}) {
            PluginCommand c = getCommand(name);
            if (c != null) {
                c.setExecutor(morphCommand);
                c.setTabCompleter(morphCommand);
            }
        }

        getServer().getPluginManager().registerEvents(new ChatListener(this, manager), this);
        getServer().getPluginManager().registerEvents(new JoinListener(this, manager), this);
        getServer().getPluginManager().registerEvents(morphs, this);

        // Gods that were already in the world before a restart start moving again.
        manager.resumeAll();

        startVoice();
    }

    /** Sha1 of the GodPack.zip that ships with this version (filled in by the build notes). */
    private static final String PACK_SHA1 = "612eec30e4658dd0aa41b16aac3f8301404a13dd";
    /** Hashes of the packs from earlier versions. */
    private static final java.util.Set<String> OLD_PACK_SHA1 = java.util.Set.of(
            "6186c8c511717734519dd1a6c89eae7540ba0f89", "f5ace6de4f113a76c4b521561111e10964ae92e5",
            "58351ac9033722fdbe6542ed4108346b19ad2b38");

    /**
     * An existing config.yml is never overwritten by an update, so older configs would keep the flat
     * "textures" look and an old pack hash. Fix those once, per config-version.
     */
    private void upgradeConfig() {
        int version = getConfig().contains("config-version", true) ? getConfig().getInt("config-version") : 1;
        if (version >= 4) return;

        if (version < 2) {
            if ("textures".equalsIgnoreCase(getConfig().getString("appearance", "textures"))) {
                getConfig().set("appearance", "layered");
                getLogger().info("Config upgrade: appearance is now 'layered' (3D). Kill and summon gods again to see it.");
            }
            // the bigger vocabulary: keep the old file as a backup, install the new one
            java.io.File responses = new java.io.File(getDataFolder(), "responses.yml");
            if (responses.exists()) {
                java.io.File backup = new java.io.File(getDataFolder(), "responses.old.yml");
                if (responses.renameTo(backup)) {
                    saveResource("responses.yml", false);
                    getLogger().info("Config upgrade: installed the bigger responses.yml (your old one is responses.old.yml).");
                }
            }
        }
        if (OLD_PACK_SHA1.contains(getConfig().getString("resource-pack.sha1", "").trim().toLowerCase())) {
            getConfig().set("resource-pack.sha1", PACK_SHA1);
            getLogger().info("Config upgrade: resource-pack.sha1 now matches the new GodPack.zip. "
                    + "Make sure resource-pack.url points at the NEW pack, then kill and summon your gods again.");
        }
        getConfig().set("config-version", 4);
        saveConfig();
    }

    /** Hooks into Simple Voice Chat if it is installed. Isolated so a missing mod never breaks the plugin. */
    private void startVoice() {
        if (!getConfig().getBoolean("voice.enabled", true)) return;
        if (getServer().getPluginManager().getPlugin("voicechat") == null) {
            getLogger().info("Simple Voice Chat not found: gods can't hear voices (they still answer /god say).");
            return;
        }
        try {
            voice = VoiceHook.register(this, manager);
            if (voice == null) getLogger().warning("Simple Voice Chat is installed but offered no service.");
        } catch (Throwable t) {
            getLogger().severe("Could not connect to Simple Voice Chat or load the speech library: " + t);
        }
    }

    @Override
    public void onDisable() {
        if (morphs != null) morphs.shutdown();
        if (voice != null) voice.shutdown();
    }

    VoiceControl voice() {
        return voice;
    }

    MorphManager morphs() {
        return morphs;
    }
}
