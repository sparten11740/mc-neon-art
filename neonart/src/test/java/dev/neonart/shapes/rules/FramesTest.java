package dev.neonart.shapes.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.shapes.rules.Frames.Style;
import dev.neonart.light.rules.LightFit;
import dev.neonart.tube.rules.Crossings;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The frames laid round a whole sign, measured as drawn (docs/backlog/23-sign-frames.md). */
class FramesTest {
    private static final int PINK = 0xFF2D95;
    // How finely the drawn curve is sampled, in pixels, and how near it must lie to where it is measured to lie.
    private static final double FINE = 0.01;
    private static final double NEAR = 0.05;
    // How finely the mesh samples a tube at its finest, in pixels (TubeMesh.TOLERANCES).
    private static final double DRAWN = 0.1;

    /** Every frame of every style, size and thickness is within the limits a sign holds. */
    @Test
    void everyFrameFitsEverySign() {
        for (Frame frame : FRAMES) {
            Design design = frame.design();
            String named = frame.toString();
            assertTrue(design.tubes().size() <= Limits.MAX_TUBES && design.pointCount() <= Limits.MAX_POINTS, named);
            assertTrue(design.tubes().stream().allMatch(tube -> tube.points().size() <= Limits.MAX_TUBE_POINTS), named);
            assertEquals(frame.style() == Style.DASHED ? 2 * (frame.across() + frame.up())
                : frame.style() == Style.DOUBLE ? 2 : 1, design.tubes().size(), named);
            assertTrue(design.tubes().stream().allMatch(tube -> tube.closed() != (frame.style() == Style.DASHED)),
                named + ": a loop, or a dashed frame's open corners and dashes");
            assertTrue(design.tubes().stream().allMatch(tube -> tube.color() == PINK
                && tube.thickness() == frame.thickness()), named + ": in the look asked for");
        }
    }

    /** As drawn, every frame's outer edge lies its inset in from each of the sign's four edges, no nearer. */
    @Test
    void everyFrameLiesItsInsetInAsDrawn() {
        for (Frame frame : FRAMES) {
            float[] box = extent(frame.design());
            int across = frame.across() * Limits.PIXELS;
            int up = frame.up() * Limits.PIXELS;
            assertEquals(Frames.INSET, box[0], NEAR, frame + " left");
            assertEquals(Frames.INSET, box[1], NEAR, frame + " bottom");
            assertEquals(across - Frames.INSET, box[2], NEAR, frame + " right");
            assertEquals(up - Frames.INSET, box[3], NEAR, frame + " top");
        }
    }

    /**
     * As drawn, a repeating frame's crests lie every repeat along its bottom and its left side, the same size on every
     * side of every sign: a wave's from half a repeat in from each corner, two a block, a corner's two sides sharing
     * the bend between their crests, but a block-long side's one, in its middle; a zigzag's and a scallop's from a
     * repeat in, one fewer, as their corners turn square or sweep round, a zigzag's block-long side straight.
     */
    @Test
    void repeatingFramesCrestEveryRepeat() {
        for (Frame frame : FRAMES.stream().filter(frame -> frame.style() == Style.WAVY || frame.style() == Style.ZIGZAG
            || frame.style() == Style.SCALLOPED).toList()) {
            float[] path = TubePath.sample(frame.design().tubes().getFirst(), FINE);
            assertCrests(frame, crests(path, true, frame.across()), frame.across());
            assertCrests(frame, crests(path, false, frame.up()), frame.up());
        }
    }

    /** Every frame is the same mirrored across and mirrored up: each corner as the others, each side's ends alike. */
    @Test
    void everyFrameIsMirroredBothWays() {
        for (Frame frame : FRAMES) {
            int across = frame.across() * Limits.PIXELS;
            int up = frame.up() * Limits.PIXELS;
            Set<List<Integer>> places = places(frame.design());
            assertEquals(places, places.stream().map(place -> List.of(across - place.get(0), place.get(1)))
                .collect(Collectors.toSet()), frame + " across");
            assertEquals(places, places.stream().map(place -> List.of(place.get(0), up - place.get(1)))
                .collect(Collectors.toSet()), frame + " up");
        }
    }

