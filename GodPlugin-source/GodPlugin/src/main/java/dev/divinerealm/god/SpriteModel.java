package dev.divinerealm.god;

import org.bukkit.util.Transformation;

/**
 * A god drawn from its resource-pack artwork: one big picture that always turns to face
 * whoever is looking, hovering and swaying gently.
 */
final class SpriteModel implements GodModel {

    private static final double TWO_PI = Math.PI * 2;

    private final String itemModel;
    private final float scale;
    private final double height;

    SpriteModel(String itemModel, float scale, double height) {
        this.itemModel = itemModel;
        this.scale = scale;
        this.height = height;
    }

    @Override
    public void build(ModelBuilder b) {
        b.item(itemModel, 0f, 0f, 0f, scale);
    }

    @Override
    public Transformation pose(PieceDef d, double t) {
        float bob = (float) (0.18 * Math.sin(t * TWO_PI / 5.0));
        float sway = (float) (0.025 * Math.sin(t * TWO_PI / 7.0));
        return d.pose(0f, 0f, sway, bob);
    }

    @Override
    public double centerHeight() {
        return height;
    }
}
