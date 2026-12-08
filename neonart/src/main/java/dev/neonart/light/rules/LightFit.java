package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A design's tubes as a few segment lights, in the sign's own space ({@link dev.neonart.tube.rules.TubeMesh}'s, in
 * pixels): each tube's path simplified to within half a block, its straight pieces of one color merged where they run
 * the same way close beside each other, the longest kept first, at most 8 for a sign (4 for a single block). Each
 * light keeps its color and its rank among its color's lights, longest first, so a light can be known by those
 * whatever the sign's other colors do.
 */
public final class LightFit {
    /** The most lights a sign of more than one block casts. */
    public static final int MOST = 8;
    /** The most lights a sign of a single block casts. */
    public static final int MOST_ONE_BLOCK = 4;
    // How far a light may stray from its tube, in pixels: half a block.
    private static final double STRAY = Limits.PIXELS / 2.0;
    // How closely a tube's samples follow its curve before it is simplified, in pixels: far closer than a light strays.
    // A straight piece is sampled at its two ends alone.
    private static final double SAMPLED = 0.5;
    // How close beside each other, and how near end to end, two pieces lie to be merged, in pixels.
    private static final double BESIDE = 4;
    // How nearly two pieces run the same way to be merged: the cosine of 20 degrees.
    private static final double SAME_WAY = Math.cos(Math.toRadians(20));

    /** A light along the sign from one end to the other, in pixels, in a color as RGB, its rank among its color's. */
    public record Segment(float x1, float y1, float x2, float y2, int color, int rank) {
        /** How long it is, in pixels. */
        public double length() {
            return Math.hypot(x2 - x1, y2 - y1);
        }
    }

    private LightFit() {
    }

    /** The most lights a design casts: fewer for a single block. */
    public static int mostFor(Design design) {
        return design.width() * design.height() == 1 ? MOST_ONE_BLOCK : MOST;
    }

    /** A design's lights, at most as many as it casts, longest first. */
    public static List<Segment> fit(Design design) {
        return fit(design, mostFor(design));
    }

