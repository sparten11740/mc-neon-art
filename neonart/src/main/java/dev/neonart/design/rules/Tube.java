package dev.neonart.design.rules;

import java.util.List;

/**
 * One neon tube: the points it passes through in order, whether it closes into a loop from its last point back to its
 * first, its color as 24-bit RGB, its thickness and its effect. Its points' places are held to its design's grid by the
 * design.
 */
public record Tube(List<Point> points, boolean closed, int color, Thickness thickness, Effect effect) {
    public Tube {
        points = List.copyOf(points);
        int fewest = closed ? Limits.MIN_LOOP_POINTS : Limits.MIN_TUBE_POINTS;
        if (points.size() < fewest || points.size() > Limits.MAX_TUBE_POINTS) {
            throw new IllegalArgumentException("a tube of " + points.size() + " points, not " + fewest + " to "
                + Limits.MAX_TUBE_POINTS);
        }
        if ((color & 0xFFFFFF) != color) {
            throw new IllegalArgumentException("a color past 24-bit RGB: " + Integer.toHexString(color));
        }
        if (thickness == null || effect == null) {
            throw new IllegalArgumentException("a tube with no thickness or effect");
        }
    }

    /** An open tube through these points, in a color, regular and steady. */
    public static Tube open(int color, List<Point> points) {
        return new Tube(points, false, color, Thickness.REGULAR, Effect.STEADY);
    }

    /** A tube closed into a loop through these points, in a color, regular and steady. */
    public static Tube loop(int color, List<Point> points) {
        return new Tube(points, true, color, Thickness.REGULAR, Effect.STEADY);
    }

    /** The same tube through other points. */
    public Tube withPoints(List<Point> newPoints) {
        return new Tube(newPoints, closed, color, thickness, effect);
    }

    /** The same tube in another color. */
    public Tube withColor(int newColor) {
        return new Tube(points, closed, newColor, thickness, effect);
    }

    /** The same tube in another thickness. */
    public Tube withThickness(Thickness newThickness) {
        return new Tube(points, closed, color, newThickness, effect);
    }

    /** The same tube with another effect. */
    public Tube withEffect(Effect newEffect) {
        return new Tube(points, closed, color, thickness, newEffect);
    }

    /** Whether every point lies within a grid so many pixels across and up, edges included. */
    public boolean fitsWithin(int pixelsAcross, int pixelsUp) {
        return points.stream().allMatch(point -> point.x() <= pixelsAcross && point.y() <= pixelsUp);
    }
}
