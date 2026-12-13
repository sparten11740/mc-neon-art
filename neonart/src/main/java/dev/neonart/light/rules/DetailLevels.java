package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.StandInShares.CellBox;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * A design's lights at each detail its sign steps through under the cap ({@link SignDetail}): 8, 4, 2 and 1. The 8 are
 * the design's own fit ({@link LightFit}), as many as it has, and each coarser level pairs the nearest lights of the
 * one before, once for the design, so stretch k of n lights is exactly stretches 2k and 2k + 1 of 2n, as the detail
 * merges and splits them, the longer of a pair first. A pair lying within 30 degrees of parallel, as two tubes side by
 * side or one split in two, merges down its middle, along the pair's mean way, spanning both, held INSIDE the border as
 * the fit's lights are; any other pair runs between its farthest ends, cutting across what lies between, which nearest
 * pairing keeps short; it keeps the color, effect and rank of its longer part, and its reach and brightness are a
 * part's, never wider. Each level's lights take their shares of the game light of the cells they cross afresh ({@link
 * StandInShares}), so a sign stands in for its own game light as one light of its level does at every detail; a lit
 * cell a level's lights leave to the game light, as merged lights cutting across a board or a loop of large Script
 * may, is handed to the light lying nearest it, which stands in for it by a box ({@link StandInShares#boxes}). A
 * level's lights each count as the lights they stand for ({@link #countsAs}), so fewer lights light as much as the
 * finest.
 */
public final class DetailLevels {
    // The cosine of the widest angle two lights may lie apart and still merge down their middle: 30 degrees.
    private static final double NEAR_PARALLEL = Math.cos(Math.toRadians(30));
    private final Design design;
    private final List<List<Segment>> levels;
    // Each level's lights' boxes, in its stretches' order, null for none.
    private final List<List<CellBox>> boxes;

    /** A part of the tree: a light, none for an empty stretch, and the two it was merged from, none for a leaf. */
    private record Node(@Nullable Segment light, List<Node> parts) {
    }

    private DetailLevels(Design design, List<List<Segment>> levels, List<List<CellBox>> boxes) {
        this.design = design;
        this.levels = levels;
        this.boxes = boxes;
    }

    /** A design's lights at every detail, from its own fit. */
    public static DetailLevels of(Design design) {
        return of(design, LightFit.fit(design));
    }

    /** A design's lights at every detail, from the fit given: no more than {@link SignDetail#MOST} lights. */
    public static DetailLevels of(Design design, List<Segment> fit) {
        List<Node> nodes = new ArrayList<>();
        for (int leaf = 0; leaf < SignDetail.MOST; leaf++) {
            nodes.add(new Node(leaf < fit.size() ? fit.get(leaf) : null, List.of()));
        }
        Border border = Border.of(design);
        while (nodes.size() > 1) {
            nodes = paired(nodes, border);
        }
        List<List<Segment>> levels = new ArrayList<>();
        List<List<CellBox>> boxes = new ArrayList<>();
        List<Node> level = nodes;
        while (true) {
            List<Segment> lights = level.stream().map(Node::light).filter(Objects::nonNull).toList();
            List<CellBox> boxed = StandInShares.boxes(design, lights);
            levels.add(0, inPlace(level, StandInShares.shared(design, lights, boxed)));
            boxes.add(0, inPlace(level, boxed));
            if (level.get(0).parts().isEmpty()) {
                break;
            }
            level = level.stream().flatMap(node -> node.parts().stream()).toList();
        }
        return new DetailLevels(design, List.copyOf(levels), List.copyOf(boxes));
    }

    /** The design the levels are of. */
    public Design design() {
        return design;
    }

    /**
     * Whether any light of so many stretches, 8, 4, 2 or 1, stands in by a box for a lit cell it doesn't cross, as the
     * level's lights leave it to the game light otherwise.
     */
    public boolean boxed(int stretches) {
        return boxes.get(Integer.numberOfTrailingZeros(SignDetail.MOST / stretches)).stream()
            .anyMatch(Objects::nonNull);
    }

    /**
     * The box of the light of a stretch, from 0, of so many, 8, 4, 2 or 1, on the sign's grid: the cells corner to
     * corner over the lit cells handed it, which no light crosses, grown to a cell it crosses where none touches it,
     * other lights' cells it holds shared with them ({@link StandInShares#boxes}); none for a light without, or a
     * stretch with no tube.
     */
    public @Nullable CellBox box(int stretches, int stretch) {
        return boxes.get(Integer.numberOfTrailingZeros(SignDetail.MOST / stretches)).get(stretch);
    }

    /**
     * How many lights each light of so many stretches, 8, 4, 2 or 1, counts as: the finest lights' shares added up over
     * the level's, at least one, the same for each, so a level of merged lights lights as much as the finest lights do
     * (Luminel's countsAs), as stacking each so many times did in the copies check; one for a blank sign.
     */
    public float countsAs(int stretches) {
        double here = shares(levels.get(Integer.numberOfTrailingZeros(SignDetail.MOST / stretches)));
        return here <= 0 ? 1 : (float) Math.max(1, shares(levels.get(0)) / here);
    }

    // The shares of a level's lights added up.
    private static double shares(List<Segment> level) {
        return level.stream().filter(Objects::nonNull).mapToDouble(Segment::share).sum();
    }

    /**
     * The light of a stretch, from 0, of so many: 8, 4, 2 or 1 ({@link SignDetail.Tubes}); none for a stretch with no
     * tube.
     */
    public @Nullable Segment fitted(int stretches, int stretch) {
        int level = Integer.numberOfTrailingZeros(SignDetail.MOST / stretches);
        return levels.get(level).get(stretch);
    }

    // What is worked out for each light of a level, in its stretches' order, null for a stretch with no tube.
    private static <T> List<T> inPlace(List<Node> level, List<T> shares) {
        List<T> placed = new ArrayList<>(level.size());
        int next = 0;
        for (Node node : level) {
            placed.add(node.light() == null ? null : shares.get(next++));
        }
        return Collections.unmodifiableList(placed);
    }

    // A level's nodes, paired into half as many: only as many pairs of lights merged as the level has too many lights
    // for, nearest first, each other light paired with an empty stretch, and the empty ones with each other.
    private static List<Node> paired(List<Node> nodes, Border border) {
        List<Node> lights = nodes.stream().filter(node -> node.light() != null).toList();
        Deque<Node> empty = new ArrayDeque<>(nodes.stream().filter(node -> node.light() == null).toList());
        boolean[] taken = new boolean[lights.size()];
        List<Node> paired = new ArrayList<>();
        for (int merges = Math.max(0, lights.size() - nodes.size() / 2); merges > 0; merges--) {
            int[] nearest = nearest(lights, taken);
            taken[nearest[0]] = true;
            taken[nearest[1]] = true;
            paired.add(longerFirst(lights.get(nearest[0]), lights.get(nearest[1]), border));
        }
        for (int light = 0; light < lights.size(); light++) {
            if (!taken[light]) {
                paired.add(pair(lights.get(light), empty.pop(), border));
            }
        }
        while (!empty.isEmpty()) {
            paired.add(pair(empty.pop(), empty.pop(), border));
        }
        return paired;
    }

    // Two nodes as one, their lights merged.
    private static Node pair(Node first, Node second, Border border) {
        return new Node(merged(first.light(), second.light(), border), List.of(first, second));
    }

    // Two lights as one, the longer first: the merged light looks as its longer part does, so the detail's splitting
    // it, which leaves its key on the first, keeps the key's look.
    private static Node longerFirst(Node one, Node other, Border border) {
        return one.light().length() >= other.light().length() ? pair(one, other, border) : pair(other, one, border);
    }

    // The two lights not yet taken lying nearest each other, by their places, first by place.
    private static int[] nearest(List<Node> lights, boolean[] taken) {
        int[] nearest = {-1, -1};
        double best = Double.POSITIVE_INFINITY;
        for (int first = 0; first < lights.size(); first++) {
            for (int second = first + 1; second < lights.size() && !taken[first]; second++) {
                double apart = taken[second] ? Double.POSITIVE_INFINITY
                    : apart(lights.get(first).light(), lights.get(second).light());
                nearest = apart < best || nearest[0] < 0 && !taken[second] ? new int[] {first, second} : nearest;
                best = Math.min(best, apart);
            }
        }
        return nearest;
    }

    // How far apart two lights lie, in pixels, nearest point to nearest point.
    private static double apart(Segment one, Segment other) {
        return Math.min(Math.min(other.distanceTo(one.x1(), one.y1()), other.distanceTo(one.x2(), one.y2())),
            Math.min(one.distanceTo(other.x1(), other.y1()), one.distanceTo(other.x2(), other.y2())));
    }

    // Two lights as one, as the longer is otherwise: down the middle of the pair where they lie near parallel, as two
    // tubes side by side or one split in two, held to the border, unless the border cuts it shorter than the longer,
    // as it may a slanted pair, else between their farthest ends, which lie inside; the one there is where the other
    // is none.
    private static @Nullable Segment merged(@Nullable Segment one, @Nullable Segment other, Border border) {
        if (one == null || other == null) {
            return one == null ? other : one;
        }
        Segment longer = one.length() >= other.length() ? one : other;
        Segment shorter = longer == one ? other : one;
        float[] middle = nearParallel(longer, shorter) ? alongMiddle(longer, shorter, border) : null;
        float[] ends = middle != null && Math.hypot(middle[2] - middle[0], middle[3] - middle[1]) >= longer.length()
            ? middle : farthestEnds(one, other);
        return new Segment(ends[0], ends[1], ends[2], ends[3], longer.color(), longer.rank(), longer.share(),
            longer.stretch());
    }

    // Whether two lights, both of some length, lie within 30 degrees of parallel either way.
    private static boolean nearParallel(Segment one, Segment other) {
        double lengths = one.length() * other.length();
        double dot = (one.x2() - one.x1()) * (other.x2() - other.x1())
            + (one.y2() - one.y1()) * (other.y2() - other.y1());
        return lengths > 0 && Math.abs(dot) >= NEAR_PARALLEL * lengths;
    }

    // The ends of a light down the middle of two near parallel ones: along their mean way, by length, the longer's
    // way on, through their middle, by length, from the end of either lying farthest back to the one farthest on, cut
    // to the border, which a slanted or staggered pair's would otherwise cross. Their middle lies between ends inside
    // the border, so inside it, and the light cut keeps it.
    private static float[] alongMiddle(Segment longer, Segment shorter, Border border) {
        double dx = longer.x2() - longer.x1();
        double dy = longer.y2() - longer.y1();
        double sx = shorter.x2() - shorter.x1();
        double sy = shorter.y2() - shorter.y1();
        double turned = dx * sx + dy * sy < 0 ? -1 : 1;
        double wayX = dx + turned * sx;
        double wayY = dy + turned * sy;
        double way = Math.hypot(wayX, wayY);
        double total = longer.length() + shorter.length();
        double middleX = (longer.length() * (longer.x1() + longer.x2()) + shorter.length() * (shorter.x1()
            + shorter.x2())) / (2 * total);
        double middleY = (longer.length() * (longer.y1() + longer.y2()) + shorter.length() * (shorter.y1()
            + shorter.y2())) / (2 * total);
        float[] all = {longer.x1(), longer.y1(), longer.x2(), longer.y2(), shorter.x1(), shorter.y1(), shorter.x2(),
            shorter.y2()};
        double back = Double.POSITIVE_INFINITY;
        double on = Double.NEGATIVE_INFINITY;
        for (int end = 0; end < 4; end++) {
            double along = ((all[2 * end] - middleX) * wayX + (all[2 * end + 1] - middleY) * wayY) / way;
            back = Math.min(back, along);
            on = Math.max(on, along);
        }
        double[] span = {back, on};
        cut(span, middleX, wayX / way, border.across());
        cut(span, middleY, wayY / way, border.up());
        return new float[] {Border.held(middleX + span[0] * wayX / way, border.across()),
            Border.held(middleY + span[0] * wayY / way, border.up()),
            Border.held(middleX + span[1] * wayX / way, border.across()),
            Border.held(middleY + span[1] * wayY / way, border.up())};
    }

    // A span along a line through a point cut to where the line lies within the border on one axis, from INSIDE to its
    // far side given, the line's step on that axis for each pixel along it given.
    private static void cut(double[] span, double from, double step, double far) {
        if (step != 0) {
            double one = (LightFit.INSIDE - from) / step;
            double other = (far - from) / step;
            span[0] = Math.max(span[0], Math.min(one, other));
            span[1] = Math.min(span[1], Math.max(one, other));
        }
    }

    /**
     * The rectangle a sign's lights are held to, {@link LightFit#INSIDE} inside its border, as the fit holds its own:
     * by its far side on each axis, its near sides at INSIDE.
     */
    private record Border(double across, double up) {
        static Border of(Design design) {
            return new Border(design.pixelsAcross() - LightFit.INSIDE, design.pixelsUp() - LightFit.INSIDE);
        }

        // A coordinate held within the border on one axis, to its far side given, against rounding.
        static float held(double at, double far) {
            return (float) Math.max(LightFit.INSIDE, Math.min(far, at));
        }
    }

    // The ends of a light between the farthest ends of two, in the order they come among the four.
    private static float[] farthestEnds(Segment one, Segment other) {
        float[] ends = {one.x1(), one.y1(), one.x2(), one.y2(), other.x1(), other.y1(), other.x2(), other.y2()};
        int[] farthest = {0, 1};
        for (int from = 0; from < 4; from++) {
            for (int to = from + 1; to < 4; to++) {
                farthest = farther(ends, from, to, farthest);
            }
        }
        return new float[] {ends[2 * farthest[0]], ends[2 * farthest[0] + 1], ends[2 * farthest[1]],
            ends[2 * farthest[1] + 1]};
    }

    // The two ends, by their places among the four, lying farther apart: these, or the farthest so far.
    private static int[] farther(float[] ends, int from, int to, int[] farthest) {
        double apart = Math.hypot(ends[2 * to] - ends[2 * from], ends[2 * to + 1] - ends[2 * from + 1]);
        double most = Math.hypot(ends[2 * farthest[1]] - ends[2 * farthest[0]],
            ends[2 * farthest[1] + 1] - ends[2 * farthest[0] + 1]);
        return apart > most ? new int[] {from, to} : farthest;
    }

    /** Every level's lights, from the most to one, for the tests. */
    List<List<Segment>> levels() {
        return levels.stream().map(level -> Arrays.asList(level.toArray(new Segment[0]))).toList();
    }
}
