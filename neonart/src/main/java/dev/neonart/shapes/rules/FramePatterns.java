package dev.neonart.shapes.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import java.util.ArrayList;
import java.util.List;

/**
 * The repeating frames' loops ({@link Frames}): each side laid by how far along it and how far in from the sign's edge
 * a point lies, then turned onto the sign, the bottom side first and the others counterclockwise after it. Crests lie
 * {@link Frames#INSET} in: a zigzag's and a scallop's every {@link Frames#REPEAT} pixels along from a repeat in, a
 * wave's every block from half a block in, so it reads as slow and rolling beside a zigzag's teeth from afar, where
 * the glow blurs a crest's shape. A zigzag's corners are a plain right angle; a scallop's and a wave's one round sweep,
 * as two crests meeting a corner's width apart would hook.
 */
final class FramePatterns {
    // How long a wave is, crest to crest, in pixels: a block, its troughs on the seams between blocks.
    private static final int WAVE = Limits.PIXELS;
    // How far in a scallop's shoulders lie, in pixels, and how far along from its cusps: three points an arch, which
    // keep every arch round and the largest sign's frame within a tube's points.
    private static final int SHOULDER_IN = 3;
    private static final int SHOULDER_ALONG = 1;
    // A scallop's and a wave's sweep round a corner, between the crests either side of it: two points, how far along
    // the side they start and how far in, the first nearer that side's start, the arc a circle round the corner's
    // inner square.
    private static final int SWEEP_NEAR = 3;
    private static final int SWEEP_FAR = 5;

    private FramePatterns() {
    }

    /**
     * A wave's loop round a sign so many blocks across and up, smooth: a crest {@link Frames#INSET} in the middle of
     * each block of a side, troughs {@link Frames#SWING} farther in on the seams between them, and round each corner
     * the sweep a scallop's takes between the crests either side of it; a side a block long one crest between two
     * sweeps. The same in every glass, as a wave a block long bends gentler than the boldest glass asks.
     */
    static List<Point> waves(int across, int up) {
        return Side.round(across, up).stream().flatMap(side -> waves(side).stream()).toList();
    }

    // A side's half of the sweep round the corner it starts at, and its crests and troughs, from half a wave along to
    // half a wave short of its end.
    private static List<Point> waves(Side side) {
        List<Point> points = new ArrayList<>(sweep(side));
        for (int along = WAVE / 2; along <= side.length() - WAVE / 2; along += WAVE / 2) {
            boolean crest = along % WAVE != 0;
            points.add(side.at(along, crest ? Frames.INSET : Frames.INSET + Frames.SWING, false));
        }
        return points;
    }

    /**
     * A zigzag's loop round a sign so many blocks across and up, sharp: each corner a plain right angle
     * {@link Frames#INSET} in, crests as far in a repeat along from it and every repeat after, troughs a swing farther
     * in between them, so a side a block long lies straight.
     */
    static List<Point> zigzags(int across, int up, int swing) {
        return Side.round(across, up).stream().flatMap(side -> zigzags(side, swing).stream()).toList();
    }

    // A side's corner, at its start, and its crests and troughs, from a repeat along to a repeat short of its end.
    private static List<Point> zigzags(Side side, int swing) {
        List<Point> points = new ArrayList<>();
        points.add(side.at(Frames.INSET, Frames.INSET, true));
        for (int along = Frames.REPEAT; along <= side.length() - Frames.REPEAT; along += Frames.REPEAT / 2) {
            boolean crest = along % Frames.REPEAT == 0;
            points.add(side.at(along, crest ? Frames.INSET : Frames.INSET + swing, true));
        }
        return points;
    }

    /**
     * A scalloped loop round a sign so many blocks across and up: arches between sharp cusps a swing in from the
     * crests, a smooth shoulder near either cusp, and round each corner one sweep between the two tops either side of
     * it, a repeat along each side from the corner; a side a block long is the one top between two sweeps.
     */
    static List<Point> scallops(int across, int up) {
        return Side.round(across, up).stream().flatMap(side -> scallops(side).stream()).toList();
    }

    // A side's half of the sweep round the corner it starts at, its first top, its cusps and shoulders, and its last
    // top, a repeat short of its end.
    private static List<Point> scallops(Side side) {
        int cusp = Frames.INSET + Frames.SWING;
        int last = side.length() - Frames.REPEAT;
        List<Point> points = new ArrayList<>(sweep(side));
        points.add(side.at(Frames.REPEAT, Frames.INSET, false));
        for (int along = Frames.REPEAT * 3 / 2; along < last; along += Frames.REPEAT) {
            points.add(side.at(along - SHOULDER_ALONG, SHOULDER_IN, false));
            points.add(side.at(along, cusp, true));
            points.add(side.at(along + SHOULDER_ALONG, SHOULDER_IN, false));
        }
        if (last > Frames.REPEAT) {
            points.add(side.at(last, Frames.INSET, false));
        }
        return points;
    }

    // A side's half of the sweep round the corner it starts at, smooth.
    private static List<Point> sweep(Side side) {
        return List.of(side.at(SWEEP_NEAR, SWEEP_FAR, false), side.at(SWEEP_FAR, SWEEP_NEAR, false));
    }

    /**
     * A side of a sign's edge, counterclockwise: where it starts, which way it runs and which way is in, and how long
     * it is, in pixels.
     */
    private record Side(int x, int y, int alongX, int alongY, int length) {
        // The four sides of a sign so many blocks across and up, from the bottom counterclockwise.
        static List<Side> round(int across, int up) {
            int wide = across * Limits.PIXELS;
            int high = up * Limits.PIXELS;
            return List.of(new Side(0, 0, 1, 0, wide), new Side(wide, 0, 0, 1, high), new Side(wide, high, -1, 0, wide),
                new Side(0, high, 0, -1, high));
        }

        // The point so far along the side and so far in from it, sharp or smooth: in is the way along turned left.
        Point at(int along, int in, boolean sharp) {
            int px = x + along * alongX - in * alongY;
            int py = y + along * alongY + in * alongX;
            return sharp ? Point.sharp(px, py) : Point.smooth(px, py);
        }
    }
}
