package dev.divinerealm.god;

import org.bukkit.Material;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Collects the pieces of a model. Spawning happens in GodManager. */
final class ModelBuilder {

    private final List<PieceDef> defs = new ArrayList<>();

    /** A box centered at (cx, cy, cz), rotated around its own center. Only bobs with the body. */
    void box(Material material, float cx, float cy, float cz,
             float sx, float sy, float sz, Quaternionf rot, boolean glow) {
        box(material, cx, cy, cz, sx, sy, sz, rot, glow, PieceDef.Kind.STATIC, 0f, 0f, 0, 0);
    }

    void box(Material material, float cx, float cy, float cz,
             float sx, float sy, float sz, Quaternionf rot, boolean glow,
             PieceDef.Kind kind, float px, float py, int side, int index) {
        defs.add(new PieceDef(material, null, new Vector3f(cx, cy, cz), new Vector3f(sx, sy, sz),
                new Quaternionf(rot), glow, kind, px, py, side, index, null));
    }

    /** A flat picture from the resource pack ("namespace:name"), scale blocks wide. */
    void item(String itemModel, float cx, float cy, float cz, float scale) {
        defs.add(new PieceDef(null, itemModel, new Vector3f(cx, cy, cz), new Vector3f(scale, scale, scale),
                new Quaternionf(), true, PieceDef.Kind.STATIC, 0f, 0f, 0, 0, null));
    }

    /** One 3D piece of a god: centered at (cx, cy), sx wide, sy tall and sz deep (blocks). */
    void layer(String itemModel, float cx, float cy, float sx, float sy, float sz, LayerSpec spec) {
        defs.add(new PieceDef(null, itemModel, new Vector3f(cx, cy, 0f), new Vector3f(sx, sy, sz),
                new Quaternionf(), true, PieceDef.Kind.STATIC, 0f, 0f, 0, 0, spec));
    }

    List<PieceDef> defs() {
        return defs;
    }
}
