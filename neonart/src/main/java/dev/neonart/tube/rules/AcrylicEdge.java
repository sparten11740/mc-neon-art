package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The cut edge of a design's acrylic panel as it shows from the side: walls round the panel's smooth cut ({@link
 * AcrylicCut}), or round its whole pixels where it is drawn in them, from its back to its face, so it is a slab and no
 * sheet. Clear acrylic carries the light it takes in to
 * its cut edge, so each wall shows in the color of the tube nearest it, as bright as that tube is, whitened as polished
 * acrylic is: brighter by the tubes, at its face, than at its back, and where it faces the light.
 */
final class AcrylicEdge {
    /** The most walls a panel's edge is drawn with: past them its cut is followed less closely. */
    static final int MOST_WALLS = 768;
    // How far a wall may lie off the cut it follows, in pixels, close up, and how many times further each try after.
    private static final float CLOSE = 0.08F;
    private static final float WIDER = 1.6F;
    // How finely the tubes' paths are followed, to find the nearest, in pixels.
    private static final double TOLERANCE = 0.4;
    // How far the tube's color lies toward the panel's own.
    private static final float WHITENED = 0.2F;
    // How opaque a wall is at the panel's face and at its back, of 255, where it faces away from the light, and how
    // much more where it faces it.
    private static final int FRONT = 0x98;
    private static final int BACK = 0x50;
    private static final int SHINE = 0x40;
    // How opaque a wall is beside an unlit tube, of 255: clear acrylic, showing by what little it catches.
    private static final int UNLIT = 0x28;
    // The way to the light in the sign's plane, up and to the left, as the tubes' glass has it.
    private static final float LIGHT_X = -0.496F;
    private static final float LIGHT_Y = 0.868F;

    private AcrylicEdge() {
    }

    /** Draws the walls round a design's panel cut so, from one depth off the wall to another, in pixels. */
    static void draw(TubeMesh.Builder walls, Design design, AcrylicCut cut, float back, float face, float coarser) {
        List<Path> paths = design.tubes().stream().map(Path::of).toList();
        for (float[] loop : loops(cut, CLOSE * coarser)) {
            int count = loop.length / 2;
            for (int i = 0; i < count; i++) {
                wall(walls, design, paths, new Side(loop, i, (i + 1) % count), back, face);
            }
        }
    }

    /**
     * Draws the walls round a design's panel of whole pixels, from one depth off the wall to another, in pixels: along
     * each row and column, one for each run of pixels side by side with none beyond.
     */
    static void draw(TubeMesh.Builder walls, Design design, Footprint panel, float back, float face) {
        List<Path> paths = design.tubes().stream().map(Path::of).toList();
        for (int y = 0; y <= panel.height(); y++) {
            for (int x = 0; x <= panel.width(); x++) {
                run(walls, design, paths, panel, new int[] {x, y, 1, 0}, back, face);
                run(walls, design, paths, panel, new int[] {x, y, 0, 1}, back, face);
            }
        }
    }

    // The wall starting at a corner of the pixels, along x or y as given, where one does: on while the panel lies on
    // the same side of it alone, the panel to the left of its way.
    private static void run(TubeMesh.Builder walls, Design design, List<Path> paths, Footprint panel, int[] start,
        float back, float face) {
        int x = start[0];
        int y = start[1];
        int dx = start[2];
        int dy = start[3];
        int side = side(panel, x, y, dx);
        if (side == 0 || side(panel, x - dx, y - dy, dx) == side) {
            return;
        }
        int length = 1;
        while (side(panel, x + length * dx, y + length * dy, dx) == side) {
            length++;
        }
        // A corner past either end on the same line, so both ends face the light as the wall does.
        int from = side > 0 ? 0 : length;
        int to = length - from;
        float[] line = new float[8];
        int[] corners = {from - side, from, to, to + side};
        for (int i = 0; i < corners.length; i++) {
            line[2 * i] = x + corners[i] * dx;
            line[2 * i + 1] = y + corners[i] * dy;
        }
        wall(walls, design, paths, new Side(line, 1, 2), back, face);
    }

    // Which side of a pixel's edge from a corner, along x or else y, the panel lies on alone: 1 to its left, -1 to its
    // right, 0 on both or neither.
    private static int side(Footprint panel, int x, int y, int dx) {
        boolean left = dx == 1 ? panel.has(x, y) : panel.has(x - 1, y);
        boolean right = dx == 1 ? panel.has(x, y - 1) : panel.has(x, y);
        return left == right ? 0 : left ? 1 : -1;
    }

