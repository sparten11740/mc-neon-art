package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Numbers;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A design's tubes as a few segment lights, in the sign's own space ({@link dev.neonart.tube.rules.TubeMesh}'s, in
 * pixels): each tube's path simplified to within half a block, its straight pieces of one color, effect and timing
 * merged where they run the same way close beside each other, and of one tube too where its effect differs tube by tube
 * or along a tube, at most 8 kept for a sign (4 for a single block), longest first: each color's longest, a quarter
 * block long at least, for as many colors as half the lights, so a short tube of its own color lights the world in it
 * beside longer ones of another, then the longest of the rest. Each light keeps the stretch of its tube it lies along,
 * with the tube's effect and timing, to be lit as brightly as that is ({@link Stretch}), and its color and its rank
 * among its color's lights of its effect and timing, longest first, so a light can be known by those whatever the
 * sign's other colors and effects do. Every light is kept {@link #INSIDE} inside the sign's border, so it stands in for
 * no block beyond the sign, a lamp or another sign there, as Luminel counts the blocks a light touches; the edges
 * between the sign's own cells are not kept clear, so a light along one stands in for both.
 */
public final class LightFit {
    // The shortest piece, in pixels, that keeps a light for its color however long the other colors' are: a quarter
    // block, so a dot of a color takes none from a tube.
    private static final double OWN = 4;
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
    /** How far inside the sign's border every light is kept, in pixels: twice what touches a block beyond it. */
    public static final double INSIDE = 0.5;
    // How nearly two pieces run the same way to be merged: the cosine of 20 degrees.
    private static final double SAME_WAY = Math.cos(Math.toRadians(20));

    /**
     * A light along the sign from one end to the other, in pixels, in a color as RGB, by which its kind is known, its
     * rank among its color's of its effect, its share, from 0 to 1, of the game light of the cells it stands in for
     * ({@link StandInShares}), the stretch of its tube it lies along, and the color it casts, as RGB: its own, or for a
     * light merged from lights of other colors, theirs mixed ({@link LightColors}).
     */
    public record Segment(float x1, float y1, float x2, float y2, int color, int rank, float share, Stretch stretch,
        int cast) {
        /** A light casting its own color. */
        public Segment(float x1, float y1, float x2, float y2, int color, int rank, float share, Stretch stretch) {
            this(x1, y1, x2, y2, color, rank, share, stretch, color);
        }

        /** A steady tube's light. */
        public Segment(float x1, float y1, float x2, float y2, int color, int rank, float share) {
            this(x1, y1, x2, y2, color, rank, share, Stretch.STEADY);
        }

        /** How long it is, in pixels. */
        public double length() {
            return Math.hypot(x2 - x1, y2 - y1);
        }

        /** How far a place lies from it, its nearest point on it, in pixels. */
        public double distanceTo(double x, double y) {
            double dx = x2 - x1;
            double dy = y2 - y1;
            double squared = dx * dx + dy * dy;
            double along = squared == 0 ? 0 : Numbers.clamp(((x - x1) * dx + (y - y1) * dy) / squared, 0, 1);
            return Math.hypot(x - x1 - along * dx, y - y1 - along * dy);
        }

        /** The same light with another share of its cells' game light. */
        public Segment withShare(float share) {
            return new Segment(x1, y1, x2, y2, color, rank, share, stretch, cast);
        }

        /** The same light casting another color, as RGB. */
        public Segment withCast(int other) {
            return new Segment(x1, y1, x2, y2, color, rank, share, stretch, other);
        }
    }

    /**
     * The stretch of a tube a light lies along, with the tube's effect and timing: the tube by its place among the
     * design's, the shares of its length the stretch runs between, from its start, and its length in pixels. A light
     * merged from stretches of several tubes, as one of an effect alike on every tube and all along one may be ({@link
     * Effects#uniform}), keeps one of theirs, and one merged from a tube's stretches runs from the first's start to
     * the last's end.
     */
    public record Stretch(Animation animation, int tube, float from, float to, float length) {
        /** A steady tube's stretch, whichever. */
        public static final Stretch STEADY = new Stretch(Animation.STEADY, 0, 0, 1, 1);

        /**
         * How bright a light along the stretch is at a moment of the game's clock, in ticks, on a sign at a place
         * packed as a long: as the stretch is as a whole ({@link Effects#over}).
         */
        public float brightness(double ticks, long place) {
            return Effects.over(animation, ticks, Effects.seed(place, tube), from, to, length);
        }

        /**
         * Whether lights along this stretch and another are as bright as each other at every moment: of one animation,
         * alike on every tube, or along the same stretch of one tube.
         */
        public boolean inStepWith(Stretch other) {
            return animation.equals(other.animation) && (Effects.uniform(animation.effect()) || equals(other));
        }

