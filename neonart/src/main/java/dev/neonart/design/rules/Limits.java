package dev.neonart.design.rules;

/**
 * How large a design may be, which every design is held to as it is made, so a save, a packet or the designer can never
 * hand the game one past them: its size in blocks, its tubes and their points. A point lies on the design's grid of
 * {@link #PIXELS} to a block, the game's own pixels.
 */
public final class Limits {
    /** The grid's steps to a block, along each side: the game's pixels. */
    public static final int PIXELS = 16;
    /** The most blocks a design runs across. */
    public static final int MAX_WIDTH = 8;
    /** The most blocks a design runs up. */
    public static final int MAX_HEIGHT = 6;
    /** The most blocks a design covers in all, so the widest is not also the tallest. */
    public static final int MAX_AREA = 24;
    /** The most tubes in a design. */
    public static final int MAX_TUBES = 64;
    /** The fewest points a tube has: its two ends. */
    public static final int MIN_TUBE_POINTS = 2;
    /** The fewest points a closed tube has, so its loop encloses something. */
    public static final int MIN_LOOP_POINTS = 3;
    /** The most points in a tube. */
    public static final int MAX_TUBE_POINTS = 128;
    /** The most points in a design, all its tubes together. */
    public static final int MAX_POINTS = 1024;

    private Limits() {
    }

    /** Whether a design may be so many blocks across and up. */
    public static boolean sizeFits(int width, int height) {
        return width >= 1 && height >= 1 && width <= MAX_WIDTH && height <= MAX_HEIGHT && width * height <= MAX_AREA;
    }
}
