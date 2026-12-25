package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.StandInShares.CellBox;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;

/**
 * A design's lights at each detail its sign may cast at ({@link SignDetail}): 8, 4, 2 and 1. The 8 are the design's own
 * fit ({@link LightFit}), as many as it has, and each coarser level pairs the lights of the one before, those lying
 * nearest altogether, a pair of two colors counting a block farther apart, so lights of one color pair where that costs
 * little more way across the sign, once for the design, so stretch k of n lights is exactly stretches 2k and 2k + 1 of
 * 2n, the part standing for more tube first. A pair lying within 30 degrees of parallel, as two tubes side by side or
 * one split in two, merges down its middle, along the pair's mean way, spanning both, held INSIDE the border as the
 * fit's lights are; any other pair runs between its farthest ends, cutting across what lies between, which near pairing
 * keeps short; it keeps the color its kind is known by, effect and rank of its first part, and its reach and brightness
 * are a part's, never wider, but casts its parts' colors mixed, each weighing as much tube as it stands for
 * ({@link LightColors}), where they light in step, as steady tubes do; a part of another effect or timing adds no
 * color, as it may be off while the first is on. Each level's lights take their shares of the game light of the cells
 * they cross afresh ({@link StandInShares}), so a sign stands in for its own game light as one light of its level does
 * at every detail; a lit cell a level's lights leave to the game light, as merged lights cutting across a board or a
 * loop of large Script may, is handed to the light lying nearest it, which stands in for it by a box
 * ({@link StandInShares#boxes}). A level's lights each count as the lights they stand for ({@link #countsAs}), so fewer
 * lights light as much as the finest, but for the glare a merged light makes, dimmed a little ({@link #brightness}).
 */
public final class DetailLevels {
    // The cosine of the widest angle two lights may lie apart and still merge down their middle: 30 degrees.
    private static final double NEAR_PARALLEL = Math.cos(Math.toRadians(30));
    // How much farther than they lie two lights of other colors count as lying, to pair them, in pixels: a block, so
    // lights of one color pair where that costs little more way across the sign.
    private static final double OTHER_COLORS = 16;
    // How much nearer, in pixels, one way of pairing a level's lights must lie than another to be taken before it.
    private static final double NEARER = 1e-6;
    // How much dimmer lights shine each time they halve, twice at the most.
    private static final double DIMMER = 0.15;
    private final Design design;
    private final List<List<Segment>> levels;
    // Each level's lights' boxes, in its stretches' order, null for none.
    private final List<List<CellBox>> boxes;
    // How many lights each level has.
    private final int[] lights;
    // How much each level changes the light on a wall from the finest's, in blocks (MergeChange).
    private final double[] changes;

    /**
     * A part of the tree: a light, none for an empty stretch, the two it was merged from, none for a leaf, how much
     * tube it stands for, in pixels: the finest lights' lengths under it added up, and how much of that its light's
     * cast color stands for, the lights mixed into it.
     */
    private record Node(@Nullable Segment light, List<Node> parts, double weight, double casting) {
        static Node leaf(@Nullable Segment light) {
            double weight = light == null ? 0 : light.length();
            return new Node(light, List.of(), weight, weight);
        }
    }

    private DetailLevels(Design design, List<List<Segment>> levels, List<List<CellBox>> boxes) {
        this.design = design;
        this.levels = levels;
        this.boxes = boxes;
        lights = levels.stream().mapToInt(level -> (int) level.stream().filter(Objects::nonNull).count()).toArray();
        changes = new double[levels.size()];
        for (int level = 1; level < changes.length; level++) {
            int stretches = SignDetail.MOST >> level;
            changes[level] = Math.max(changes[level - 1], MergeChange.blocks(design, levels.get(0),
                levels.get(level), countsAs(stretches) * brightness(stretches)));
        }
    }

    /** A design's lights at every detail, from its own fit. */
    public static DetailLevels of(Design design) {
        return of(design, LightFit.fit(design));
    }