    /** No frame runs along itself: its tubes may meet at their ends, never lie side by side. */
    @Test
    void noFrameClashesWithItself() {
        for (Frame frame : FRAMES) {
            assertEquals(List.of(), Crossings.of(frame.design()).clashes(), frame.toString());
        }
    }

    /**
     * As the mesh draws them, at its finest, a wave's and a scallop's smooth bends turn no tighter than half the glass
     * is wide, in every thickness, so the glass never folds on a bend's inner side; a zigzag's and a scallop's sharp
     * corners are drawn round an arc of their own.
     */
    @Test
    void smoothFramesBendNoTighterThanTheirGlass() {
        for (Style style : List.of(Style.WAVY, Style.SCALLOPED)) {
            for (Thickness thickness : Thickness.values()) {
                Tube tube = Frames.laid(style, 8, 3, PINK, thickness).getFirst();
                double tightest = tightest(TubePath.sample(tube, DRAWN), tube);
                assertTrue(tightest >= thickness.pixels() / 2, style + " " + thickness + ": " + tightest);
            }
        }
        assertEquals(List.of(4, 3, 2), List.of(Frames.swing(Thickness.THIN), Frames.swing(Thickness.REGULAR),
            Frames.swing(Thickness.BOLD)), "the widest swing that bends no tighter");
    }

    /**
     * A steady double frame's two loops light as one, a light each side, as near as the light fit merges tubes side by
     * side: its lights no more than a single loop's, the content keeping the rest.
     */
    @Test
    void aSteadyDoubleFramesLoopsLightAsOne() {
        assertEquals(LightFit.fit(Design.blank(8, 3).withTubes(Frames.laid(Style.STRAIGHT, 8, 3, PINK,
            Thickness.REGULAR))).size(), LightFit.fit(Design.blank(8, 3).withTubes(Frames.laid(Style.DOUBLE, 8, 3,
            PINK, Thickness.REGULAR))).size());
    }

    /**
     * No two styles lay the same frame; only those said to swing lay other points in other glass, as a frame is found
     * again by its points in every glass.
     */
    @Test
    void everyStyleLaysItsOwnFrame() {
        Set<List<Tube>> laid = new HashSet<>();
        for (Style style : Style.values()) {
            assertTrue(laid.add(Frames.laid(style, 4, 2, PINK, Thickness.REGULAR)), style.name());
            long courses = Arrays.stream(Thickness.values()).map(thickness -> Frames.laid(style, 4, 2, PINK, thickness)
                .stream().map(Tube::points).toList()).distinct().count();
            assertEquals(Frames.swings(style) ? Thickness.values().length : 1, courses, style.name());
        }
    }

    /**
     * A dashed frame's dashes lie a block apart, a side's at a time round the sign, after its four corners, each
     * side's from its middle out, so the lights picked among dashes alike lie on every side, its middle first.
     */
    @Test
    void aDashedFramesDashesGoRoundTheSidesInTurn() {
        List<Tube> dashed = Frames.laid(Style.DASHED, 3, 2, PINK, Thickness.REGULAR);
        assertEquals(List.of(List.of(2, 6, 2, 2, 6, 2), List.of(42, 2, 46, 2, 46, 6), List.of(46, 26, 46, 30, 42, 30),
            List.of(6, 30, 2, 30, 2, 26), List.of(10, 2, 22, 2), List.of(46, 10, 46, 22), List.of(38, 30, 26, 30),
            List.of(2, 22, 2, 10), List.of(26, 2, 38, 2), List.of(22, 30, 10, 30)), dashed.stream()
            .map(tube -> tube.points().stream().flatMap(point -> Stream.of(point.x(), point.y()))
                .toList()).toList());
        List<Tube> wide = Frames.laid(Style.DASHED, 8, 3, PINK, Thickness.REGULAR);
        assertEquals(List.of(List.of(58, 2), List.of(126, 10), List.of(70, 46), List.of(2, 38)), wide.subList(4, 8)
            .stream().map(dash -> List.of(dash.points().getFirst().x(), dash.points().getFirst().y())).toList(),
            "each side's middle dash first, of two as near it the one counterclockwise first");
    }

