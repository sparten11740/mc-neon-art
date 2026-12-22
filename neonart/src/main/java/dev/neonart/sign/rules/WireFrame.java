package dev.neonart.sign.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.sign.rules.MountParts.Box;
import dev.neonart.tube.rules.Footprint;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * The thin black wire frame a free sign with no backing is held in (docs/backlog/28-acrylic-and-wire-frame.md), as a
 * classic window sign is: a rectangle a pixel clear of its tubes' outline, each side the grid has room for, and a
 * clip from each tube straight to the nearest side it reaches past no other tube. In the blocks' middle, where the
 * tubes' axis lies, so it never crosses a tube.
 */
final class WireFrame {
    /** The wire's color, as ARGB: near black. */
    static final int WIRE = 0xFF1C1C21;
    // How thick the wire is, in pixels, and how far clear of the tubes' outline it runs.
    private static final float THICK = 0.5F;
    private static final int CLEAR = 1;
    // A pixel's step each way: below, above, left and right.
    private static final int[][] STEPS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    private final List<Box> boxes = new ArrayList<>();
    private final Footprint pixels;

    private WireFrame(List<Box> boxes, Footprint pixels) {
        this.boxes.addAll(boxes);
        this.pixels = pixels;
    }

    /** The frame round a design's tubes, given the pixels they cover. */
    static WireFrame of(Design design, Footprint tubes) {
        int[] bounds = tubes.bounds();
        if (bounds == null) {
            return new WireFrame(List.of(), tubes);
        }
        int width = tubes.width();
        int height = tubes.height();
        int left = side(bounds[0] - 1 - CLEAR, bounds[0] - 1, 0, width);
        int bottom = side(bounds[1] - 1 - CLEAR, bounds[1] - 1, 0, height);
        int right = side(bounds[2] + 1 + CLEAR, bounds[2] + 1, 0, width);
        int top = side(bounds[3] + 1 + CLEAR, bounds[3] + 1, 0, height);
        int fromX = left >= 0 ? left : bounds[0];
        int toX = right >= 0 ? right : bounds[2];
        int fromY = bottom >= 0 ? bottom : bounds[1];
        int toY = top >= 0 ? top : bounds[3];
        List<Box> boxes = new ArrayList<>();
        Footprint wire = Footprint.empty(width, height);
        for (int y : new int[] {bottom, top}) {
            if (y >= 0) {
                boxes.add(wire(fromX, y, toX + 1, y + 1, true));
                wire = wire.with(Footprint.box(width, height, fromX, y, toX + 1, y + 1));
            }
        }
        for (int x : new int[] {left, right}) {
            if (x >= 0) {
                boxes.add(wire(x, fromY, x + 1, toY + 1, false));
                wire = wire.with(Footprint.box(width, height, x, fromY, x + 1, toY + 1));
            }
        }
        clips(design, wire, boxes);
        return new WireFrame(boxes, wire);
    }

    // The line a side runs along, the first given where the grid has room, else the second, else none (-1).
    private static int side(int clear, int touching, int from, int past) {
        return clear >= from && clear < past ? clear : touching >= from && touching < past ? touching : -1;
    }

    // A length of wire along the pixels from x1, y1 to before x2, y2, across them or up them, as thin as the wire the
    // other way, in the blocks' middle.
    private static Box wire(float x1, float y1, float x2, float y2, boolean across) {
        float in = (1 - THICK) / 2;
        return MountParts.box(across ? x1 : x1 + in, across ? y1 + in : y1, MountParts.MIDDLE - THICK / 2,
            across ? x2 : x2 - in, across ? y2 - in : y2, MountParts.MIDDLE + THICK / 2, WIRE);
    }

    // Clips each tube to what holds it already, the frame first: the shortest straight clip from its pixel nearest
    // each side out to the frame or a tube clipped before, past no other tube; round after round, so a tube inside
    // another is clipped to it once it is held. A tube no clip reaches so is clipped to the nearest tube it meets.
    private static void clips(Design design, Footprint frame, List<Box> boxes) {
        Clipping clipping = new Clipping(design, frame, boxes);
        boolean loose = false;
        while (true) {
            boolean progress = clipping.round(loose);
            if (!progress && loose) {
                return;
            }
            loose = !progress;
        }
    }

    /** The tubes clipped so far, and the pixels that hold them: the frame's and theirs. */
    private static final class Clipping {
        private final List<Footprint> each = new ArrayList<>();
        // How many tubes cover each pixel, by its index.
        private final int[] covering;
        private final Footprint frame;
        private final List<Box> boxes;
        private final boolean[] clipped;
        private Footprint held;