        // This stretch and another of the same tube's as one, from the start of either to the end of either; this
        // stretch where the effect is alike on every tube and all along one.
        Stretch and(Stretch other) {
            return Effects.uniform(animation.effect()) ? this
                : new Stretch(animation, tube, Math.min(from, other.from), Math.max(to, other.to), length);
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
        for (int index = 0; index < design.tubes().size(); index++) {
            Tube tube = design.tubes().get(index);
            float[] path = TubePath.sample(tube, SAMPLED);
            float[] along = TubePath.along(path, tube.closed());
            float length = along[along.length - 1];
            for (double[] line : simplified(path, tube.closed())) {
                Stretch stretch = new Stretch(Animation.of(tube), index, (float) line[4], (float) line[5], length);
                pieces.add(Piece.of(line[0], line[1], line[2], line[3], tube.color() & 0xFFFFFF, stretch));
            }
        }
        merge(pieces);
        pieces.sort(Comparator.comparingDouble((Piece piece) -> -piece.length()));
        List<Segment> kept = new ArrayList<>();
        double across = design.pixelsAcross() - INSIDE;
        double up = design.pixelsUp() - INSIDE;
        for (Piece piece : chosen(pieces, most)) {
            int rank = (int) kept.stream().filter(segment -> segment.color() == piece.color()
                && segment.stretch().animation().equals(piece.stretch().animation())).count();
            kept.add(new Segment(inside(piece.x1(), across), inside(piece.y1(), up), inside(piece.x2(), across),
                inside(piece.y2(), up), piece.color(), rank, 1, piece.stretch()));
        }
        return StandInShares.shared(design, kept);
    }

    // The pieces lit, at most so many, longest first, from all of them longest first: each color's longest, of OWN
    // pixels at least, for as many colors as half the lights, those with the longest pieces first, so a word among
    // small marks of many colors keeps lights of its own, then the longest of the rest.
    private static List<Piece> chosen(List<Piece> longestFirst, int most) {
        boolean[] taken = new boolean[longestFirst.size()];
        Set<Integer> colors = new HashSet<>();
        int count = 0;
        for (int piece = 0; piece < longestFirst.size() && count < most / 2
            && longestFirst.get(piece).length() >= OWN; piece++) {
            if (colors.add(longestFirst.get(piece).color())) {
                taken[piece] = true;
                count++;
            }
        }
        for (int piece = 0; piece < longestFirst.size() && count < most; piece++) {
            if (!taken[piece]) {
                taken[piece] = true;
                count++;
            }
        }
        List<Piece> chosen = new ArrayList<>(count);
        for (int piece = 0; piece < longestFirst.size(); piece++) {
            if (taken[piece]) {
                chosen.add(longestFirst.get(piece));
            }
        }
        return chosen;
    }

    // A light's end held INSIDE the sign's border on one axis, to its far side given: the sign is convex, so a light
    // whose ends are held is held all along.
    private static float inside(double at, double far) {
        return (float) Math.max(INSIDE, Math.min(far, at));
    }

    /**
     * A straight piece being fitted, in a color, along a stretch of its tube, with its length and the way it runs
     * worked out once.
     */
    private record Piece(double x1, double y1, double x2, double y2, int color, Stretch stretch, double length,
        double ux, double uy) {
        static Piece of(double x1, double y1, double x2, double y2, int color, Stretch stretch) {
            double length = Math.hypot(x2 - x1, y2 - y1);
            return new Piece(x1, y1, x2, y2, color, stretch, length, (x2 - x1) / length, (y2 - y1) / length);
        }

        // Whether another piece could be merged with this one at all: the same color, effect and timing, the same tube
        // too where the effect is not alike on every tube and all along one, and within two BESIDE of its bounds, which
        // holds every place within BESIDE of it measured along and across it.
        boolean near(Piece other) {
            double margin = 2 * BESIDE;
            return color == other.color && stretch.animation().equals(other.stretch.animation())
                && (Effects.uniform(stretch.animation().effect()) || stretch.tube() == other.stretch.tube())
                && Math.max(other.x1, other.x2) >= Math.min(x1, x2) - margin
                && Math.min(other.x1, other.x2) <= Math.max(x1, x2) + margin
                && Math.max(other.y1, other.y2) >= Math.min(y1, y2) - margin
                && Math.min(other.y1, other.y2) <= Math.max(y1, y2) + margin;
        }
    }

    /**
     * A sampled path's straight pieces, each from one kept sample to the next, as x1 y1 x2 y2 and how far along the
     * path each end lies, as a share of its length from its start: the samples it keeps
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

    // The lines between kept samples, each with how far along the path its ends lie, as shares of its length.
    private static List<double[]> lines(float[] path, List<Integer> kept) {
        float[] along = TubePath.along(path, false);
        float length = along[along.length - 1];
        List<double[]> lines = new ArrayList<>();
        for (int i = 0; i + 1 < kept.size(); i++) {
            int a = kept.get(i);
            int b = kept.get(i + 1);
            if (distance(path, a, b) > 0) {
                lines.add(new double[] {path[2 * a], path[2 * a + 1], path[2 * b], path[2 * b + 1], along[a] / length,
                    along[b] / length});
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
        return Piece.of(x + a.ux() * back, y + a.uy() * back, x + a.ux() * on, y + a.uy() * on, a.color(),
            a.stretch().and(b.stretch()));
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
