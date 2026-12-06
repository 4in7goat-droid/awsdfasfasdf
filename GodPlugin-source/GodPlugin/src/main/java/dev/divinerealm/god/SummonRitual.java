package dev.divinerealm.god;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * The summoning ritual: for the whole duration (10 seconds by default) glowing particles in the
 * god's colors circle the spot faster and faster, then everything blows apart and the god appears.
 * The same blast, smaller, plays when a player morphs.
 */
final class SummonRitual extends BukkitRunnable {

    private final GodPlugin plugin;
    private final Location center;
    private final GodColors colors;
    private final int duration;
    private final double radius;
    private final Runnable onBlast;

    private int tick = 0;
    private double angle = 0.0;

    SummonRitual(GodPlugin plugin, Location center, GodColors colors, int durationTicks, double radius,
                 Runnable onBlast) {
        this.plugin = plugin;
        this.center = center.clone();
        this.colors = colors;
        this.duration = Math.max(1, durationTicks);
        this.radius = radius;
        this.onBlast = onBlast;
    }

    void start() {
        World w = center.getWorld();
        if (w != null) {
            w.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.MASTER, 6f, 0.6f);
        }
        runTaskTimer(plugin, 0L, 1L);
    }

    @Override
    public void run() {
        World w = center.getWorld();
        if (w == null) {
            cancel();
            return;
        }
        if (tick >= duration) {
            cancel();
            blast(plugin, center, colors, radius * 2.6, 16, 8f);
            onBlast.run();
            return;
        }

        double t = tick / (double) duration;          // 0 -> 1
        double speed = 0.10 + 0.85 * t * t;            // radians per tick: starts slow, ends a blur
        angle += speed;
        double r = radius * (1.0 - 0.40 * t * t);      // the rings squeeze in before the blast

        // three comets on each of three rings: one flat, two tilted (looks like an armillary sphere)
        for (int ring = 0; ring < 3; ring++) {
            double tilt = ring == 0 ? 0.0 : (ring == 1 ? 1.05 : -1.05);
            double turn = ring == 2 ? Math.PI / 2 : 0.0;
            for (int head = 0; head < 3; head++) {
                double base = angle * (ring == 1 ? -1.0 : 1.0) + head * (Math.PI * 2 / 3);
                for (int tail = 0; tail < 9; tail++) {
                    double a = base - tail * 0.11 * (1.0 + t);
                    double x = Math.cos(a) * r;
                    double z = Math.sin(a) * r;
                    // tilt the ring around the x axis, then turn it around the y axis
                    double y1 = -z * Math.sin(tilt);
                    double z1 = z * Math.cos(tilt);
                    double xr = x * Math.cos(turn) + z1 * Math.sin(turn);
                    double zr = -x * Math.sin(turn) + z1 * Math.cos(turn);
                    double size = 1.9 - tail * 0.13;
                    dust(w, center.getX() + xr, center.getY() + y1, center.getZ() + zr,
                            tail < 4 ? colors.primary() : colors.secondary(), (float) size);
                }
            }
        }

        // sparks drawn in from outside toward the middle
        int sparks = 2 + (int) (6 * t);
        for (int i = 0; i < sparks; i++) {
            double[] dir = randomDirection();
            double d = r * 1.8;
            Location at = center.clone().add(dir[0] * d, dir[1] * d, dir[2] * d);
            w.spawnParticle(Particle.END_ROD, at, 0, -dir[0], -dir[1], -dir[2], 0.35, null, true);
        }

        // a pulse of sound every second, climbing in pitch
        if (tick % 20 == 0) {
            float pitch = (float) (0.5 + 1.5 * t);
            w.playSound(center, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.MASTER, 5f, pitch);
        }
        tick++;
    }

    private static double[] randomDirection() {
        double u = Math.random() * 2 - 1;
        double phi = Math.random() * Math.PI * 2;
        double s = Math.sqrt(1 - u * u);
        return new double[]{s * Math.cos(phi), u, s * Math.sin(phi)};
    }

    private static void dust(World w, double x, double y, double z, org.bukkit.Color color, float size) {
        w.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, new Particle.DustOptions(color, size), true);
    }

    /**
     * The explosion: a flash, expanding shells of colored particles, a shockwave ring, sparks flying
     * outward, and thunder.
     *
     * @param reach how far the outermost shell gets, in blocks
     * @param ticks how long the blast keeps expanding
     * @param volume how loud the bang is (8 for the ritual, about 3 for a morph)
     */
    static void blast(GodPlugin plugin, Location at, GodColors colors, double reach, int ticks, float volume) {
        World w = at.getWorld();
        if (w == null) return;
        Location center = at.clone();

        w.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1, 0, 0, 0, 0, null, true);
        w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.MASTER, volume, 0.7f);
        w.playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.MASTER, volume, 0.8f);

        new BukkitRunnable() {
            int k = 0;

            @Override
            public void run() {
                double f = (k + 1) / (double) ticks;
                double r = 0.8 + reach * (1.0 - Math.pow(1.0 - f, 2));   // fast at first, then slows
                int points = 90 + k * 8;
                double golden = Math.PI * (3.0 - Math.sqrt(5.0));

                for (int i = 0; i < points; i++) {   // a shell on a sphere (fibonacci spiral)
                    double y = 1.0 - (i / (double) (points - 1)) * 2.0;
                    double ring = Math.sqrt(1.0 - y * y);
                    double th = golden * i + k;
                    double x = Math.cos(th) * ring;
                    double z = Math.sin(th) * ring;
                    dust(w, center.getX() + x * r, center.getY() + y * r, center.getZ() + z * r,
                            i % 3 == 0 ? colors.secondary() : colors.primary(), (float) (2.2 - 1.2 * f));
                }
                for (int i = 0; i < 48; i++) {   // shockwave ring on the ground plane
                    double a = i * Math.PI * 2 / 48.0;
                    dust(w, center.getX() + Math.cos(a) * r * 1.15, center.getY() - 0.2, center.getZ() + Math.sin(a) * r * 1.15,
                            colors.primary(), 1.6f);
                }
                if (k < 4) {   // sparks fly outward
                    for (int i = 0; i < 40; i++) {
                        double[] d = randomDirection();
                        w.spawnParticle(Particle.END_ROD, center, 0, d[0], d[1], d[2], 0.9, null, true);
                    }
                }
                if (++k >= ticks) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
