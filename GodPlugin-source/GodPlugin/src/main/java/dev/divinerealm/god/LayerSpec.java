package dev.divinerealm.god;

/**
 * How one picture layer of a god moves.
 *
 * @param kind   what sort of layer it is
 * @param hingeX for wings: the local x of the hinge line the wing swings around
 * @param z      depth offset in blocks (+ = toward the viewer)
 * @param phase  start offset of its motion, radians
 * @param speed  spin / sway speed, radians per second (sign = direction)
 * @param bob    how far it floats up and down, in blocks
 * @param dim    brightness 0..15 (15 = glowing at full brightness)
 */
record LayerSpec(Kind kind, float hingeX, float z, float phase, float speed, float bob, int dim) {

    /**
     * BODY = the main mass, DEPTH = a darker copy behind the body (gives it thickness),
     * WING_L / WING_R = swing around a hinge, SPIN = turns around its own vertical axis (coins,
     * sand timers), SWAY = rocks back and forth, PULSE = swells and glows.
     */
    enum Kind { BODY, DEPTH, WING_L, WING_R, SPIN, SWAY, PULSE }
}
