package dev.divinerealm.god;

import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns voice chat audio into text, fully offline, with Vosk.
 *
 * Voice chat hands us 20 ms Opus frames at 48 kHz. For each speaking player we decode them,
 * squeeze to 16 kHz (what the Vosk models want) and feed a recognizer. When the player stops
 * talking (or Vosk hears the end of a sentence) the text goes to the sink.
 * All the heavy work happens on one background thread, never on the server thread.
 */
final class SpeechEngine {

    interface Sink {
        void heard(UUID speaker, String text);
    }

    private static final long MAX_UTTERANCE_NANOS = TimeUnit.SECONDS.toNanos(15);
    private static final Pattern TEXT = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private static final class Session {
        final OpusDecoder decoder;
        final Recognizer recognizer;
        final long started;
        long last;
        boolean pending; // audio fed since the last finished sentence

        Session(OpusDecoder decoder, Recognizer recognizer, long now) {
            this.decoder = decoder;
            this.recognizer = recognizer;
            this.started = now;
            this.last = now;
        }
    }

    private final GodPlugin plugin;
    private final Supplier<OpusDecoder> decoders;
    private final Sink sink;
    private final ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "GodPlugin-Speech");
        t.setDaemon(true);
        return t;
    });
    private final Map<UUID, Session> sessions = new HashMap<>(); // only touched on exec's thread
    private volatile Model model;
    private volatile long silenceNanos = TimeUnit.MILLISECONDS.toNanos(900);

    SpeechEngine(GodPlugin plugin, Supplier<OpusDecoder> decoders, Sink sink) {
        this.plugin = plugin;
        this.decoders = decoders;
        this.sink = sink;
        exec.scheduleWithFixedDelay(this::sweep, 300, 300, TimeUnit.MILLISECONDS);
    }

    void setSilenceMillis(long ms) {
        silenceNanos = TimeUnit.MILLISECONDS.toNanos(Math.max(300, ms));
    }

    boolean isReady() {
        return model != null;
    }

    /** Loads a Vosk model folder in the background. */
    void loadModel(File dir) {
        exec.execute(() -> {
            try {
                LibVosk.setLogLevel(LogLevel.WARNINGS);
                Model fresh = new Model(dir.getAbsolutePath());
                Model old = model;
                model = fresh;
                if (old != null) old.close();
                plugin.getLogger().info("Speech model loaded (" + dir.getName() + "). The gods can hear now.");
            } catch (Throwable t) {
                plugin.getLogger().severe("Could not load the speech model from " + dir + ": " + t);
            }
        });
    }

    /** One 20 ms Opus frame from a player. An empty array means they stopped talking. Any thread. */
    void feed(UUID speaker, byte[] opus) {
        exec.execute(() -> handle(speaker, opus));
    }

    private void handle(UUID id, byte[] opus) {
        Model m = model;
        if (m == null) return;
        long now = System.nanoTime();
        Session s = sessions.get(id);

        if (opus.length == 0) {          // end of transmission
            if (s != null) finish(id, s);
            return;
        }
        try {
            if (s == null) {
                s = new Session(decoders.get(), new Recognizer(m, 16000.0f), now);
                sessions.put(id, s);
            }
            short[] pcm = s.decoder.decode(opus);
            byte[] audio = downsample(pcm);
            s.last = now;
            if (s.recognizer.acceptWaveForm(audio, audio.length)) {   // Vosk found the end of a sentence
                emit(id, s.recognizer.getResult());
                s.pending = false;
            } else {
                s.pending = true;
            }
            if (now - s.started > MAX_UTTERANCE_NANOS) finish(id, s);
        } catch (Throwable t) {
            plugin.getLogger().warning("Speech recognition error: " + t);
            if (s != null) {
                sessions.remove(id);
                close(s);
            }
        }
    }

    /** 48 kHz mono shorts -> 16 kHz little-endian 16 bit bytes (average of every 3 samples). */
    private static byte[] downsample(short[] pcm) {
        int n = pcm.length / 3;
        byte[] out = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            int v = (pcm[3 * i] + pcm[3 * i + 1] + pcm[3 * i + 2]) / 3;
            out[2 * i] = (byte) v;
            out[2 * i + 1] = (byte) (v >> 8);
        }
        return out;
    }

    /** Ends the player's sentence: ask for whatever is left and clean up. */
    private void finish(UUID id, Session s) {
        sessions.remove(id);
        try {
            if (s.pending) emit(id, s.recognizer.getFinalResult());
        } catch (Throwable t) {
            plugin.getLogger().warning("Speech recognition error: " + t);
        }
        close(s);
    }

    private void sweep() {
        long now = System.nanoTime();
        List<UUID> quiet = new ArrayList<>();
        for (Map.Entry<UUID, Session> e : sessions.entrySet()) {
            if (now - e.getValue().last > silenceNanos) quiet.add(e.getKey());
        }
        for (UUID id : quiet) {
            Session s = sessions.get(id);
            if (s != null) finish(id, s);
        }
    }

    private void emit(UUID id, String json) {
        String text = extractText(json);
        if (!text.isBlank()) sink.heard(id, text);
    }

    static String extractText(String json) {
        if (json == null) return "";
        Matcher m = TEXT.matcher(json);
        if (!m.find()) return "";
        return m.group(1).replace("\\\"", "\"").replace("\\\\", "\\").trim();
    }

    private static void close(Session s) {
        try {
            s.recognizer.close();
        } catch (Throwable ignored) {
            // already closed
        }
        try {
            s.decoder.close();
        } catch (Throwable ignored) {
            // already closed
        }
    }

    void shutdown() {
        exec.execute(() -> {
            for (Session s : sessions.values()) close(s);
            sessions.clear();
            Model m = model;
            model = null;
            if (m != null) m.close();
        });
        exec.shutdown();
        try {
            exec.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
