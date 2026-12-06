package dev.divinerealm.god;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A god built from 3D models made from the artwork (tools/slice_gods.py + tools/build_3d.py): a body,
 * two wings and a crowd of loose pieces, each a solid extruded model, placed at its own depth and
 * moved on its own.
 *
 *  - the whole god slowly turns to face the nearest player, so the depth shows as you walk around
 *  - every piece is a real 3D model (see tools/build_3d.py), so it has thickness from any angle
 *  - the body breathes
 *  - the wings swing around hinges at the body's sides
 *  - coins, gems, hearts and the sand timers spin around their own axis and float
 *  - frames and the crown rock back and forth, eyes pulse
 *  - when the god hears someone it gets excited: everything moves bigger and faster
 */
final class LayerModel implements GodModel {

    private static final double TWO_PI = Math.PI * 2;
    private static final float DEPTH_STEP = 0.012f;   // fraction of the width between thickness copies
    private static final double BODY_BOB = 0.18;      // blocks, at texture-scale 11
    private static final double FLAP_ANGLE = 0.5;     // radians the wings swing out and back
    private static final double FLAP_PERIOD = 4.0;    // seconds

    private record Entry(String id, LayerSpec.Kind kind, float cx, float cy, float sx, float sy, float sz, LayerSpec spec) {
    }

    private final String god;
    private final List<Entry> entries;
    private final float scale;
    private final double height;
    private final boolean tracking;
    private final int depthLayers;
    private final float yOffset;

    private LayerModel(String god, List<Entry> entries, float scale, double height,
                       boolean tracking, int depthLayers, float yOffset) {
        this.god = god;
        this.entries = entries;
        this.scale = scale;
        this.height = height;
        this.tracking = tracking;
        this.depthLayers = depthLayers;
        this.yOffset = yOffset;
    }

    /**
     * @param tracking    true: the god turns toward viewers and shows depth; false: every piece faces the camera
     * @param depthLayers how many darker thickness copies to put behind the body (only when tracking)
     * @param yOffset     extra blocks added to everything's height (used when riding a player)
     * @return null when this god has no layer data
     */
    static LayerModel load(GodPlugin plugin, String god, float scale, double height,
                           boolean tracking, int depthLayers, float yOffset) {
        try (InputStream in = plugin.getResource("layers/" + god + ".yml")) {
            if (in == null) return null;
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            float size = (float) yml.getDouble("size", 1024.0);
            float seamL = (float) yml.getDouble("seam_left", size * 0.3);
            float seamR = (float) yml.getDouble("seam_right", size * 0.7);

            List<Entry> out = new ArrayList<>();
            for (Map<?, ?> m : yml.getMapList("pieces")) {
                String id = String.valueOf(m.get("id"));
                LayerSpec.Kind kind = LayerSpec.Kind.valueOf(String.valueOf(m.get("kind")));
                float x = num(m, "x", 0), y = num(m, "y", 0), w = num(m, "w", 1), h = num(m, "h", 1);

                float cx = ((x + w / 2f) / size - 0.5f) * scale;
                float cy = (0.5f - (y + h / 2f) / size) * scale;
                float sx = w / size * scale;
                float sy = h / size * scale;
                float sz = Math.max(0.01f, num(m, "depth", 0.02f)) * scale;   // how thick the 3D model is
                float z = num(m, "z", 0f) * scale;
                float hinge = kind == LayerSpec.Kind.WING_L ? (seamL / size - 0.5f) * scale
                        : kind == LayerSpec.Kind.WING_R ? (seamR / size - 0.5f) * scale : 0f;

                LayerSpec spec = new LayerSpec(kind, hinge, z, num(m, "phase", 0f), num(m, "speed", 1f),
                        num(m, "bob", 0f) * scale, 15);
                out.add(new Entry(id, kind, cx, cy, sx, sy, sz, spec));
            }
            if (out.isEmpty()) return null;
            return new LayerModel(god, out, scale, height, tracking, tracking ? Math.max(0, depthLayers) : 0, yOffset);
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not read layers/" + god + ".yml: " + ex);
            return null;
        }
    }

    private static float num(Map<?, ?> m, String key, float fallback) {
        Object o = m.get(key);
        return o instanceof Number n ? n.floatValue() : fallback;
    }

    private String itemModel(String id) {
        return "godplugin:" + god + "/" + id;   // = items/<god>/<id>.json in the pack
    }

    @Override
    public void build(ModelBuilder b) {
        // the pieces, in the order the generator wrote them (wings, body, loose pieces)
        for (Entry e : entries) {
            b.layer(itemModel(e.id()), e.cx(), e.cy(), e.sx(), e.sy(), e.sz(), e.spec());
        }
    }

