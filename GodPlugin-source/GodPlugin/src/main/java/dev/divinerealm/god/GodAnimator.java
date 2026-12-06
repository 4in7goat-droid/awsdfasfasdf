package dev.divinerealm.god;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Moves one god's pieces. Each run sets a new pose and lets the client smoothly interpolate
 * to it over the same number of ticks, so a slow update rate still looks fluid.
 * Also turns the whole god toward the nearest player, pops it into existence after a summon,
 * and makes it "excited" for a moment when it hears someone.
 */
final class GodAnimator extends BukkitRunnable {

    private static final double ACTIVE_RANGE = 128.0;

    private final GodModel model;
    private final List<PieceDef> defs;
    private final List<UUID> ids;
    private final Supplier<Location> center;
    private final int interval;
    private final double introSeconds;
    private final double turnSpeed; // radians per second

    private double seconds = 0.0;
    private boolean snap = true;    // first update (and the first after nobody was near) jumps instead of gliding
    private double yaw = 0.0;
    private boolean yawKnown = false;
    private volatile double excite = 0.0;
    private volatile boolean pulse = false;
    private double pitch = 0.0;
    private final GodColors colors;   // null = no aura
    private final double auraRadius;  // blocks

    GodAnimator(GodModel model, List<PieceDef> defs, List<UUID> ids, Supplier<Location> center,
                int interval, double introSeconds, double turnSpeedDegrees, GodColors colors, double auraRadius) {
        this.model = model;
        this.defs = defs;
        this.ids = ids;
        this.center = center;
        this.interval = interval;
        this.introSeconds = introSeconds;
        this.turnSpeed = Math.toRadians(turnSpeedDegrees);
        this.colors = colors;
        this.auraRadius = auraRadius;
    }

    /** The god reacts for a couple of seconds (wings beat harder, things spin faster). */
    void excite() {
        excite = 1.0;
        pulse = true;
    }

    @Override
    public void run() {
        double dt = interval / 20.0;
        seconds += dt;
        excite = Math.max(0.0, excite - dt / 2.5);

        Location c = center.get();
        World world = c == null ? null : c.getWorld();
        if (world == null) return;

        Collection<Player> near = world.getNearbyPlayers(c, ACTIVE_RANGE);
        if (near.isEmpty()) {
            snap = true; // nobody is watching: skip the work
            return;
        }

        if (model.tracksViewers()) {
            turnToward(c, near, dt);
        }

        float grow = 1f;
        if (introSeconds > 0.0) {
            grow = (float) easeOutBack(Math.min(1.0, seconds / introSeconds));
        }

        int duration = snap ? 0 : interval;
        snap = false;

        GodModel.Pose pose = new GodModel.Pose(seconds, (float) yaw, grow, (float) excite, (float) pitch);
        for (int i = 0; i < ids.size(); i++) {
            Entity e = Bukkit.getEntity(ids.get(i));
            if (!(e instanceof Display display)) continue;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(duration);
            display.setTransformation(model.pose(defs.get(i), pose));
        }

        if (colors != null && grow > 0.6f) aura(world, c);
    }

    /** Glowing motes drift around the god; a ring of light pulses out when it hears someone. */
    private void aura(World world, Location c) {
        java.util.concurrent.ThreadLocalRandom rnd = java.util.concurrent.ThreadLocalRandom.current();
        int motes = 2 + (int) (7 * excite);
        for (int i = 0; i < motes; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(rnd.nextDouble()) * auraRadius;
            org.bukkit.Color col = rnd.nextInt(4) == 0 ? colors.secondary() : colors.primary();
            world.spawnParticle(org.bukkit.Particle.DUST, c.getX() + Math.cos(a) * r,
                    c.getY() + (rnd.nextDouble() - 0.5) * auraRadius * 1.1, c.getZ() + Math.sin(a) * r,
                    1, 0, 0, 0, 0, new org.bukkit.Particle.DustOptions(col, 0.9f + (float) rnd.nextDouble() * 0.8f));
        }
        if (pulse) {
            pulse = false;
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI * 2 / 28.0;
                world.spawnParticle(org.bukkit.Particle.DUST, c.getX() + Math.cos(a) * auraRadius,
                        c.getY(), c.getZ() + Math.sin(a) * auraRadius, 1, 0, 0, 0, 0,
                        new org.bukkit.Particle.DustOptions(colors.secondary(), 1.5f));
            }
        }
    }

    private void turnToward(Location c, Collection<Player> near, double dt) {
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        for (Player p : near) {
            double d = p.getLocation().distanceSquared(c);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        if (best == null) return;

        Location pl = best.getLocation();
        double dx = pl.getX() - c.getX();
        double dz = pl.getZ() - c.getZ();
        if (dx * dx + dz * dz < 1.0) return; // directly below/above: keep facing as is

        double target = Math.atan2(dx, dz); // rotation about Y that sends +Z toward the player
        if (!yawKnown) {
            yaw = target;
            yawKnown = true;
            return;
        }
        double diff = target - yaw;
        while (diff > Math.PI) diff -= Math.PI * 2;
        while (diff < -Math.PI) diff += Math.PI * 2;
        double step = turnSpeed * dt;
        yaw += Math.max(-step, Math.min(step, diff));

        // lean up or down to look the viewer in the eye (a few degrees at most)
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double wanted = Math.max(-0.22, Math.min(0.22, Math.atan2(best.getEyeLocation().getY() - c.getY(), horizontal)));
        pitch += (wanted - pitch) * Math.min(1.0, dt * 1.5);
    }

    private static double easeOutBack(double x) {
        double c1 = 1.70158;
        double c3 = c1 + 1.0;
        double u = x - 1.0;
        return 1.0 + c3 * u * u * u + c1 * u * u;
    }
}
