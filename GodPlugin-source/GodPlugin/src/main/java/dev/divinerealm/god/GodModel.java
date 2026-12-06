package dev.divinerealm.god;

import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;

/** A god's appearance and motion. */
interface GodModel {

    /**
     * What the animator knows at this moment.
     *
     * @param seconds time since the god appeared
     * @param yaw     radians the whole god is turned around the vertical axis (tracks viewers)
     * @param grow    0..1 scale of the whole god (the pop-in when summoned; 1 = full size)
     * @param excite  0..1 how excited the god is right now (it just heard somebody speak)
     * @param pitch   radians the whole god leans to look up or down at its viewer
     */
    record Pose(double seconds, float yaw, float grow, float excite, float pitch) {
        Pose(double seconds, float yaw, float grow, float excite) {
            this(seconds, yaw, grow, excite, 0f);
        }
    }

    /**
     * Describe the pieces. Local coordinates: origin = the god's center, +X = its right,
     * +Y = up, +Z = toward the viewer. The order of pieces must stay stable between plugin versions.
     */
    void build(ModelBuilder b);

    /** Where a piece should be after "seconds" of animation (simple models). */
    Transformation pose(PieceDef piece, double seconds);

    /** Where a piece should be right now. Models with richer motion override this. */
    default Transformation pose(PieceDef piece, Pose pose) {
        return pose(piece, pose.seconds());
    }

    /** How high above the ground (blocks) the god's center floats. */
    double centerHeight();

    /** true = the whole god slowly turns to face the nearest player (needed for the 3D layering). */
    default boolean tracksViewers() {
        return false;
    }

    /** How picture pieces are turned toward the camera. */
    default Display.Billboard billboard() {
        return Display.Billboard.VERTICAL;
    }
}