    /**
     * A tube's path to find the nearest place on: its samples, a closed one's first again at its end, and how far
     * along it each lies, as a share of its length.
     */
    private record Path(float[] samples, float[] along) {
        static Path of(Tube tube) {
            float[] open = TubePath.sample(tube, TOLERANCE);
            float[] along = TubePath.along(open, tube.closed());
            float length = Math.max(1e-6F, along[along.length - 1]);
            float[] samples = Arrays.copyOf(open, 2 * along.length);
            if (tube.closed()) {
                samples[open.length] = open[0];
                samples[open.length + 1] = open[1];
            }
            for (int i = 0; i < along.length; i++) {
                along[i] /= length;
            }
            return new Path(samples, along);
        }
    }

    /** The place on a design's tubes nearest a point: its tube, how far along it, and how far off, squared. */
    private record Place(int tube, float along, float off) {
    }

    /** A side of a loop, from one of its corners to the next. */
    private record Side(float[] loop, int from, int to) {
    }

    private static void wall(TubeMesh.Builder walls, Design design, List<Path> paths, Side side, float back,
        float face) {
        float[] loop = side.loop();
        float x1 = loop[2 * side.from()];
        float y1 = loop[2 * side.from() + 1];
        float x2 = loop[2 * side.to()];
        float y2 = loop[2 * side.to() + 1];
        Place place = nearest(paths, (x1 + x2) / 2, (y1 + y2) / 2);
        int tube = place.tube();
        int color = TubeLook.mixed(design.tubes().get(tube).color(), AcrylicPanel.COLOR, WHITENED) & 0xFFFFFF;
        int from = Math.round(SHINE * facing(loop, side.from()));
        int to = Math.round(SHINE * facing(loop, side.to()));
        int[] lit = {BACK + from << 24 | color, BACK + to << 24 | color, FRONT + to << 24 | color,
            FRONT + from << 24 | color};
        int dark = UNLIT << 24 | AcrylicPanel.COLOR;
        walls.tube(tube);
        walls.at(place.along());
        walls.quad(TubeMesh.corners(TubeMesh.block(x1, y1, back), TubeMesh.block(x2, y2, back),
            TubeMesh.block(x2, y2, face), TubeMesh.block(x1, y1, face)), lit, new int[] {dark, dark, dark, dark});
    }

    // How squarely a loop faces the light at one of its corners, from 0 to 1, by the way out between its two sides.
    private static float facing(float[] loop, int corner) {
        int count = loop.length / 2;
        int before = (corner + count - 1) % count;
        int after = (corner + 1) % count;
        float dx = loop[2 * after] - loop[2 * before];
        float dy = loop[2 * after + 1] - loop[2 * before + 1];
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        // The panel lies to the left of a loop's way round, so out is to its right.
        return length == 0 ? 0 : Math.max(0, (dy * LIGHT_X - dx * LIGHT_Y) / length);
    }

    private static Place nearest(List<Path> paths, float x, float y) {
        Place nearest = new Place(0, 0, Float.MAX_VALUE);
        for (int tube = 0; tube < paths.size(); tube++) {
            nearest = nearest(paths.get(tube), tube, new float[] {x, y}, nearest);
        }
        return nearest;
    }

    // The nearest place on a tube to a point, or one found before where that is nearer.
    private static Place nearest(Path path, int tube, float[] point, Place before) {
        Place nearest = before;
        float[] at = path.samples();
        for (int i = 0; i < path.along().length; i++) {
            int j = Math.min(i + 1, path.along().length - 1);
            float[] line = {at[2 * i], at[2 * i + 1], at[2 * j], at[2 * j + 1]};
            float off = squared(point[0], point[1], line);
            if (off < nearest.off()) {
                float t = Footprint.along(point[0], point[1], line);
                nearest = new Place(tube, path.along()[i] + t * (path.along()[j] - path.along()[i]), off);
            }
        }
        return nearest;
    }

    // How far a point lies from a line between two others, squared.
    private static float squared(float x, float y, float[] line) {
        float dx = line[2] - line[0];
        float dy = line[3] - line[1];
        float t = Footprint.along(x, y, line);
        float ox = x - line[0] - t * dx;
        float oy = y - line[1] - t * dy;
        return ox * ox + oy * oy;
    }

