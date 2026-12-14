package dev.neonart.shapes.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import java.util.ArrayList;
import java.util.List;

/**
 * The repeating frames' loops ({@link Frames}): each side laid by how far along it and how far in from the sign's edge
 * a point lies, then turned onto the sign, the bottom side first and the others counterclockwise after it. Crests lie
 * {@link Frames#INSET} in, every {@link Frames#REPEAT} pixels along. A wave's start half a repeat in, so each side ends
 * on a crest a corner's two sides share, the corner one smooth outward bend; a zigzag's and a scallop's a repeat in,
 * their corners a plain right angle and one round sweep, as two crests meeting a corner's width apart would hook.
 */
final class FramePatterns {
    // How far in a scallop's shoulders lie, in pixels, and how far along from its cusps: three points an arch, which
    // keep every arch round and the largest sign's frame within a tube's points.
    private static final int SHOULDER_IN = 3;
    private static final int SHOULDER_ALONG = 1;
    // A scallop's sweep round a corner, between the tops either side of it: two points, how far along the side they
    // start and how far in, the first nearer that side's start, the arc a circle round the corner's inner square.
    private static final int SWEEP_NEAR = 3;
    private static final int SWEEP_FAR = 5;

    private FramePatterns() {
    }

    /**
     * A wave's loop round a sign so many blocks across and up, smooth: crests {@link Frames#INSET} in, troughs a swing
     * farther in between them; a side a block long one crest in its middle, as a trough there would pinch the sign's
     * ends and two crests would bow out past the inset between them.
     */
    static List<Point> waves(int across, int up, int swing) {
        return Side.round(across, up).stream().flatMap(side -> waves(side, swing).stream()).toList();
    }

    // A side's crests and troughs, from half a repeat along to half a repeat short of its end; a block-long side's
    // crest.
    private static List<Point> waves(Side side, int swing) {
        if (side.length() == Limits.PIXELS) {
            return List.of(side.at(Limits.PIXELS / 2, Frames.INSET, false));
        }
        List<Point> points = new ArrayList<>();
        for (int along = Frames.REPEAT / 2; along <= side.length() - Frames.REPEAT / 2; along += Frames.REPEAT / 2) {
            boolean crest = along / (Frames.REPEAT / 2) % 2 == 1;
            points.add(side.at(along, crest ? Frames.INSET : Frames.INSET + swing, false));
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
        List<Point> points = new ArrayList<>();
        points.add(side.at(SWEEP_NEAR, SWEEP_FAR, false));
        points.add(side.at(SWEEP_FAR, SWEEP_NEAR, false));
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
