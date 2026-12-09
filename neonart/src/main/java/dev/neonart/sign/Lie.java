package dev.neonart.sign;

import net.minecraft.core.Direction;

/**
 * How a sign lies in the world: the way it faces, toward the player who placed it, and the plane it lies in. Its space
 * ({@link SignSpace}) runs to the reader's {@link #right}, {@link #up} its design, and {@link #out} of its front: an
 * upright sign's up is the sky's and its front faces its way; one on a floor faces the sky, its design's top away from
 * the reader; one under a ceiling faces the ground, its top toward the reader looking up at it.
 */
public record Lie(Direction facing, Plane plane) {
    /** A sign standing upright, facing a way. */
    public static Lie upright(Direction facing) {
        return new Lie(facing, Plane.UPRIGHT);
    }

    /** To the reader's right: its space's x in the world. */
    public Direction right() {
        return facing.getCounterClockWise();
    }

    /** Up its design: its space's y in the world. */
    public Direction up() {
        return switch (plane) {
            case UPRIGHT -> Direction.UP;
            case FLOOR -> facing.getOpposite();
            case CEILING -> facing;
        };
    }

    /** Out of its front, toward its reader: its space's z in the world. */
    public Direction out() {
        return switch (plane) {
            case UPRIGHT -> facing;
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
        };
    }
}
