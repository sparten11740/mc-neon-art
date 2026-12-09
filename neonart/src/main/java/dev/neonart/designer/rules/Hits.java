package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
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

    /**
     * The tubes whose curves pass through a box, from x to x and y to y in pixels, either way round, in the design's
     * order.
     */
    public static List<Integer> within(Design design, double x1, double y1, double x2, double y2) {
        double left = Math.min(x1, x2);
        double right = Math.max(x1, x2);
        double bottom = Math.min(y1, y2);
        double top = Math.max(y1, y2);
        double[] box = {left, right, bottom, top};
        List<Integer> caught = new ArrayList<>();
        for (int tube = 0; tube < design.tubes().size(); tube++) {
            if (passes(design.tubes().get(tube), box)) {
                caught.add(tube);
            }
        }
        return caught;
    }

    // Whether any line of a tube's curve, followed to TRACED, passes through a box, left, right, bottom and top.
    private static boolean passes(Tube tube, double[] box) {
        float[] path = TubePath.sample(tube, TRACED);
        int samples = path.length / 2;
        int pieces = tube.closed() ? samples : samples - 1;
        for (int i = 0; i < pieces; i++) {
            int next = (i + 1) % samples;
            if (crosses(path[2 * i], path[2 * i + 1], path[2 * next], path[2 * next + 1], box)) {
                return true;
            }
        }
        return samples == 1 && crosses(path[0], path[1], path[0], path[1], box);
    }

    // Whether a line from one place to another passes through a box, left, right, bottom and top: the line clipped
    // to each of the box's sides in turn, as Liang and Barsky clip it, some of it left.
    private static boolean crosses(double ax, double ay, double bx, double by, double[] box) {
        double[] p = {-(bx - ax), bx - ax, -(by - ay), by - ay};
        double[] q = {ax - box[0], box[1] - ax, ay - box[2], box[3] - ay};
        double from = 0;
        double to = 1;
        for (int side = 0; side < 4; side++) {
            if (p[side] == 0 && q[side] < 0) {
                return false;
            }
            double t = p[side] == 0 ? 0 : q[side] / p[side];
            from = p[side] < 0 ? Math.max(from, t) : from;
            to = p[side] > 0 ? Math.min(to, t) : to;
        }
        return from <= to;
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
