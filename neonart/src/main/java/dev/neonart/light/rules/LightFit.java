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
    // How far a light lying along a cell's edge is moved off it, in pixels: twice as far as a cell's light needs.
    private static final double OFF_EDGE = 2 * StandInShares.IN_CELL;

    /**
     * A light along the sign from one end to the other, in pixels, in a color as RGB, its rank among its color's, and
     * its share, from 0 to 1, of the game light of the cells it stands in for ({@link StandInShares}).
     */
    public record Segment(float x1, float y1, float x2, float y2, int color, int rank, float share) {
        /** How long it is, in pixels. */
        public double length() {
            return Math.hypot(x2 - x1, y2 - y1);
        }

        /** The same light with another share of its cells' game light. */
        public Segment withShare(float share) {
            return new Segment(x1, y1, x2, y2, color, rank, share);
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

    /** A design's lights, at most so many, longest first, each with its share of its cells' game light. */
    public static List<Segment> fit(Design design, int most) {
        List<Piece> pieces = new ArrayList<>();
        for (Tube tube : design.tubes()) {
            for (double[] line : simplified(TubePath.sample(tube, SAMPLED), tube.closed())) {
                pieces.add(Piece.of(line[0], line[1], line[2], line[3], tube.color() & 0xFFFFFF));
            }
        }
        merge(pieces);
        pieces.sort(Comparator.comparingDouble((Piece piece) -> -piece.length()));
        List<Segment> kept = new ArrayList<>();
        for (Piece piece : pieces.subList(0, Math.min(most, pieces.size()))) {
            int rank = (int) kept.stream().filter(segment -> segment.color() == piece.color()).count();
            kept.add(offEdges(new Segment((float) piece.x1(), (float) piece.y1(), (float) piece.x2(),
                (float) piece.y2(), piece.color(), rank, 1), design));
        }
        return StandInShares.shared(design, kept);
    }

    /**
     * A light lying along a cell's edge, across or up, which a light renderer counts in neither cell beside it ({@link
     * StandInShares}), moved half a pixel off the edge toward the sign's middle, so it stands in for the cells on that
     * side; any other light as it is.
     */
    static Segment offEdges(Segment light, Design design) {
        boolean across = onEdge(light.y1(), light.y2());
        boolean up = onEdge(light.x1(), light.x2());
        float y1 = across ? offEdge(light.y1(), design.height()) : light.y1();
        float y2 = across ? offEdge(light.y2(), design.height()) : light.y2();
        float x1 = up ? offEdge(light.x1(), design.width()) : light.x1();
        float x2 = up ? offEdge(light.x2(), design.width()) : light.x2();
        return new Segment(x1, y1, x2, y2, light.color(), light.rank(), light.share());
    }

    // Whether a light's two ends, along one axis, both lie on the same cell edge, as near as a cell's light counts it.
    private static boolean onEdge(float one, float other) {
        double edge = nearestEdge(one);
        return Math.abs(one - edge) <= StandInShares.IN_CELL && Math.abs(other - edge) <= StandInShares.IN_CELL;
    }

    // Half a pixel off the cell edge nearest a place, toward the middle of a sign so many cells long; down, or left,
    // from an edge at the middle.
    private static float offEdge(float at, int cells) {
        double edge = nearestEdge(at);
        return (float) (edge + (edge < cells * Limits.PIXELS / 2.0 ? OFF_EDGE : -OFF_EDGE));
    }

    private static double nearestEdge(double at) {
        return Math.round(at / Limits.PIXELS) * (double) Limits.PIXELS;
    }

    /** A straight piece being fitted, in a color, with its length and the way it runs worked out once. */
    private record Piece(double x1, double y1, double x2, double y2, int color, double length, double ux, double uy) {
        static Piece of(double x1, double y1, double x2, double y2, int color) {
            double length = Math.hypot(x2 - x1, y2 - y1);
            return new Piece(x1, y1, x2, y2, color, length, (x2 - x1) / length, (y2 - y1) / length);
        }

        // Whether another piece could be merged with this one at all: the same color, and within two BESIDE of its
        // bounds, which holds every place within BESIDE of it measured along and across it.
        boolean near(Piece other) {
            double margin = 2 * BESIDE;
            return color == other.color
                && Math.max(other.x1, other.x2) >= Math.min(x1, x2) - margin
                && Math.min(other.x1, other.x2) <= Math.max(x1, x2) + margin
                && Math.max(other.y1, other.y2) >= Math.min(y1, y2) - margin
                && Math.min(other.y1, other.y2) <= Math.max(y1, y2) + margin;
        }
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
     * where one lies within {@link #BESIDE} of the other's line and they overlap or come within it end to end: into
     * one along the other's way, on the line between theirs, from the farthest back of their ends to the farthest on.
     * Each piece is matched against the others once, and again only as it grows, so the pieces are matched in time
     * growing with their count squared.
     */
    private static void merge(List<Piece> pieces) {
        for (int a = 0; a < pieces.size(); a++) {
            for (int grown = mergeInto(pieces, a); grown >= 0; grown = mergeInto(pieces, grown)) {
                // The grown piece's place now: every piece before it is scanned, every piece after it still to be.
                a = grown;
            }
        }
    }

    // Merges into a piece the first other it may be merged with, before or after it; where the piece grown lies now,
    // one place back where the other lay before it, or -1 where there was none.
    private static int mergeInto(List<Piece> pieces, int a) {
        Piece piece = pieces.get(a);
        for (int b = 0; b < pieces.size(); b++) {
            Piece other = pieces.get(b);
            if (b == a || !piece.near(other)) {
                continue;
            }
            Piece both = merged(piece, other);
            both = both != null ? both : merged(other, piece);
            if (both != null) {
                pieces.set(a, both);
                pieces.remove(b);
                return b < a ? a - 1 : a;
            }
        }
        return -1;
    }

    // Two pieces as one along the first's way, or null where the second does not run the same way close beside it.
    private static Piece merged(Piece a, Piece b) {
        if (Math.abs(a.ux() * b.ux() + a.uy() * b.uy()) < SAME_WAY) {
            return null;
        }
        double off1 = across(a, b.x1(), b.y1());
        double off2 = across(a, b.x2(), b.y2());
        if (Math.abs(off1) > BESIDE || Math.abs(off2) > BESIDE) {
            return null;
        }
        double along1 = along(a, b.x1(), b.y1());
        double along2 = along(a, b.x2(), b.y2());
        if (Math.min(along1, along2) > a.length() + BESIDE || Math.max(along1, along2) < -BESIDE) {
            return null;
        }
        double back = Math.min(0, Math.min(along1, along2));
        double on = Math.max(a.length(), Math.max(along1, along2));
        double offset = (off1 + off2) / 4;
        double x = a.x1() - a.uy() * offset;
        double y = a.y1() + a.ux() * offset;
        return Piece.of(x + a.ux() * back, y + a.uy() * back, x + a.ux() * on, y + a.uy() * on, a.color());
    }

    private static double along(Piece piece, double x, double y) {
        return (x - piece.x1()) * piece.ux() + (y - piece.y1()) * piece.uy();
    }

    private static double across(Piece piece, double x, double y) {
        return -(x - piece.x1()) * piece.uy() + (y - piece.y1()) * piece.ux();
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
