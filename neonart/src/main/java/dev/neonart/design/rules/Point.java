package dev.neonart.design.rules;

/**
 * A point a tube passes through, on its design's grid: in pixels from the design's lower left corner as seen from the
 * front, x across and y up. A smooth point is one the tube bends through in a curve; a sharp one is a corner.
 */
public record Point(int x, int y, boolean sharp) {
    public Point {
        if (x < 0 || y < 0) {
            throw new IllegalArgumentException("a point off the grid: " + x + ", " + y);
        }
    }

    /** A smooth point. */
    public static Point smooth(int x, int y) {
        return new Point(x, y, false);
    }

    /** A sharp point, a corner. */
    public static Point sharp(int x, int y) {
        return new Point(x, y, true);
    }

    /** The same point, smooth or sharp as given. */
    public Point withSharp(boolean isSharp) {
        return new Point(x, y, isSharp);
    }

    /** The same kind of point, moved to another place. */
    public Point movedTo(int toX, int toY) {
        return new Point(toX, toY, sharp);
    }
}
