package dev.divinerealm.god;

import org.bukkit.Material;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Random;

/**
 * Fallback look made only of vanilla blocks (used when appearance is "blocks", no pack needed):
 * a ring of eyes, a cube with a big eye, and four fans of feathers, colored per god.
 * Animation: the body hovers, the ring turns, the wings flap.
 */
final class SeraphModel implements GodModel {

    record Palette(Material ringA, Material ringB, Material iris, Material pupil, Material highlight,
                   Material core, Material wingMain, Material wingAlt, Material wingTuft) {
    }

    static Palette paletteFor(String god) {
        return switch (god) {
            case "envy" -> new Palette(Material.GREEN_CONCRETE, Material.BLACK_CONCRETE, Material.LIME_CONCRETE,
                    Material.BLACK_CONCRETE, Material.WHITE_CONCRETE, Material.BLACK_CONCRETE,
                    Material.LIME_WOOL, Material.GREEN_WOOL, Material.BLACK_WOOL);
            case "greed" -> new Palette(Material.GOLD_BLOCK, Material.BLACK_CONCRETE, Material.YELLOW_CONCRETE,
                    Material.BLACK_CONCRETE, Material.WHITE_CONCRETE, Material.BLACK_CONCRETE,
                    Material.BLACK_WOOL, Material.YELLOW_WOOL, Material.GRAY_WOOL);
            case "wrath" -> new Palette(Material.RED_CONCRETE, Material.BLACK_CONCRETE, Material.ORANGE_CONCRETE,
                    Material.BLACK_CONCRETE, Material.YELLOW_CONCRETE, Material.BLACK_CONCRETE,
                    Material.RED_WOOL, Material.BLACK_WOOL, Material.GRAY_WOOL);
            case "lust" -> new Palette(Material.MAGENTA_CONCRETE, Material.PURPLE_CONCRETE, Material.PINK_CONCRETE,
                    Material.BLACK_CONCRETE, Material.WHITE_CONCRETE, Material.PURPLE_CONCRETE,
                    Material.PINK_WOOL, Material.MAGENTA_WOOL, Material.WHITE_WOOL);
            case "gluttony" -> new Palette(Material.ORANGE_TERRACOTTA, Material.BROWN_CONCRETE, Material.ORANGE_CONCRETE,
                    Material.BLACK_CONCRETE, Material.YELLOW_CONCRETE, Material.BROWN_CONCRETE,
                    Material.ORANGE_WOOL, Material.BROWN_WOOL, Material.WHITE_WOOL);
            case "pride" -> new Palette(Material.GOLD_BLOCK, Material.PURPLE_CONCRETE, Material.YELLOW_CONCRETE,
                    Material.BLACK_CONCRETE, Material.WHITE_CONCRETE, Material.PURPLE_CONCRETE,
                    Material.PURPLE_WOOL, Material.WHITE_WOOL, Material.YELLOW_WOOL);
            default -> new Palette(Material.PURPLE_CONCRETE, Material.GRAY_CONCRETE, Material.MAGENTA_CONCRETE,
                    Material.BLACK_CONCRETE, Material.WHITE_CONCRETE, Material.BLACK_CONCRETE,
                    Material.LIGHT_GRAY_WOOL, Material.PURPLE_WOOL, Material.GRAY_WOOL);
        };
    }

    // --- animation tuning ---
    private static final double BOB_HEIGHT = 0.12;      // blocks
    private static final double BOB_PERIOD = 5.0;       // seconds
    private static final double RING_SPEED = 0.12;      // radians per second
    private static final double FLAP_AMPLITUDE = 0.12;  // radians (about 7 degrees)
    private static final double FLAP_PERIOD = 4.0;      // seconds
    private static final double RIPPLE_AMPLITUDE = 0.035;
    private static final double TWO_PI = Math.PI * 2;

    private final Palette p;
    private final double height;

    SeraphModel(Palette palette, double height) {
        this.p = palette;
        this.height = height;
    }

    @Override
    public double centerHeight() {
        return height;
    }

    private static Quaternionf id() {
        return new Quaternionf();
    }

    @Override
    public Transformation pose(PieceDef d, double t) {
        float bob = (float) (BOB_HEIGHT * Math.sin(t * TWO_PI / BOB_PERIOD));
        switch (d.kind()) {
            case RING -> {
                return d.pose(0f, 0f, (float) (-t * RING_SPEED), bob);
            }
            case WING -> {
                double flap = FLAP_AMPLITUDE * Math.sin(t * TWO_PI / FLAP_PERIOD)
                        + RIPPLE_AMPLITUDE * Math.sin(t * TWO_PI / (FLAP_PERIOD / 2.0) + d.index() * 0.6);
                // Right wing rotates counter-clockwise to lift, left wing clockwise.
                return d.pose(d.px(), d.py(), (float) (d.side() * flap), bob);
            }
            default -> {
                return d.pose(0f, 0f, 0f, bob);
            }
        }
    }

    @Override
    public void build(ModelBuilder b) {
        ring(b);
        core(b);
        wings(b);
    }