    /** A design's lights at every detail, from the fit given: no more than {@link SignDetail#MOST} lights. */
    public static DetailLevels of(Design design, List<Segment> fit) {
        List<Node> nodes = new ArrayList<>();
        for (int leaf = 0; leaf < SignDetail.MOST; leaf++) {
            nodes.add(Node.leaf(leaf < fit.size() ? fit.get(leaf) : null));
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

    /** The lights at the finest detail, in stretch order, the empty stretches left out. */
    public List<Segment> finest() {
        return levels.get(0).stream().filter(Objects::nonNull).toList();
    }

    /** The lights of so many stretches, 8, 4, 2 or 1, in stretch order, none for an empty one. */
    public List<Segment> at(int stretches) {
        return levels.get(Integer.numberOfTrailingZeros(SignDetail.MOST / stretches));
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

    /**
     * How much the lights of so many stretches, 8, 4, 2 or 1, change the light on a wall from the finest lights', in
     * blocks ({@link MergeChange}), no less than those of more stretches do; none for the finest.
     */
    public double change(int stretches) {
        return changes[Integer.numberOfTrailingZeros(SignDetail.MOST / stretches)];
    }

    /** How many lights so many stretches, 8, 4, 2 or 1, have, the empty ones having none. */
    public int lights(int stretches) {
        return lights[Integer.numberOfTrailingZeros(SignDetail.MOST / stretches)];
    }

    /**
     * How bright each light of so many stretches, 8, 4, 2 or 1, shines, from 0 to 1: whole where the design has no more
     * lights, 15% dimmer each time they halve, twice at the most. A few lights gather on the wall what more spread over
     * it, and a spot under one goes pale, its color's own channel long full.
     */
    public float brightness(int stretches) {
        double halved = Math.log((double) lights(SignDetail.MOST) / lights(stretches)) / Math.log(2);
        return halved > 0 ? (float) (1 - DIMMER * Math.min(2, halved)) : 1;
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
    // for, those lying nearest altogether, nearest first, each other light paired with an empty stretch, and the empty
    // ones with each other.
    private static List<Node> paired(List<Node> nodes, Border border) {
        List<Node> lights = nodes.stream().filter(node -> node.light() != null).toList();
        Deque<Node> empty = new ArrayDeque<>(nodes.stream().filter(node -> node.light() == null).toList());
        boolean[] taken = new boolean[lights.size()];
        List<Node> paired = new ArrayList<>();
        Pairing nearest = nearest(lights, new boolean[lights.size()], 0, Math.max(0, lights.size() - nodes.size() / 2));
        List<int[]> pairs = new ArrayList<>(nearest.pairs());
        pairs.sort(Comparator.comparingDouble(pair -> counted(lights.get(pair[0]).light(),
            lights.get(pair[1]).light())));
        for (int[] pair : pairs) {
            taken[pair[0]] = true;
            taken[pair[1]] = true;
            paired.add(heavierFirst(lights.get(pair[0]), lights.get(pair[1]), border));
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

    // Two nodes as one, their lights merged. The merged light follows the first's effect, so it casts their colors
    // mixed by the tube each cast stands for where the second's light is lit in step with the first's, else the
    // first's color alone: a tube switched off adds none.
    private static Node pair(Node first, Node second, Border border) {
        Segment light = merged(first.light(), second.light(), border);
        double casting = first.casting();
        if (first.light() != null && second.light() != null) {
            boolean inStep = second.light().stretch().inStepWith(first.light().stretch());
            light = light.withCast(inStep ? LightColors.mixed(first.light().cast(), first.casting(),
                second.light().cast(), second.casting()) : first.light().cast());
            casting += inStep ? second.casting() : 0;
        }
        return new Node(light, List.of(first, second), first.weight() + second.weight(), casting);
    }

    // Two lights as one, the one standing for more tube first: the merged light is known by that part's color,
    // effect and rank, and casts mostly its color.
    private static Node heavierFirst(Node one, Node other, Border border) {
        return one.weight() >= other.weight() ? pair(one, other, border) : pair(other, one, border);
    }

    /** Pairs of lights, by their places, and how far apart they count as lying, added up. */
    private record Pairing(double apart, List<int[]> pairs) {
    }

    // The way to merge so many pairs of the lights not taken from the first on, the lights paired lying nearest
    // altogether as counted, of equally near ways the one pairing the earliest lights by place; none where too few
    // lights are left. A level has at most 8 lights, so every way is tried.
    private static @Nullable Pairing nearest(List<Node> lights, boolean[] taken, int from, int merges) {
        int first = from;
        while (first < lights.size() && taken[first]) {
            first++;
        }
        int left = 0;
        for (int light = first; light < lights.size(); light++) {
            left += taken[light] ? 0 : 1;
        }
        if (merges == 0 || left < 2 * merges) {
            return merges == 0 ? new Pairing(0, List.of()) : null;
        }
        taken[first] = true;
        Pairing best = null;
        for (int second = first + 1; second < lights.size(); second++) {
            if (!taken[second]) {
                taken[second] = true;
                best = nearer(best, nearest(lights, taken, first + 1, merges - 1), first, second,
                    counted(lights.get(first).light(), lights.get(second).light()));
                taken[second] = false;
            }
        }
        best = nearer(best, nearest(lights, taken, first + 1, merges), -1, -1, 0);
        taken[first] = false;
        return best;
    }

    // The nearer of a way of pairing and another with one more pair, first with second lying so far apart, before the
    // rest; none for neither, and the way had where the other is no nearer.
    private static @Nullable Pairing nearer(@Nullable Pairing had, @Nullable Pairing rest, int first, int second,
        double apart) {
        if (rest == null || had != null && rest.apart() + apart >= had.apart() - NEARER) {
            return had;
        }
        List<int[]> pairs = new ArrayList<>(rest.pairs());
        if (first >= 0) {
            pairs.add(0, new int[] {first, second});
        }
        return new Pairing(rest.apart() + apart, pairs);
    }

    // How far apart two lights count as lying, to pair them: as they lie, or for two of other colors, OTHER_COLORS
    // farther.
    private static double counted(Segment one, Segment other) {
        return apart(one, other) + (one.color() == other.color() ? 0 : OTHER_COLORS);
    }

    // How far apart two lights lie, in pixels, nearest point to nearest point: none for two crossing, else from an end
    // of one to the other, where two lights not crossing lie nearest.
    private static double apart(Segment one, Segment other) {
        if (crossing(one, other)) {
            return 0;
        }
        return Math.min(Math.min(other.distanceTo(one.x1(), one.y1()), other.distanceTo(one.x2(), one.y2())),
            Math.min(one.distanceTo(other.x1(), other.y1()), one.distanceTo(other.x2(), other.y2())));
    }

    // Whether two lights cross, each one's ends lying on either side of the other's line; two touching, an end on the
    // other, lie none apart by their ends.
    private static boolean crossing(Segment one, Segment other) {
        return side(one, other.x1(), other.y1()) * side(one, other.x2(), other.y2()) < 0
            && side(other, one.x1(), one.y1()) * side(other, one.x2(), one.y2()) < 0;
    }

    // Which side of a light's line a point lies on, by the sign: the cross product of the light's way and the way to
    // the point.
    private static double side(Segment light, double x, double y) {
        return (light.x2() - light.x1()) * (y - light.y1()) - (light.y2() - light.y1()) * (x - light.x1());
    }

    // Two lights as one, known as the first is otherwise: down the middle of the pair where they lie near parallel, as
    // two tubes side by side or one split in two, held to the border, unless the border cuts it shorter than the
    // longer, as it may a slanted pair, else between their farthest ends, which lie inside; the one there is where the
    // other is none.
    private static @Nullable Segment merged(@Nullable Segment one, @Nullable Segment other, Border border) {
        if (one == null || other == null) {
            return one == null ? other : one;
        }
        Segment longer = one.length() >= other.length() ? one : other;
        Segment shorter = longer == one ? other : one;
        float[] middle = nearParallel(longer, shorter) ? alongMiddle(longer, shorter, border) : null;
        float[] ends = middle != null && Math.hypot(middle[2] - middle[0], middle[3] - middle[1]) >= longer.length()
            ? middle : farthestEnds(one, other);
        return new Segment(ends[0], ends[1], ends[2], ends[3], one.color(), one.rank(), one.share(), one.stretch());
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