    /**
     * Every style's frame round a one-block sign, point by point, a side a block long one crest in a wave, straight in
     * a zigzag, one top between two sweeps in a scallop; and round a sign two blocks across, the wave in every glass
     * and the zigzag: a frame is found again by its points, so they hold as laid once, or a frame laid before would be
     * found no longer.
     */
    @Test
    void framesKeepTheirPoints() {
        assertEquals("2,2 14,2 14,14 2,14", points(Style.STRAIGHT));
        assertEquals("5,2 11,2 13~3 14,5 14,11 13~13 11,14 5,14 3~13 2,11 2,5 3~3", points(Style.ROUNDED));
        assertEquals("2,2 14,2 14,14 2,14 / 6,6 10,6 10,10 6,10", points(Style.DOUBLE));
        assertEquals("8~2 14~8 8~14 2~8", points(Style.WAVY));
        assertEquals("2,2 8,2 14,2 14,8 14,14 8,14 2,14 2,8", points(Style.ZIGZAG));
        assertEquals("3~5 5~3 8~2 11~3 13~5 14~8 13~11 11~13 8~14 5~13 3~11 2~8", points(Style.SCALLOPED));
        assertEquals("2,6 2,2 6,2 / 10,2 14,2 14,6 / 14,10 14,14 10,14 / 6,14 2,14 2,10", points(Style.DASHED));
        assertEquals("5,2 11,2 11,5 14,5 14,11 11,11 11,14 5,14 5,11 2,11 2,5 5,5", points(Style.DECO));
        assertEquals("4~2 8~6 12~2 16~6 20~2 24~6 28~2 30~8 28~14 24~10 20~14 16~10 12~14 8~10 4~14 2~8",
            points(Style.WAVY, 2, Thickness.THIN), "thin glass swings 4");
        assertEquals("4~2 8~5 12~2 16~5 20~2 24~5 28~2 30~8 28~14 24~11 20~14 16~11 12~14 8~11 4~14 2~8",
            points(Style.WAVY, 2, Thickness.REGULAR), "regular glass swings 3");
        assertEquals("4~2 8~4 12~2 16~4 20~2 24~4 28~2 30~8 28~14 24~12 20~14 16~12 12~14 8~12 4~14 2~8",
            points(Style.WAVY, 2, Thickness.BOLD), "bold glass swings 2");
        assertEquals("2,2 8,2 12,6 16,2 20,6 24,2 30,2 30,8 30,14 24,14 20,10 16,14 12,10 8,14 2,14 2,8",
            points(Style.ZIGZAG, 2, Thickness.REGULAR), "two blocks across");
    }

    // Every style, size a sign may have and thickness, its frame laid in pink on a blank design of its size.
    private static final List<Frame> FRAMES = frames();

    private static List<Frame> frames() {
        List<Frame> frames = new ArrayList<>();
        for (Style style : Style.values()) {
            for (Thickness thickness : Thickness.values()) {
                frames.addAll(sizes().stream().map(size -> new Frame(style, size[0], size[1], thickness)).toList());
            }
        }
        return frames;
    }

    // Every size a sign may have, across and up.
    private static List<int[]> sizes() {
        List<int[]> sizes = new ArrayList<>();
        for (int across = 1; across <= Limits.MAX_WIDTH; across++) {
            for (int up = 1; up <= Limits.MAX_HEIGHT; up++) {
                sizes.add(new int[] {across, up});
            }
        }
        return sizes.stream().filter(size -> Limits.sizeFits(size[0], size[1])).toList();
    }

    /** A frame laid in pink round a blank design of its size, for its checks to name. */
    private record Frame(Style style, int across, int up, Thickness thickness) {
        Design design() {
            return Design.blank(across, up).withTubes(Frames.laid(style, across, up, PINK, thickness));
        }
    }

    // That a side's crests lie every repeat, a wave's from half a repeat in, two a block of a side so many blocks long,
    // but one in the middle of a block-long side; a zigzag's and a scallop's from a repeat in, one fewer, but none on a
    // zigzag's block-long side, which lies straight.
    private static void assertCrests(Frame frame, List<Double> crests, int blocks) {
        boolean wave = frame.style() == Style.WAVY && blocks > 1;
        boolean straight = frame.style() == Style.ZIGZAG && blocks == 1;
        assertEquals(wave ? 2 * blocks : straight ? 0 : 2 * blocks - 1, crests.size(), frame + " " + crests);
        int first = wave ? Frames.REPEAT / 2 : Frames.REPEAT;
        for (int crest = 0; crest < crests.size(); crest++) {
            assertEquals(first + crest * Frames.REPEAT, crests.get(crest), 0.25, frame + " " + crests);
        }
    }