    /**
     * The loops a panel's cut runs in, each its corners' x and y in turn, in pixels, the panel to the left of its way
     * round, no further off the cut than so many pixels, or than keeps them within {@link #MOST_WALLS} together.
     */
    static List<float[]> loops(AcrylicCut cut, float tolerance) {
        List<float[]> traced = traced(cut);
        List<float[]> loops;
        float off = tolerance;
        do {
            float within = off;
            loops = traced.stream().map(loop -> simplified(loop, within)).filter(loop -> loop.length >= 6).toList();
            off *= WIDER;
        } while (loops.stream().mapToInt(loop -> loop.length / 2).sum() > MOST_WALLS);
        return loops;
    }

    // The cut's loops as it crosses the lines between the field's corners, a corner of the loop at each: every cell's
    // stretch of the cut runs from one of its sides to another, which the next cell's starts at.
    private static List<float[]> traced(AcrylicCut cut) {
        Map<Integer, Integer> next = new HashMap<>();
        for (int cell = 0; cell < cut.width() * cut.height(); cell++) {
            stretches(cut, cell % cut.width(), cell / cut.width(), next);
        }
        List<float[]> loops = new ArrayList<>();
        while (!next.isEmpty()) {
            loops.add(loop(cut, next));
        }
        return loops;
    }

    private static float[] loop(AcrylicCut cut, Map<Integer, Integer> next) {
        List<float[]> corners = new ArrayList<>();
        Integer at = next.keySet().iterator().next();
        for (Integer to = next.remove(at); to != null; to = next.remove(at)) {
            corners.add(cut.crossing(at));
            at = to;
        }
        float[] loop = new float[2 * corners.size()];
        for (int i = 0; i < loop.length; i++) {
            loop[i] = corners.get(i / 2)[i % 2];
        }
        return loop;
    }

    // A cell's stretches of the cut: going round the cell counterclockwise, one from each side the panel is left
    // across to the next it is entered across, so the panel lies to its left.
    private static void stretches(AcrylicCut cut, int x, int y, Map<Integer, Integer> next) {
        boolean[] in = {cut.inside(x, y), cut.inside(x + 1, y), cut.inside(x + 1, y + 1), cut.inside(x, y + 1)};
        for (int side = 0; side < 4; side++) {
            if (in[side] && !in[(side + 1) % 4]) {
                next.put(cut.side(x, y, side), cut.side(x, y, entered(in, side)));
            }
        }
    }

    // The next of a cell's sides after one, going round, that the panel is entered across.
    private static int entered(boolean[] in, int side) {
        int into = (side + 1) % 4;
        while (in[into] || !in[(into + 1) % 4]) {
            into = (into + 1) % 4;
        }
        return into;
    }

    // A loop with the corners left out that lie no further than so many pixels off the lines between those kept.
    private static float[] simplified(float[] loop, float within) {
        int count = loop.length / 2;
        int far = 0;
        float best = -1;
        for (int i = 0; i < count; i++) {
            float dx = loop[2 * i] - loop[0];
            float dy = loop[2 * i + 1] - loop[1];
            if (dx * dx + dy * dy > best) {
                best = dx * dx + dy * dy;
                far = i;
            }
        }
        boolean[] kept = new boolean[count];
        kept[0] = true;
        kept[far] = true;
        keep(loop, 0, far, within, kept);
        keep(loop, far, count, within, kept);
        float[] left = new float[loop.length];
        int size = 0;
        for (int i = 0; i < loop.length; i++) {
            if (kept[i / 2]) {
                left[size++] = loop[i];
            }
        }
        return Arrays.copyOf(left, size);
    }

    // Keeps the corner furthest off the line between two kept, where further than allowed, and so on either side of it.
    private static void keep(float[] loop, int from, int to, float within, boolean[] kept) {
        int end = to % (loop.length / 2);
        float[] line = {loop[2 * from], loop[2 * from + 1], loop[2 * end], loop[2 * end + 1]};
        int furthest = -1;
        float best = within * within;
        for (int i = from + 1; i < to; i++) {
            float off = squared(loop[2 * i], loop[2 * i + 1], line);
            if (off > best) {
                best = off;
                furthest = i;
            }
        }
        if (furthest >= 0) {
            kept[furthest] = true;
            keep(loop, from, furthest, within, kept);
            keep(loop, furthest, to, within, kept);
        }
    }
}