    /** A design's lights, at most so many, longest first. */
    public static List<Segment> fit(Design design, int most) {
        List<double[]> pieces = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (Tube tube : design.tubes()) {
            for (double[] piece : simplified(TubePath.sample(tube, SAMPLED), tube.closed())) {
                pieces.add(piece);
                colors.add(tube.color() & 0xFFFFFF);
            }
        }
        merge(pieces, colors);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingDouble((Integer i) -> -length(pieces.get(i))));
        List<Segment> kept = new ArrayList<>();
        for (int i : order.subList(0, Math.min(most, order.size()))) {
            double[] piece = pieces.get(i);
            int color = colors.get(i);
            int rank = (int) kept.stream().filter(segment -> segment.color() == color).count();
            kept.add(new Segment((float) piece[0], (float) piece[1], (float) piece[2], (float) piece[3], color, rank));
        }
        return List.copyOf(kept);
    }

    /**
     * A sampled path's straight pieces, each from one kept sample to the next, as x1 y1 x2 y2: the samples it keeps
     * those the path strays from a straight line most, until it strays no farther than {@link #STRAY} (Ramer, Douglas
     * and Peucker's way). A closed path is cut in two first, at the sample farthest from its first.
     */
    static List<double[]> simplified(float[] path, boolean closed) {
        int samples = path.length / 2;
        List<Integer> kept = new ArrayList<>();
        if (closed) {
            int far = 0;
            for (int i = 1; i < samples; i++) {
                far = distance(path, 0, i) > distance(path, 0, far) ? i : far;
            }
            float[] round = new float[path.length + 2];
            System.arraycopy(path, 0, round, 0, path.length);
            round[path.length] = path[0];
            round[path.length + 1] = path[1];
            kept.add(0);
            keep(round, 0, far, kept);
            kept.add(far);
            keep(round, far, samples, kept);
            kept.add(samples);
            return lines(round, kept);
        }
        kept.add(0);
        keep(path, 0, samples - 1, kept);
        kept.add(samples - 1);
        return lines(path, kept);
    }

    // Adds, in order, the samples strictly between two kept ones that the path between them needs to stay within STRAY.
    private static void keep(float[] path, int from, int to, List<Integer> kept) {
        int farthest = -1;
        double most = STRAY;
        for (int i = from + 1; i < to; i++) {
            double strays = toPiece(path[2 * i], path[2 * i + 1], path, from, to);
            if (strays > most) {
                most = strays;
                farthest = i;
            }
        }
        if (farthest < 0) {
            return;
        }
        keep(path, from, farthest, kept);
        kept.add(farthest);
        keep(path, farthest, to, kept);
    }

    private static List<double[]> lines(float[] path, List<Integer> kept) {
        List<double[]> lines = new ArrayList<>();
        for (int i = 0; i + 1 < kept.size(); i++) {
            int a = kept.get(i);
            int b = kept.get(i + 1);
            if (distance(path, a, b) > 0) {
                lines.add(new double[] {path[2 * a], path[2 * a + 1], path[2 * b], path[2 * b + 1]});
            }
        }
        return lines;
    }

    /**
     * Merges, until none are left to merge, every two pieces of one color that run the same way within 20 degrees,
     * lie within {@link #BESIDE} of each other's line, and overlap or come within it end to end: into one along the
     * first's way, on the line between theirs, from the farthest back of their ends to the farthest on.
     */
    private static void merge(List<double[]> pieces, List<Integer> colors) {
        boolean merged = true;
        while (merged) {
            merged = false;
            for (int a = 0; a < pieces.size() && !merged; a++) {
                merged = mergeInto(pieces, colors, a);
            }
        }
    }

    // Merges into one piece the first after it it may be merged with; whether there was one.
    private static boolean mergeInto(List<double[]> pieces, List<Integer> colors, int a) {
        for (int b = a + 1; b < pieces.size(); b++) {
            double[] both = colors.get(a).equals(colors.get(b)) ? merged(pieces.get(a), pieces.get(b)) : null;
            if (both != null) {
                pieces.set(a, both);
                pieces.remove(b);
                colors.remove(b);
                return true;
            }
        }
        return false;
    }

    // Two pieces as one, or null where they do not run the same way close beside and near each other.
    private static double[] merged(double[] a, double[] b) {
        double length = length(a);
        double ux = (a[2] - a[0]) / length;
        double uy = (a[3] - a[1]) / length;
        double bx = (b[2] - b[0]) / length(b);
        double by = (b[3] - b[1]) / length(b);
        if (Math.abs(ux * bx + uy * by) < SAME_WAY) {
            return null;
        }
        double off1 = across(a, ux, uy, b[0], b[1]);
        double off2 = across(a, ux, uy, b[2], b[3]);
        if (Math.abs(off1) > BESIDE || Math.abs(off2) > BESIDE) {
            return null;
        }
        double along1 = along(a, ux, uy, b[0], b[1]);
        double along2 = along(a, ux, uy, b[2], b[3]);
        double back = Math.min(0, Math.min(along1, along2));
        double on = Math.max(length, Math.max(along1, along2));
        if (Math.min(along1, along2) > length + BESIDE || Math.max(along1, along2) < -BESIDE) {
            return null;
        }
        double offset = (off1 + off2) / 4;
        double nx = -uy * offset;
        double ny = ux * offset;
        return new double[] {a[0] + ux * back + nx, a[1] + uy * back + ny, a[0] + ux * on + nx, a[1] + uy * on + ny};
    }

    private static double along(double[] piece, double ux, double uy, double x, double y) {
        return (x - piece[0]) * ux + (y - piece[1]) * uy;
    }

    private static double across(double[] piece, double ux, double uy, double x, double y) {
        return -(x - piece[0]) * uy + (y - piece[1]) * ux;
    }

    private static double length(double[] piece) {
        return Math.hypot(piece[2] - piece[0], piece[3] - piece[1]);
    }

    private static double distance(float[] path, int a, int b) {
        return Math.hypot(path[2 * b] - path[2 * a], path[2 * b + 1] - path[2 * a + 1]);
    }

    // How far a point lies from the piece between two samples, not the line through them: a tube that doubles back
    // past a piece's end strays from it.
    private static double toPiece(double x, double y, float[] path, int from, int to) {
        double ax = path[2 * from];
        double ay = path[2 * from + 1];
        double dx = path[2 * to] - ax;
        double dy = path[2 * to + 1] - ay;
        double squared = dx * dx + dy * dy;
        double t = squared == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / squared));
        return Math.hypot(x - ax - t * dx, y - ay - t * dy);
    }
}