    @Override
    public Transformation pose(PieceDef d, double seconds) {
        return pose(d, new Pose(seconds, 0f, 1f, 0f));
    }

    @Override
    public Transformation pose(PieceDef d, Pose p) {
        LayerSpec s = d.layer();
        double t = p.seconds();
        float ex = p.excite();
        float k = scale / 11f; // motion was tuned for an 11 block wide god

        Vector3f c = new Vector3f(d.center());
        c.z = s.z();
        Quaternionf q = new Quaternionf();
        float sx = d.size().x, sy = d.size().y, sz = d.size().z;

        float bodyBob = (float) (BODY_BOB * k * Math.sin(t * TWO_PI / 5.0));
        float lift = 0f;

        switch (s.kind()) {
            case BODY, DEPTH -> {
                // breathing: a hair taller and wider on the inhale
                float breathe = (float) (1.0 + 0.012 * Math.sin(t * TWO_PI / 5.0 - 0.6) * (1f + ex));
                sx *= breathe;
                sy *= breathe;
                sz *= breathe;
            }
            case WING_L, WING_R -> {
                double amp = FLAP_ANGLE * (1.0 + 0.6 * ex);
                double period = FLAP_PERIOD / (1.0 + 0.8 * ex);
                double flap = amp * (0.5 + 0.5 * Math.sin(t * TWO_PI / period)) - amp * 0.25
                        + 0.08 * Math.sin(t * TWO_PI / (period * 0.37));
                float a = (float) (s.kind() == LayerSpec.Kind.WING_L ? flap : -flap);   // both fold toward the viewer
                float roll = (float) (0.05 * Math.sin(t * TWO_PI / period + 0.9) * (s.kind() == LayerSpec.Kind.WING_L ? 1 : -1));
                Vector3f pivot = new Vector3f(s.hingeX(), 0f, 0f);
                Quaternionf wq = new Quaternionf().rotationY(a).rotateZ(roll);
                c.sub(pivot).rotate(wq).add(pivot);
                q.set(wq);
                lift = (float) (0.06 * k * Math.sin(t * TWO_PI / period + 0.4));
            }
            case SPIN -> {
                double w = s.speed() * (1.0 + 1.2 * ex);
                // spins around its own axis while wobbling a little, like a real coin
                q.rotationY((float) (s.phase() + w * t))
                        .rotateX((float) (0.20 * Math.sin(t * 0.9 + s.phase())))
                        .rotateZ((float) (0.10 * Math.sin(t * 0.7 + s.phase() * 1.7)));
                lift = (float) (s.bob() * Math.sin(t * 1.3 + s.phase()) * (1f + ex));
                drift(c, t, s.phase(), k, ex);
            }
            case SWAY -> {
                float ang = (float) (0.55 * Math.sin(s.phase() + Math.abs(s.speed()) * 0.7 * t * (1.0 + ex)));
                q.rotationY(ang).rotateZ((float) (0.05 * Math.sin(t * 0.8 + s.phase())));
                lift = (float) (s.bob() * Math.sin(t * 1.1 + s.phase()));
                drift(c, t, s.phase(), k, ex);
            }
            case PULSE -> {
                float pulse = (float) (1.0 + (0.05 + 0.10 * ex) * Math.sin(t * TWO_PI / (2.4 - 1.2 * ex) + s.phase()));
                sx *= pulse;
                sy *= pulse;
            }
        }
        c.y += lift + bodyBob + yOffset;

        // the whole god turns toward its viewer, leans to look at them, and sways a little
        if (tracking) {
            float roll = (float) (0.014 * Math.sin(t * TWO_PI / 7.0));
            Quaternionf g = new Quaternionf().rotationY(p.yaw()).rotateX(-p.pitch()).rotateZ(roll);
            c.rotate(g);
            q = new Quaternionf(g).mul(q);
        }

        float grow = p.grow();
        return new Transformation(c.mul(grow), q, new Vector3f(sx * grow, sy * grow, sz * grow), new Quaternionf());
    }

    /** Loose pieces slowly float around instead of sitting on rails. */
    private static void drift(Vector3f c, double t, float phase, float k, float ex) {
        float r = 0.16f * k * (1f + 0.6f * ex);
        c.x += r * (float) Math.sin(t * 0.45 + phase);
        c.z += r * (float) Math.cos(t * 0.37 + phase * 1.3);
        c.y += 0.5f * r * (float) Math.sin(t * 0.61 + phase * 2.1);
    }

    @Override
    public double centerHeight() {
        return height;
    }

    @Override
    public boolean tracksViewers() {
        return tracking;
    }

    @Override
    public Display.Billboard billboard() {
        return tracking ? Display.Billboard.FIXED : Display.Billboard.VERTICAL;
    }
}
