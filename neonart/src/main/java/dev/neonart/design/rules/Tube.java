package dev.neonart.design.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * One neon tube: the points it passes through in order, whether it closes into a loop from its last point back to its
 * first, its color as 24-bit RGB, its thickness, its effect, and when and how fast that runs. No two points in a row
 * lie in the same place, its last and first included where it is closed, so every piece of it has a length that its
 * curve, its light and the hit tests divide by. Its points' places are held to its design's grid by the design.
 */
public record Tube(List<Point> points, boolean closed, int color, Thickness thickness, Effect effect, Timing timing) {
    public Tube {
        points = List.copyOf(points);
        int fewest = closed ? Limits.MIN_LOOP_POINTS : Limits.MIN_TUBE_POINTS;
        if (points.size() < fewest || points.size() > Limits.MAX_TUBE_POINTS) {
            throw new IllegalArgumentException("a tube of " + points.size() + " points, not " + fewest + " to "
                + Limits.MAX_TUBE_POINTS);
        }
        for (int i = 0; i < points.size(); i++) {
            boolean last = i == points.size() - 1;
            if ((!last || closed) && samePlace(points.get(i), points.get(last ? 0 : i + 1))) {
                throw new IllegalArgumentException("a tube with two points in a row at " + points.get(i).x() + ", "
                    + points.get(i).y());
            }
        }
        if ((color & 0xFFFFFF) != color) {
            throw new IllegalArgumentException("a color past 24-bit RGB: " + Integer.toHexString(color));
        }
        if (thickness == null || effect == null || timing == null) {
            throw new IllegalArgumentException("a tube with no thickness, effect or timing");
        }
    }

    /**
     * The points with each one lying where the one before it lies dropped, and for a closed tube its last too where it
     * lies on its first: what an editor hands a tube when a point is dragged onto its neighbor. What is left may be too
     * few for a tube ({@link Limits#MIN_TUBE_POINTS}, or {@link Limits#MIN_LOOP_POINTS} closed), which the editor
     * checks before making one, as the tube's constructor refuses it.
     */
    public static List<Point> withoutRepeats(List<Point> points, boolean closed) {
        List<Point> kept = new ArrayList<>(points.size());
        for (Point point : points) {
            if (kept.isEmpty() || !samePlace(kept.get(kept.size() - 1), point)) {
                kept.add(point);
            }
        }
        if (closed && kept.size() > 1 && samePlace(kept.get(0), kept.get(kept.size() - 1))) {
            kept.remove(kept.size() - 1);
        }
        return List.copyOf(kept);
    }

    private static boolean samePlace(Point a, Point b) {
        return a.x() == b.x() && a.y() == b.y();
    }

    /** An open tube through these points, in a color, regular and steady. */
    public static Tube open(int color, List<Point> points) {
        return new Tube(points, false, color, Thickness.REGULAR, Effect.STEADY, Timing.NONE);
    }

    /** A tube closed into a loop through these points, in a color, regular and steady. */
    public static Tube loop(int color, List<Point> points) {
        return new Tube(points, true, color, Thickness.REGULAR, Effect.STEADY, Timing.NONE);
    }

    /** The same tube through other points. */
    public Tube withPoints(List<Point> newPoints) {
        return new Tube(newPoints, closed, color, thickness, effect, timing);
    }

    /** The same tube in another color. */
    public Tube withColor(int newColor) {
        return new Tube(points, closed, newColor, thickness, effect, timing);
    }

    /** The same tube in another thickness. */
    public Tube withThickness(Thickness newThickness) {
        return new Tube(points, closed, color, newThickness, effect, timing);
    }

    /** The same tube with another effect, its timing kept. */
    public Tube withEffect(Effect newEffect) {
        return new Tube(points, closed, color, thickness, newEffect, timing);
    }

    /** The same tube with another timing. */
    public Tube withTiming(Timing newTiming) {
        return new Tube(points, closed, color, thickness, effect, newTiming);
    }

    /** Whether every point lies within a grid so many pixels across and up, edges included. */
    public boolean fitsWithin(int pixelsAcross, int pixelsUp) {
        return points.stream().allMatch(point -> point.x() <= pixelsAcross && point.y() <= pixelsUp);
    }
}