        Clipping(Design design, Footprint frame, List<Box> boxes) {
            for (int tube = 0; tube < design.tubes().size(); tube++) {
                each.add(Footprint.of(design, tube));
            }
            this.frame = frame;
            this.boxes = boxes;
            this.covering = new int[frame.width() * frame.height()];
            for (Footprint tube : each) {
                for (int i = 0; i < covering.length; i++) {
                    covering[i] += tube.at(i) ? 1 : 0;
                }
            }
            this.clipped = new boolean[each.size()];
            this.held = frame;
        }

        // Clips each tube not clipped yet that a clip reaches what is held from, or, loose, any other tube; whether
        // any was.
        boolean round(boolean loose) {
            boolean progress = false;
            for (int tube = 0; tube < each.size(); tube++) {
                progress |= !clipped[tube] && clipped(tube, loose);
            }
            return progress;
        }

        private boolean clipped(int tube, boolean loose) {
            Footprint own = each.get(tube);
            Footprint others = Footprint.where(frame.width(), frame.height(),
                i -> covering[i] > (own.at(i) ? 1 : 0));
            Box clip = clip(own, loose ? held.with(others) : held, others, frame);
            if (clip == null && !own.grown(1).meets(held)) {
                return false;
            }
            clipped[tube] = true;
            held = held.with(own);
            if (clip != null) {
                boxes.add(clip);
            }
            return true;
        }
    }

    // The shortest straight clip from a tube's pixel nearest each side out to a pixel held, the first it meets of the
    // others' or held: into the frame's wire, or up to another tube's pixel; none where it meets none, or one not held
    // first.
    @Nullable
    private static Box clip(Footprint tube, Footprint held, Footprint others, Footprint frame) {
        int[] bounds = tube.bounds();
        if (bounds == null) {
            return null;
        }
        Box best = null;
        int shortest = Integer.MAX_VALUE;
        for (int way = 0; way < 4; way++) {
            int[] from = extreme(tube, bounds, way);
            int[] reached = reached(tube, held, others, from, way);
            if (reached == null || reached[0] == 0 || reached[0] >= shortest) {
                continue;
            }
            shortest = reached[0];
            int x = reached[1];
            int y = reached[2];
            // Into the frame's wire, to its middle, or through another tube's outer pixel; and back through the tube's
            // own outer pixels, so the clip ends inside both glasses, never short of them.
            float into = frame.has(x, y) ? 0.5F : 1;
            int[] inward = {from[0] - STEPS[way][0], from[1] - STEPS[way][1]};
            float sink = tube.has(inward[0], inward[1]) ? 1.5F : 1;
            best = switch (way) {
                case 0 -> wire(from[0], y + 1 - into, from[0] + 1, from[1] + sink, false);
                case 1 -> wire(from[0], from[1] + 1 - sink, from[0] + 1, y + into, false);
                case 2 -> wire(x + 1 - into, from[1], from[0] + sink, from[1] + 1, true);
                default -> wire(from[0] + 1 - sink, from[1], x + into, from[1] + 1, true);
            };
        }
        return best;
    }

    // Out from a tube's pixel one way, below, above, left or right, the first pixel held or another tube's, as how many
    // pixels lie between and its x and y; none where it is another tube's, not held, or the way runs off the grid or
    // back into the tube first.
    @Nullable
    private static int[] reached(Footprint tube, Footprint held, Footprint others, int[] from, int way) {
        int[][] steps = STEPS;
        int x = from[0] + steps[way][0];
        int y = from[1] + steps[way][1];
        int between = 0;
        while (x >= 0 && y >= 0 && x < tube.width() && y < tube.height() && !tube.has(x, y)) {
            if (held.has(x, y) || others.has(x, y)) {
                return held.has(x, y) ? new int[] {between, x, y} : null;
            }
            between++;
            x += steps[way][0];
            y += steps[way][1];
        }
        return null;
    }

    // A tube's pixel nearest a side, the middle one of those as near: lowest, highest, leftmost or rightmost.
    private static int[] extreme(Footprint tube, int[] bounds, int way) {
        List<int[]> nearest = new ArrayList<>();
        boolean row = way < 2;
        int line = bounds[way == 0 ? 1 : way == 1 ? 3 : way == 2 ? 0 : 2];
        int from = row ? bounds[0] : bounds[1];
        int to = row ? bounds[2] : bounds[3];
        for (int at = from; at <= to; at++) {
            if (row ? tube.has(at, line) : tube.has(line, at)) {
                nearest.add(row ? new int[] {at, line} : new int[] {line, at});
            }
        }
        return nearest.get(nearest.size() / 2);
    }

    /** Its wires and clips, as metal. */
    List<Box> boxes() {
        return List.copyOf(boxes);
    }

    /** The pixels its sides run through, which a mount holds it by. */
    Footprint pixels() {
        return pixels;
    }
}