    private void ring(ModelBuilder b) {
        Random rnd = new Random(77L); // fixed seed = same jagged shape every spawn
        int segments = 14;
        float radius = 1.35f;
        PieceDef.Kind ringKind = PieceDef.Kind.RING;

        for (int i = 0; i < segments; i++) {
            float a = (float) (Math.PI * 2 * i / segments);
            float cx = (float) Math.cos(a) * radius;
            float cy = (float) Math.sin(a) * radius;

            float sx = 0.55f + rnd.nextFloat() * 0.35f; // radial thickness
            float sy = 0.50f + rnd.nextFloat() * 0.35f; // along the ring
            float sz = 0.56f + rnd.nextFloat() * 0.16f; // depth

            Quaternionf rot = new Quaternionf().rotationZYX(
                    a + (rnd.nextFloat() - 0.5f) * 0.5f,
                    (rnd.nextFloat() - 0.5f) * 0.16f,
                    (rnd.nextFloat() - 0.5f) * 0.16f);

            Material m = rnd.nextInt(3) == 0 ? p.ringB() : p.ringA();
            b.box(m, cx, cy, 0f, sx, sy, sz, rot, false, ringKind, 0f, 0f, 0, 0);

            // Eyes on every second segment, on both faces.
            if (i % 2 == 0) {
                for (int side : new int[]{1, -1}) {
                    Vector3f iris = new Vector3f(0, 0, side * (sz / 2f + 0.006f)).rotate(rot).add(cx, cy, 0f);
                    b.box(p.iris(), iris.x, iris.y, iris.z, 0.14f, 0.26f, 0.012f, rot, true,
                            ringKind, 0f, 0f, 0, 0);
                    Vector3f pupil = new Vector3f(0, 0, side * (sz / 2f + 0.011f)).rotate(rot).add(cx, cy, 0f);
                    b.box(p.pupil(), pupil.x, pupil.y, pupil.z, 0.05f, 0.14f, 0.012f, rot, true,
                            ringKind, 0f, 0f, 0, 0);
                }
            }
        }
    }

    private void core(ModelBuilder b) {
        // The cube and the little rod under it.
        b.box(p.core(), 0f, 0f, 0f, 0.95f, 0.95f, 0.95f, id(), false);
        b.box(p.core(), 0f, -0.85f, 0f, 0.10f, 0.75f, 0.10f, id(), false);

        // The big eye, on the front and the back.
        for (int side : new int[]{1, -1}) {
            float z = side * 0.479f;
            b.box(p.iris(), 0f, 0f, z, 0.64f, 0.20f, 0.008f, id(), true);
            b.box(p.iris(), 0f, 0f, z, 0.52f, 0.34f, 0.008f, id(), true);
            b.box(p.iris(), 0f, 0f, z, 0.36f, 0.46f, 0.008f, id(), true);
            b.box(p.pupil(), 0f, 0f, side * 0.484f, 0.20f, 0.40f, 0.008f, id(), true);
            b.box(p.highlight(), -0.07f, 0.10f, side * 0.488f, 0.06f, 0.06f, 0.006f, id(), true);
        }
    }

    private void wings(ModelBuilder b) {
        for (int s : new int[]{1, -1}) {
            // upper wing: feathers fan up and outward
            fan(b, s, 0.85f, 0.30f, 0.00f, 18f, 80f, 62f, 3.4f, 0.020f);
            // lower wing: feathers fan out and down, longer and flatter
            fan(b, s, 0.85f, -0.25f, -0.14f, -10f, -58f, -22f, 3.7f, 0.025f);
        }
    }

    /** One wing = a row of long primaries, a shorter row of coverts, and a fluffy tuft. */
    private void fan(ModelBuilder b, int s, float px, float py, float pz,
                     float fromDeg, float toDeg, float peakDeg, float baseLen, float falloff) {
        float dir = Math.signum(toDeg - fromDeg);
        row(b, s, px, py, pz, fromDeg, toDeg, 9, peakDeg, baseLen, falloff,
                1.00f, 0.42f, p.wingMain(), p.wingAlt());
        row(b, s, px, py, pz + 0.10f, fromDeg + 3f * dir, toDeg - 3f * dir, 7, peakDeg, baseLen, falloff,
                0.62f, 0.46f, p.wingAlt(), p.wingMain());
        row(b, s, px, py, pz + 0.20f, fromDeg + 6f * dir, toDeg - 6f * dir, 4, peakDeg, baseLen, falloff,
                0.30f, 0.55f, p.wingTuft(), p.wingAlt());
    }

    private void row(ModelBuilder b, int s, float px, float py, float pz,
                     float fromDeg, float toDeg, int count, float peakDeg,
                     float baseLen, float falloff, float lenScale, float width,
                     Material even, Material odd) {
        for (int k = 0; k < count; k++) {
            float t = count == 1 ? 0f : (float) k / (count - 1);
            float deg = fromDeg + (toDeg - fromDeg) * t;
            float len = (baseLen - falloff * Math.abs(deg - peakDeg)) * lenScale;
            float th = (float) Math.toRadians(deg);

            float dx = s * (float) Math.cos(th);
            float dy = (float) Math.sin(th);
            // rotationZ turns +X; for the left wing mirror the angle.
            float rotAngle = s > 0 ? th : (float) Math.PI - th;

            b.box(k % 2 == 0 ? even : odd,
                    px + dx * len / 2f, py + dy * len / 2f, pz + k * 0.011f,
                    len, width, 0.05f,
                    new Quaternionf().rotationZ(rotAngle), false,
                    PieceDef.Kind.WING, px, py, s, k);
        }
    }
}
