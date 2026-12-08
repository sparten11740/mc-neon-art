package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.light.rules.LightFit.Segment;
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
 * merges and splits them, the longer of a pair first. A merged light runs between the farthest ends of its pair,
 * cutting across what lies between, which nearest pairing keeps short; it keeps the color, effect and rank of its
 * longer part, and its reach and brightness are a part's, never wider. Each level's lights take their shares of the
 * game light of the cells they cross afresh ({@link StandInShares}), so a sign stands in for its own game light as one
 * light of its level does at every detail.
 */
public final class DetailLevels {
    private final List<List<Segment>> levels;

    /** A part of the tree: a light, none for an empty stretch, and the two it was merged from, none for a leaf. */
    private record Node(@Nullable Segment light, List<Node> parts) {
    }

    private DetailLevels(List<List<Segment>> levels) {
        this.levels = levels;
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
        while (nodes.size() > 1) {
            nodes = paired(nodes);
        }
        List<List<Segment>> levels = new ArrayList<>();
        List<Node> level = nodes;
        while (true) {
            levels.add(0, shared(design, level));
            if (level.get(0).parts().isEmpty()) {
                break;
            }
            level = level.stream().flatMap(node -> node.parts().stream()).toList();
        }
        return new DetailLevels(List.copyOf(levels));
    }

    /**
     * The light of a stretch, from 0, of so many: 8, 4, 2 or 1 ({@link SignDetail.Tubes}); none for a stretch with no
     * tube.
     */
    public @Nullable Segment fitted(int stretches, int stretch) {
        int level = Integer.numberOfTrailingZeros(SignDetail.MOST / stretches);
        return levels.get(level).get(stretch);
    }

    // The lights of a level, each sharing its cells' game light with the others of the level, in order, none kept none.
    private static List<Segment> shared(Design design, List<Node> level) {
        List<Segment> lights = level.stream().map(Node::light).filter(Objects::nonNull).toList();
        List<Segment> shares = StandInShares.shared(design, lights);
        List<Segment> placed = new ArrayList<>(level.size());
        int next = 0;
        for (Node node : level) {
            placed.add(node.light() == null ? null : shares.get(next++));
        }
        return Collections.unmodifiableList(placed);
    }

    // A level's nodes, paired into half as many: only as many pairs of lights merged as the level has too many lights
    // for, nearest first, each other light paired with an empty stretch, and the empty ones with each other.
    private static List<Node> paired(List<Node> nodes) {
        List<Node> lights = nodes.stream().filter(node -> node.light() != null).toList();
        Deque<Node> empty = new ArrayDeque<>(nodes.stream().filter(node -> node.light() == null).toList());
        boolean[] taken = new boolean[lights.size()];
        List<Node> paired = new ArrayList<>();
        for (int merges = Math.max(0, lights.size() - nodes.size() / 2); merges > 0; merges--) {
            int[] nearest = nearest(lights, taken);
            taken[nearest[0]] = true;
            taken[nearest[1]] = true;
            paired.add(longerFirst(lights.get(nearest[0]), lights.get(nearest[1])));
        }
        for (int light = 0; light < lights.size(); light++) {
            if (!taken[light]) {
                paired.add(pair(lights.get(light), empty.pop()));
            }
        }
        while (!empty.isEmpty()) {
            paired.add(pair(empty.pop(), empty.pop()));
        }
        return paired;
    }

    // Two nodes as one, their lights merged.
    private static Node pair(Node first, Node second) {
        return new Node(merged(first.light(), second.light()), List.of(first, second));
    }

    // Two lights as one, the longer first: the merged light looks as its longer part does, so the detail's splitting
    // it, which leaves its key on the first, keeps the key's look.
    private static Node longerFirst(Node one, Node other) {
        return one.light().length() >= other.light().length() ? pair(one, other) : pair(other, one);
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
        return Math.min(Math.min(toSegment(one.x1(), one.y1(), other), toSegment(one.x2(), one.y2(), other)),
            Math.min(toSegment(other.x1(), other.y1(), one), toSegment(other.x2(), other.y2(), one)));
    }

    // How far a point lies from a light's line, its nearest point on it.
    private static double toSegment(double x, double y, Segment light) {
        double dx = light.x2() - light.x1();
        double dy = light.y2() - light.y1();
        double squared = dx * dx + dy * dy;
        double along = squared == 0 ? 0 : Math.clamp(((x - light.x1()) * dx + (y - light.y1()) * dy) / squared, 0, 1);
        return Math.hypot(x - light.x1() - along * dx, y - light.y1() - along * dy);
    }

    // Two lights as one, between their farthest ends, as the longer is otherwise; the one there is where the other is
    // none.
    private static @Nullable Segment merged(@Nullable Segment one, @Nullable Segment other) {
        if (one == null || other == null) {
            return one == null ? other : one;
        }
        float[] ends = {one.x1(), one.y1(), one.x2(), one.y2(), other.x1(), other.y1(), other.x2(), other.y2()};
        int[] farthest = {0, 1};
        for (int from = 0; from < 4; from++) {
            for (int to = from + 1; to < 4; to++) {
                farthest = farther(ends, from, to, farthest);
            }
        }
        Segment longer = one.length() >= other.length() ? one : other;
        return new Segment(ends[2 * farthest[0]], ends[2 * farthest[0] + 1], ends[2 * farthest[1]],
            ends[2 * farthest[1] + 1], longer.color(), longer.rank(), longer.share(), longer.stretch());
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
