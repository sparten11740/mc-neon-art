package dev.neonart.tube.rules;

import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The path a tube runs along, sampled into a polyline in its design's pixels: through each of its points, straight
 * into and out of a sharp one, and curving through a smooth one along a centripetal Catmull-Rom spline, which neither
 * overshoots into loops nor cusps where points crowd. A piece's curve at a sharp end, or at an open tube's own end,
 * leaves along the piece's chord, as though the point before it lay straight behind. Each piece is cut in half until
 * every cut lies within a tolerance of its curve, up to {@value #MOST_CUTS} cuts, so a straight piece is one line and
 * a tight bend many.
 */
public final class TubePath {
    /** The most lines one piece is sampled into, however tight its bend. */
    public static final int MOST_CUTS = 16;
    /** The most a line of a corner bent round an arc turns from the one before, in degrees. */
    public static final int ARC_STEP_DEGREES = 30;
    // The sharpest turn bent round an arc, in radians: past it, a turn is nearly straight back on itself.
    private static final double RETRACE = Math.toRadians(170);
    // The smallest arc a corner is bent round, in pixels: a corner between lines too short for more is left sharp.
    private static final double SMALLEST_BEND = 0.05;
    // How far the centripetal spline weighs the distance between points: 0.5, between uniform (0) and chordal (1).
    private static final double ALPHA = 0.5;

    private TubePath() {
    }

    /**
     * The tube's polyline, x and y in turn, each of its points among them in order; a closed tube's last line runs
     * from its last sample back to its first, which is not repeated.
     */
    public static float[] sample(Tube tube, double tolerance) {
        List<Point> points = tube.points();
        int pieces = pieces(tube);
        FloatList out = new FloatList(points.size() * 4);
        for (int piece = 0; piece < pieces; piece++) {
            out.add(points.get(piece).x(), points.get(piece).y());
            double[][] controls = controls(tube, piece);
            if (controls != null) {
                cut(controls, 0, 1, tolerance, MOST_CUTS, out);
            }
        }
        if (!tube.closed()) {
            Point last = points.get(points.size() - 1);
            out.add(last.x(), last.y());
        }
        return out.toArray();
    }

    /**
     * How far along a sampled path ({@link #sample}) each of its samples lies from its first, in pixels, and for a
     * closed path, last, how far back round to its first: its length.
     */
    public static float[] along(float[] path, boolean closed) {
        int samples = path.length / 2;
        float[] along = new float[closed ? samples + 1 : samples];
        for (int i = 1; i < along.length; i++) {
            int from = 2 * (i - 1);
            int to = 2 * (i % samples);
            along[i] = along[i - 1] + (float) Math.hypot(path[to] - path[from], path[to + 1] - path[from + 1]);
        }
        return along;
    }

    /**
     * A sampled path with each corner sharper than a right angle bent round an arc, as glass is bent, since no tube can
     * be folded to a point: an arc of a radius, or a smaller one where the lines either side are too short for it, cut
     * into lines turning by at most {@value #ARC_STEP_DEGREES} degrees each, so a tube drawn along it keeps its whole
     * width round the corner. An open path's ends are left as they are, and so is a turn nearly straight back on
     * itself, as a letter drawn in one stroke retraces its bar.
     */
    public static float[] rounded(float[] path, boolean closed, float radius) {
        return roundedAlong(path, closed, radius).path();
    }

    /**
     * A sampled path {@link #rounded}, with how far along the path as it was each of its samples lies, in pixels: an
     * arc's samples spread evenly between the places it leaves the lines either side; and for a closed path, last, how
     * far round to its first sample again. A crossing found along the path as it was, or an effect's place along it,
     * keeps its place along the path rounded. Where a closed path's first sample is a corner bent round, the arc's
     * first sample lies a little before the start, at less than nothing along it.
     */
    public static Rounded roundedAlong(float[] path, boolean closed, float radius) {
        int samples = path.length / 2;
        float[] was = along(path, closed);
        FloatList out = new FloatList(path.length);
        FloatList alongs = new FloatList(samples + 2);
        for (int i = 0; i < samples; i++) {
            boolean end = !closed && (i == 0 || i == samples - 1);
            if (end || !bent(path, new int[] {Math.floorMod(i - 1, samples), i, (i + 1) % samples}, radius, was[i],
                out, alongs)) {
                out.add(path[2 * i], path[2 * i + 1]);
                alongs.add(was[i]);
            }
        }
        float[] along = alongs.toArray();
        if (closed) {
            along = Arrays.copyOf(along, along.length + 1);
            along[along.length - 1] = along[0] + was[samples];
        }
        return new Rounded(out.toArray(), along);
    }

    /**
     * A path with its sharp corners bent round, x and y in turn, and how far along the path as it was each sample lies,
     * in pixels, a closed path's last how far round to its first again ({@link #roundedAlong}).
     */
    public record Rounded(float[] path, float[] along) {
    }

    // A corner, by its sample and those either side, sharper than a right angle bent round an arc, its samples added,
    // with how far along the path as it was each lies, the corner at was; false where it is gentler, turns nearly
    // straight back, or has no room for an arc, and nothing is added.
    private static boolean bent(float[] path, int[] corner, float radius, float was, FloatList out,
        FloatList alongs) {
        int before = corner[0];
        int at = corner[1];
        int after = corner[2];
        double inX = path[2 * at] - path[2 * before];
        double inY = path[2 * at + 1] - path[2 * before + 1];
        double outX = path[2 * after] - path[2 * at];
        double outY = path[2 * after + 1] - path[2 * at + 1];
        double inLength = Math.hypot(inX, inY);
        double outLength = Math.hypot(outX, outY);
        if (inLength == 0 || outLength == 0) {
            return false;
        }
        double turn = Math.acos(Math.max(-1, Math.min(1, (inX * outX + inY * outY) / (inLength * outLength))));
        double reach = Math.min(radius * Math.tan(turn / 2), Math.min(inLength, outLength) / 2);
        double bend = reach / Math.tan(turn / 2);
        if (turn <= Math.PI / 2 + 1e-6 || turn >= RETRACE || bend < SMALLEST_BEND) {
            return false;
        }
        double side = Math.signum(inX * outY - inY * outX);
        double fromX = path[2 * at] - inX / inLength * reach;
        double fromY = path[2 * at + 1] - inY / inLength * reach;
        double middleX = fromX - inY / inLength * bend * side;
        double middleY = fromY + inX / inLength * bend * side;
        double start = Math.atan2(fromY - middleY, fromX - middleX);
        int steps = (int) Math.ceil(turn / Math.toRadians(ARC_STEP_DEGREES));
        for (int step = 0; step <= steps; step++) {
            double angle = start + side * turn * step / steps;
            out.add((float) (middleX + bend * Math.cos(angle)), (float) (middleY + bend * Math.sin(angle)));
            alongs.add((float) (was - reach + 2 * reach * step / steps));
        }
        return true;
    }

    /**
     * A sampled path with each line longer than a length cut into as few equal lines as are no longer, a closed path's
     * line back to its first sample among them: the same path, with samples along its long lines for what varies
     * along a tube to vary at.
     */
    public static float[] cut(float[] path, boolean closed, float longest) {
        int samples = path.length / 2;
        int lines = closed ? samples : samples - 1;
        FloatList out = new FloatList(path.length);
        for (int line = 0; line < lines; line++) {
            float fromX = path[2 * line];
            float fromY = path[2 * line + 1];
            float toX = path[2 * ((line + 1) % samples)];
            float toY = path[2 * ((line + 1) % samples) + 1];
            int pieces = Math.max(1, (int) Math.ceil(Math.hypot(toX - fromX, toY - fromY) / longest));
            for (int piece = 0; piece < pieces; piece++) {
                out.add(fromX + (toX - fromX) * piece / pieces, fromY + (toY - fromY) * piece / pieces);
            }
        }
        if (!closed) {
            out.add(path[path.length - 2], path[path.length - 1]);
        }
        return out.toArray();
    }

    /** One piece of the tube's polyline, x and y in turn, from the piece's first point to its second, both included. */
    public static float[] piece(Tube tube, int piece, double tolerance) {
        Point from = point(tube, piece);
        Point to = point(tube, piece + 1);
        FloatList out = new FloatList(8);
        out.add(from.x(), from.y());
        double[][] controls = controls(tube, piece);
        if (controls != null) {
            cut(controls, 0, 1, tolerance, MOST_CUTS, out);
        }
        out.add(to.x(), to.y());
        return out.toArray();
    }

    /**
     * The pieces whose path a point of the tube shapes, by its place or its sharpness, in order: each piece's path
     * follows from its own two points and the one on either side, so the two pieces either side of the point and one
     * more each way, counted round where the tube is closed. Any other piece runs the same with the point elsewhere.
     */
    public static List<Integer> shapedBy(Tube tube, int point) {
        int pieces = pieces(tube);
        return IntStream.rangeClosed(point - 2, point + 1)
            .map(piece -> tube.closed() ? Math.floorMod(piece, pieces) : piece)
            .filter(piece -> piece >= 0 && piece < pieces).distinct().sorted().boxed().toList();
    }

    /** How many pieces run between the tube's points: one fewer than its points, or as many where it is closed. */
    public static int pieces(Tube tube) {
        return tube.closed() ? tube.points().size() : tube.points().size() - 1;
    }

    /**
     * Where along a piece of the tube its path runs, a fraction of the way from the piece's first point (0) to its
     * second (1), in pixels as x and y.
     */
    public static double[] at(Tube tube, int piece, double along) {
        double[][] controls = controls(tube, piece);
        if (controls == null) {
            Point from = point(tube, piece);
            Point to = point(tube, piece + 1);
            return new double[] {from.x() + (to.x() - from.x()) * along, from.y() + (to.y() - from.y()) * along};
        }
        return spline(controls, along);
    }

    // Adds the samples strictly between two fractions of a piece, while the curve's middle strays from their line.
    private static void cut(double[][] controls, double from, double to, double tolerance, int cuts,
        FloatList out) {
        if (cuts <= 1) {
            return;
        }
        double[] start = spline(controls, from);
        double[] end = spline(controls, to);
        double half = (from + to) / 2;
        double[] middle = spline(controls, half);
        double strays = distanceToLine(middle, start, end);
        double quarter = distanceToLine(spline(controls, (from + half) / 2), start, end);
        double threeQuarters = distanceToLine(spline(controls, (half + to) / 2), start, end);
        if (Math.max(strays, Math.max(quarter, threeQuarters)) <= tolerance) {
            return;
        }
        cut(controls, from, half, tolerance, cuts / 2, out);
        out.add((float) middle[0], (float) middle[1]);
        cut(controls, half, to, tolerance, cuts / 2, out);
    }

    /**
     * The four control points of a piece's spline, or null where it is a straight line: both its ends sharp (an open
     * tube's own ends count as sharp), or its four points in one line.
     */
    private static double[][] controls(Tube tube, int piece) {
        Point from = point(tube, piece);
        Point to = point(tube, piece + 1);
        boolean bendsAtStart = !from.sharp() && (tube.closed() || piece > 0);
        boolean bendsAtEnd = !to.sharp() && (tube.closed() || piece + 1 < tube.points().size() - 1);
        if (!bendsAtStart && !bendsAtEnd) {
            return null;
        }
        double[] before = bendsAtStart ? xy(point(tube, piece - 1)) : mirrored(from, to);
        double[] after = bendsAtEnd ? xy(point(tube, piece + 2)) : mirrored(to, from);
        double[][] controls = {before, xy(from), xy(to), after};
        return inOneLine(controls) ? null : controls;
    }

    // The tube's point at an index, counted round where it is closed and held to its ends where it is not.
    private static Point point(Tube tube, int index) {
        int size = tube.points().size();
        return tube.points().get(tube.closed() ? Math.floorMod(index, size) : Math.max(0, Math.min(size - 1, index)));
    }

    // A point mirrored through another: the one as far behind it as the other lies ahead.
    private static double[] mirrored(Point through, Point other) {
        return new double[] {2.0 * through.x() - other.x(), 2.0 * through.y() - other.y()};
    }

    private static double[] xy(Point point) {
        return new double[] {point.x(), point.y()};
    }

    private static boolean inOneLine(double[][] controls) {
        for (int i = 0; i < controls.length; i++) {
            if (i != 1 && i != 2 && distanceToLine(controls[i], controls[1], controls[2]) > 1e-9) {
                return false;
            }
        }
        return true;
    }

    /**
     * The centripetal Catmull-Rom spline's point between its middle two controls, by Barry and Goldman's pyramid:
     * knots spaced by the square root of each distance between controls.
     */
    private static double[] spline(double[][] p, double along) {
        double t0 = 0;
        double t1 = t0 + Math.pow(distance(p[0], p[1]), ALPHA);
        double t2 = t1 + Math.pow(distance(p[1], p[2]), ALPHA);
        double t3 = t2 + Math.pow(distance(p[2], p[3]), ALPHA);
        double t = t1 + (t2 - t1) * along;
        double[] a1 = lerp(p[0], p[1], t0, t1, t);
        double[] a2 = lerp(p[1], p[2], t1, t2, t);
        double[] a3 = lerp(p[2], p[3], t2, t3, t);
        double[] b1 = lerp(a1, a2, t0, t2, t);
        double[] b2 = lerp(a2, a3, t1, t3, t);
        return lerp(b1, b2, t1, t2, t);
    }

    // The point between two at a knot's value, where the first stands at one knot and the second at the other.
    private static double[] lerp(double[] a, double[] b, double ta, double tb, double t) {
        if (tb == ta) {
            return a.clone();
        }
        double wa = (tb - t) / (tb - ta);
        double wb = (t - ta) / (tb - ta);
        return new double[] {wa * a[0] + wb * b[0], wa * a[1] + wb * b[1]};
    }

    private static double distance(double[] a, double[] b) {
        return Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    /** How far a point lies from the line through two others, or from the first where they lie in one place. */
    static double distanceToLine(double[] point, double[] a, double[] b) {
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            return distance(point, a);
        }
        return Math.abs(dx * (a[1] - point[1]) - dy * (a[0] - point[0])) / length;
    }

    /** A growing list of floats, so sampling boxes none. */
    private static final class FloatList {
        private float[] values;
        private int size;

        FloatList(int capacity) {
            values = new float[Math.max(4, capacity)];
        }

        void add(float value) {
            if (size + 1 > values.length) {
                values = java.util.Arrays.copyOf(values, values.length * 2);
            }
            values[size++] = value;
        }

        void add(float x, float y) {
            if (size + 2 > values.length) {
                values = java.util.Arrays.copyOf(values, values.length * 2);
            }
            values[size++] = x;
            values[size++] = y;
        }

        float[] toArray() {
            return java.util.Arrays.copyOf(values, size);
        }
    }
}
