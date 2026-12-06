package dev.divinerealm.god;

import org.bukkit.Material;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One display entity of a god: its resting shape plus how it moves.
 * Either a block (material set) or a resource-pack item model (itemModel set, drawn centered).
 * Picture layers also carry a {@link LayerSpec} describing their animation.
 */
record PieceDef(Material material, String itemModel, Vector3f center, Vector3f size, Quaternionf rot,
                boolean glow, Kind kind, float px, float py, int side, int index, LayerSpec layer) {

    /** STATIC = only bobs with the whole body, RING = spins, WING = flaps around (px, py). */
    enum Kind { STATIC, RING, WING }

    /**
     * The piece's transformation after rotating it around the point (pivotX, pivotY) in the
     * XY plane by angle radians, and lifting it by bobY.
     * pose(0, 0, 0, 0) is the resting pose.
     */
    Transformation pose(float pivotX, float pivotY, float angle, float bobY) {
        Quaternionf g = new Quaternionf().rotationZ(angle);
        Vector3f c = new Vector3f(center).sub(pivotX, pivotY, 0f).rotate(g).add(pivotX, pivotY, 0f);
        Quaternionf q = new Quaternionf(g).mul(rot);

        Vector3f translation;
        if (itemModel != null) {
            // item models are drawn centered on the entity
            translation = new Vector3f(c).add(0f, bobY, 0f);
        } else {
            // Block displays draw a unit cube from the entity origin: p' = T + q * (S * p).
            // Put the cube's middle on c.
            translation = new Vector3f(size).mul(0.5f).rotate(q).negate().add(c).add(0f, bobY, 0f);
        }
        return new Transformation(translation, q, new Vector3f(size), new Quaternionf());
    }
}
