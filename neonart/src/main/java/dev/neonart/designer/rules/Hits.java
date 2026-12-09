package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubePath;
import java.util.List;
import java.util.Optional;

/**
 * What a click on the designer's grid lands on, in the grid's pixels: the nearest point of a tube, or the nearest tube,
 * within a reach the screen gives (a few screen pixels, however large the grid is drawn). Where two are as near, the
 * one drawn later, over the other, is hit.
 */
public final class Hits {
    // How closely a tube's curve is followed to find how near a click is to it, in pixels.
    private static final double TRACED = 0.25;

    /** A tube's point: the tube's place among the design's, and the point's among the tube's. */
    public record PointHit(int tube, int point) {
    }

    private Hits() {
    }

    /** The point nearest a place, within a reach; nothing where none is. */
    public static Optional<PointHit> point(Design design, double x, double y, double reach) {
        PointHit nearest = null;
        double best = reach;
        List<Tube> tubes = design.tubes();
        for (int tube = 0; tube < tubes.size(); tube++) {
            List<Point> points = tubes.get(tube).points();
            for (int point = 0; point < points.size(); point++) {
                double away = Math.hypot(points.get(point).x() - x, points.get(point).y() - y);
                nearest = away <= best ? new PointHit(tube, point) : nearest;
                best = Math.min(best, away);
            }
        }
        return Optional.ofNullable(nearest);
    }

    /**
     * The tube a click at a place selects, as Edit has it: the tube of the point nearest it within a reach, or else the
     * one whose curve passes nearest; -1 where none does.
     */
    public static int selected(Design design, double x, double y, double reach) {
        return point(design, x, y, reach).map(PointHit::tube).orElseGet(() -> tube(design, x, y, reach));
    }

    /** The tube whose curve passes nearest a place, within a reach; -1 where none does. */
    public static int tube(Design design, double x, double y, double reach) {
        int nearest = -1;
        double best = reach;
        List<Tube> tubes = design.tubes();
        for (int tube = 0; tube < tubes.size(); tube++) {
            double away = toCurve(tubes.get(tube), x, y);
            if (away <= best) {
                best = away;
                nearest = tube;
            }
        }
        return nearest;
    }

    /** How far a place lies from a tube's curve, in pixels. */
    static double toCurve(Tube tube, double x, double y) {
        float[] path = TubePath.sample(tube, TRACED);
        int samples = path.length / 2;
        double best = Double.MAX_VALUE;
        int pieces = tube.closed() ? samples : samples - 1;
        for (int i = 0; i < pieces; i++) {
            int next = (i + 1) % samples;
            best = Math.min(best, toPiece(x, y, path[2 * i], path[2 * i + 1], path[2 * next], path[2 * next + 1]));
        }
        return best;
    }

    private static double toPiece(double x, double y, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double squared = dx * dx + dy * dy;
        double t = squared == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / squared));
        return Math.hypot(x - ax - t * dx, y - ay - t * dy);
    }
}