    // The left, bottom, right and top the design's tubes reach as drawn, sampled finely.
    private static float[] extent(Design design) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Tube tube : design.tubes()) {
            float[] path = TubePath.sample(tube, FINE);
            for (int at = 0; at < path.length; at += 2) {
                box[0] = Math.min(box[0], path[at]);
                box[1] = Math.min(box[1], path[at + 1]);
                box[2] = Math.max(box[2], path[at]);
                box[3] = Math.max(box[3], path[at + 1]);
            }
        }
        return box;
    }

    // How far along the bottom side, or up the left one, so many blocks long, the drawn loop comes nearest that side,
    // in order, away from its corners: each place among the samples within a repeat of the side that lies no farther in
    // than either neighbour and nearer than one, a lone nearest sample or either end of a straight run.
    private static List<Double> crests(float[] path, boolean bottom, int blocks) {
        int samples = path.length / 2;
        double end = blocks * Limits.PIXELS - Frames.INSET - 0.5;
        List<Double> crests = new ArrayList<>();
        for (int at = 0; at < samples; at++) {
            double in = in(path, at, bottom);
            double before = in(path, (at + samples - 1) % samples, bottom);
            double after = in(path, (at + 1) % samples, bottom);
            double along = path[2 * at + (bottom ? 0 : 1)];
            if (in < Frames.REPEAT && in <= before && in <= after && (in < before || in < after)
                && along > Frames.INSET + 0.5 && along < end) {
                crests.add(along);
            }
        }
        crests.sort(Double::compare);
        return crests;
    }

    // How far in from the bottom side, or the left one, a sample lies.
    private static double in(float[] path, int at, boolean bottom) {
        return path[2 * at + (bottom ? 1 : 0)];
    }

    // How tightly a tube's drawn path bends at its tightest, away from its sharp points: the radius of the circle
    // through a sample and its two neighbours, at every sample not within half a pixel of one.
    private static double tightest(float[] path, Tube tube) {
        int samples = path.length / 2;
        double tightest = Double.MAX_VALUE;
        for (int at = 0; at < samples; at++) {
            if (!nearSharp(path[2 * at], path[2 * at + 1], tube)) {
                tightest = Math.min(tightest, radius(path, (at + samples - 1) % samples, at, (at + 1) % samples));
            }
        }
        return tightest;
    }

    // Whether a place lies within half a pixel of one of a tube's sharp points.
    private static boolean nearSharp(float x, float y, Tube tube) {
        return tube.points().stream().anyMatch(point -> point.sharp() && Math.hypot(point.x() - x, point.y() - y)
            < 0.5);
    }

    // The radius of the circle through three samples of a path, by their places.
    private static double radius(float[] path, int before, int at, int after) {
        double ax = path[2 * before];
        double ay = path[2 * before + 1];
        double bx = path[2 * at];
        double by = path[2 * at + 1];
        double cx = path[2 * after];
        double cy = path[2 * after + 1];
        double cross = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
        if (Math.abs(cross) < 1e-12) {
            return Double.MAX_VALUE;
        }
        return Math.hypot(bx - ax, by - ay) * Math.hypot(cx - bx, cy - by) * Math.hypot(ax - cx, ay - cy)
            / (2 * Math.abs(cross));
    }

    // Every point of a design's tubes, by place alone.
    private static Set<List<Integer>> places(Design design) {
        return design.tubes().stream().flatMap(tube -> tube.points().stream())
            .map(point -> List.of(point.x(), point.y())).collect(Collectors.toSet());
    }

    // A style's frame round a one-block sign, its tubes' points in order, "x,y" sharp and "x~y" smooth, tubes apart.
    private static String points(Style style) {
        return points(style, 1, Thickness.THIN);
    }

    // A style's frame round a sign so many blocks across and one up in a glass, as points(Style) writes it.
    private static String points(Style style, int across, Thickness thickness) {
        return Frames.laid(style, across, 1, PINK, thickness).stream().map(tube -> tube.points().stream()
            .map(point -> point.x() + (point.sharp() ? "," : "~") + point.y()).collect(Collectors.joining(" ")))
            .collect(Collectors.joining(" / "));
    }
}
