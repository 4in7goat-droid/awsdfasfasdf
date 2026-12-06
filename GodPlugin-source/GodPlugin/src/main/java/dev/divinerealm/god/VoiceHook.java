package dev.divinerealm.god;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Listens to Simple Voice Chat. Whatever a player says out loud near a god is turned into text
 * (SpeechEngine) and handed to the god, which answers on the hotbar.
 *
 * Privacy: a player's voice is only processed while a god is within listen-radius of them,
 * and nothing is stored: the audio is dropped as soon as it has been turned into text.
 */
final class VoiceHook implements VoicechatPlugin, VoiceControl {

    private final GodPlugin plugin;
    private final GodManager gods;
    private final Set<UUID> nearGod = ConcurrentHashMap.newKeySet();
    private volatile SpeechEngine engine;
    private BukkitTask scanner;
    private volatile boolean downloading = false;

    private VoiceHook(GodPlugin plugin, GodManager gods) {
        this.plugin = plugin;
        this.gods = gods;
    }

    /** @return the hook, or null if the voice chat plugin did not offer its service */
    static VoiceControl register(GodPlugin plugin, GodManager gods) {
        BukkitVoicechatService service = plugin.getServer().getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) return null;
        VoiceHook hook = new VoiceHook(plugin, gods);
        service.registerPlugin(hook);
        return hook;
    }

    // ------------------------------------------------------------------ VoicechatPlugin

    @Override
    public String getPluginId() {
        return "godplugin";
    }

    @Override
    public void initialize(VoicechatApi api) {
        engine = new SpeechEngine(plugin, api::createDecoder, this::onHeard);
        applySettings();

        // every half second: which players have a god close enough to hear them?
        scanner = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (gods.godCanHear(p)) nearGod.add(p.getUniqueId());
                else nearGod.remove(p.getUniqueId());
            }
        }, 20L, 10L);
        plugin.getLogger().info("Connected to Simple Voice Chat.");
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
    }

    // ------------------------------------------------------------------ audio in, text out

    /** Runs on a voice chat thread, many times a second per speaking player. Keep it cheap. */
    private void onMicrophone(MicrophonePacketEvent event) {
        SpeechEngine e = engine;
        if (e == null || !e.isReady()) return;

        VoicechatConnection connection = event.getSenderConnection();
        if (connection == null || connection.getPlayer() == null) return;
        UUID id = connection.getPlayer().getUuid();
        if (!nearGod.contains(id)) return;     // no god around: never touch this audio

        byte[] data = event.getPacket().getOpusEncodedData();
        e.feed(id, data == null ? new byte[0] : data.clone());
    }

    /** Text came back from the speech engine (on its thread): hand it to the game thread. */
    private void onHeard(UUID speaker, String text) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player p = Bukkit.getPlayer(speaker);
            if (p != null && p.isOnline()) gods.hear(p, text);
        });
    }

    // ------------------------------------------------------------------ VoiceControl

    private File modelDir() {
        return new File(plugin.getDataFolder(), plugin.getConfig().getString("voice.model-folder", "vosk-model"));
    }

    private static boolean looksLikeModel(File dir) {
        return new File(dir, "am").isDirectory();
    }

    private void applySettings() {
        SpeechEngine e = engine;
        if (e == null) return;
        e.setSilenceMillis(plugin.getConfig().getLong("voice.silence-ms", 900L));

        File dir = modelDir();
        if (looksLikeModel(dir)) {
            e.loadModel(dir);
        } else {
            plugin.getLogger().warning("No speech model yet. Run /god voice download (about 40 MB), "
                    + "or put a Vosk model into " + dir + ".");
        }
    }

    @Override
    public String status() {
        SpeechEngine e = engine;
        if (e == null) return "Voice chat is installed but the hook has not started yet.";
        if (downloading) return "Downloading the speech model...";
        if (e.isReady()) return "Listening. The gods hear players within " + plugin.getConfig().getDouble("listen-radius", 48.0)
                + " blocks. Players talking near a god right now: " + nearGod.size();
        return looksLikeModel(modelDir())
                ? "Speech model is loading (or failed, check the console)."
                : "No speech model. Run /god voice download.";
    }

    @Override
    public void downloadModel(CommandSender asker) {
        if (downloading) {
            asker.sendMessage(Component.text("Already downloading.", NamedTextColor.RED));
            return;
        }
        String url = plugin.getConfig().getString("voice.model-url",
                "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip");
        File target = modelDir();
        downloading = true;
        asker.sendMessage(Component.text("Downloading the speech model, this can take a minute...", NamedTextColor.YELLOW));

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String error = null;
            try {
                ModelDownloader.download(url, target);
            } catch (Exception ex) {
                error = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            }
            String failure = error;
            downloading = false;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (failure != null) {
                    asker.sendMessage(Component.text("Download failed: " + failure, NamedTextColor.RED));
                } else {
                    asker.sendMessage(Component.text("Speech model installed. Loading it now.", NamedTextColor.GREEN));
                    SpeechEngine e = engine;
                    if (e != null) e.loadModel(target);
                }
            });
        });
    }

    @Override
    public void reload() {
        applySettings();
    }

    @Override
    public void shutdown() {
        if (scanner != null) scanner.cancel();
        SpeechEngine e = engine;
        engine = null;
        if (e != null) e.shutdown();
    }
}
