package dev.neonart.tube.rules;

import dev.neonart.design.rules.Tube;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Which open tube ends lie buried in another tube's glass, as a P's bowl ends on its stem and an E's middle bar starts
 * on its: within half that tube's radius of its axis, the tube at least as thick, and where it is the same tube, a
 * stretch of it further along than both radii from the end. Such an end is left open, run into the other tube: the
 * glass is drawn see-through and sorted back to front, so a rounded end inside it showed through as a dark notch.
 */
final class BuriedEnds {
    private BuriedEnds() {
    }

    /** For each of some tubes, sampled into paths in pixels, whether its first end and its last are buried. */
    static boolean[][] of(List<Tube> tubes, float[][] paths) {
        boolean[][] buried = new boolean[paths.length][];
        for (int tube = 0; tube < paths.length; tube++) {
            int last = paths[tube].length / 2 - 1;
            buried[tube] = tubes.get(tube).closed() ? new boolean[2]
                : new boolean[] {buried(tubes, paths, tube, 0), buried(tubes, paths, tube, last)};
        }
        return buried;
    }

    // Whether a tube's end at a sample lies buried in some tube's glass.
    private static boolean buried(List<Tube> tubes, float[][] paths, int tube, int sample) {
        float radius = radius(tubes.get(tube));
        float[] end = {paths[tube][2 * sample], paths[tube][2 * sample + 1]};
        float at = TubePath.along(paths[tube], false)[sample];
        return IntStream.range(0, paths.length).anyMatch(other -> radius(tubes.get(other)) >= radius
            && passes(end, paths[other], tubes.get(other).closed(), radius(tubes.get(other)) / 2,
                other == tube ? new float[] {at - 2 * radius, at + 2 * radius} : new float[] {0, 0}));
    }

    // Whether a path passes within a reach of a point along any of its lines but those reaching into a stretch of it,
    // from and to so far along it in pixels; along any, where the stretch has no length.
    private static boolean passes(float[] point, float[] path, boolean closed, float reach, float[] stretch) {
        int samples = path.length / 2;
        float[] along = TubePath.along(path, closed);
        return IntStream.range(0, closed ? samples : samples - 1).anyMatch(i -> (stretch[0] == stretch[1]
            || along[i + 1] < stretch[0] || along[i] > stretch[1])
            && distance(point, path, i, (i + 1) % samples) <= reach);
    }

    // How far a point lies from a path's line between two samples.
    private static double distance(float[] point, float[] path, int from, int to) {
        double dx = path[2 * to] - path[2 * from];
        double dy = path[2 * to + 1] - path[2 * from + 1];
        double offX = point[0] - path[2 * from];
        double offY = point[1] - path[2 * from + 1];
        double length = dx * dx + dy * dy;
        double share = length == 0 ? 0 : Math.max(0, Math.min(1, (offX * dx + offY * dy) / length));
        return Math.hypot(offX - share * dx, offY - share * dy);
    }

    private static float radius(Tube tube) {
        return tube.thickness().pixels() / 2;
    }
}
