package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Tube;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * The smooth cut of a design's clear acrylic panel, as a laser cuts custom neon's: a margin out from its tubes' glass
 * all round, any hole closed, within the sign's grid. Found from a field sampled at every pixel's corners, how far
 * each lies past the cut, in pixels, less than nought inside it; the cut runs where the field crosses nought between
 * two corners, as a picture smooths it between its texels. Sampled a whole number of times a pixel, so the pixels it
 * reaches into and the panel's picture come from one field.
 */
final class AcrylicCut {
    // How finely a tube's path is followed, in pixels.
    private static final double TOLERANCE = 0.25;
    // A field's value where no tube is near, far past any cut.
    private static final float FAR = 1e3F;
    // How far inside, in pixels, a corner lies past which it shows only the face, wherever its field says the cut is
    // near: deep in a closed hole's place, where the hole's own cut no longer runs.
    private static final float DEEP = 1.5F;
    // The steps from a corner to those beside and those diagonal, as a chamfer sweep measures distance.
    private static final float DIAGONAL = 1.4142F;

    // The sign's size in pixels, how many pixels apart the field is sampled, and how many cells it has each way.
    private final int pixelsAcross;
    private final int pixelsUp;
    private final float step;
    private final int perPixel;
    private final int width;
    private final int height;
    private final int across;
    private final float[] field;

    private AcrylicCut(int pixelsAcross, int pixelsUp, float step) {
        this.pixelsAcross = pixelsAcross;
        this.pixelsUp = pixelsUp;
        this.step = step;
        this.perPixel = Math.max(1, Math.round(1 / step));
        this.width = Math.round(pixelsAcross / step);
        this.height = Math.round(pixelsUp / step);
        this.across = width + 1;
        this.field = new float[across * (height + 1)];
        Arrays.fill(field, FAR);
    }

    /**
     * The cut of a design's panel reaching so many pixels past its tubes' glass, sampled so many pixels apart: a share
     * of a pixel a whole number of times, or a number of pixels a block's divide by.
     */
    static AcrylicCut of(Design design, float margin, float step) {
        return of(design, design.tubes().stream().map(tube -> TubePath.sample(tube, TOLERANCE)).toArray(float[][]::new),
            margin, step);
    }

    /** The cut as {@link #of(Design, float, float)} has it, round the paths given for its tubes, sampled already. */
    static AcrylicCut of(Design design, float[][] paths, float margin, float step) {
        AcrylicCut cut = new AcrylicCut(design.width() * Limits.PIXELS, design.height() * Limits.PIXELS, step);
        for (int tube = 0; tube < paths.length; tube++) {
            cut.reach(design.tubes().get(tube), paths[tube], margin);
        }
        cut.keepWithin();
        cut.closeHoles();
        return cut;
    }

    /** How many cells the field has across, each so many pixels wide as it is sampled apart. */
    int width() {
        return width;
    }

    int height() {
        return height;
    }

    /** Whether a corner of the cells, counted from the lower left, lies inside the cut. */
    boolean inside(int x, int y) {
        return field[y * across + x] < 0;
    }

    /** How far past the cut a corner lies, in pixels; less than nought inside. */
    float at(int x, int y) {
        return field[y * across + x];
    }

    /**
     * One of a cell's four sides, from the lower going round counterclockwise, by a number of its own: the same for the
     * two cells it lies between.
     */
    int side(int x, int y, int side) {
        return switch (side) {
            case 0 -> 2 * (y * across + x);
            case 1 -> 2 * (y * across + x + 1) + 1;
            case 2 -> 2 * ((y + 1) * across + x);
            default -> 2 * (y * across + x) + 1;
        };
    }

    /** Where the cut crosses a cell's side ({@link #side}), x and y in pixels. */
    float[] crossing(int side) {
        int from = side / 2;
        boolean upright = side % 2 == 1;
        float before = field[from];
        float after = field[upright ? from + across : from + 1];
        float share = before / (before - after);
        float x = from % across;
        float y = from / across;
        return new float[] {(upright ? x : x + share) * step, (upright ? y + share : y) * step};
    }

    /** The pixels the panel reaches into at all, any of whose points within or round them it holds. */
    Footprint touched() {
        int across = pixelsAcross;
        return Footprint.where(across, pixelsUp, i -> held(i % across, i / across) > 0);
    }

    /** The pixels wholly in the panel, all of whose points within and round them it holds. */
    Footprint whole() {
        int across = pixelsAcross;
        int all = (perPixel + 1) * (perPixel + 1);
        return Footprint.where(across, pixelsUp, i -> held(i % across, i / across) == all);
    }

    // How many of a pixel's points, within it and round its edge, lie inside the cut.
    private int held(int x, int y) {
        int count = 0;
        int side = perPixel + 1;
        for (int k = 0; k < side * side; k++) {
            count += inside(x * perPixel + k % side, y * perPixel + k / side) ? 1 : 0;
        }
        return count;
    }

    // Brings the field near a tube down to how far each corner lies past the margin round its glass.
    private void reach(Tube tube, float[] path, float margin) {
        float out = tube.thickness().pixels() / 2 + margin;
        int samples = path.length / 2;
        int lines = tube.closed() && samples > 2 ? samples : samples - 1;
        if (samples == 1) {
            reachLine(new float[] {path[0], path[1], path[0], path[1]}, out);
        }
        for (int i = 0; i < lines; i++) {
            int j = (i + 1) % samples;
            reachLine(new float[] {path[2 * i], path[2 * i + 1], path[2 * j], path[2 * j + 1]}, out);
        }
    }

    // Only corners within a step past the cut are reached: those further out stay far, outside it, as only a cut's
    // neighborhood shows. Distances by square root, not hypot, as this runs for each corner near each line.
    private void reachLine(float[] line, float out) {
        float near = out + step;
        float dx = line[2] - line[0];
        float dy = line[3] - line[1];
        float lengthSquared = dx * dx + dy * dy;
        int left = Math.max(0, (int) Math.floor((Math.min(line[0], line[2]) - near) / step));
        int right = Math.min(width, (int) Math.ceil((Math.max(line[0], line[2]) + near) / step));
        int bottom = Math.max(0, (int) Math.floor((Math.min(line[1], line[3]) - near) / step));
        int top = Math.min(height, (int) Math.ceil((Math.max(line[1], line[3]) + near) / step));
        int span = right - left + 1;
        for (int k = 0; k < span * (top - bottom + 1); k++) {
            int index = (bottom + k / span) * across + left + k % span;
            float px = (left + k % span) * step - line[0];
            float py = (bottom + k / span) * step - line[1];
            float t = lengthSquared == 0 ? 0 : Math.max(0, Math.min(1, (px * dx + py * dy) / lengthSquared));
            float ox = px - t * dx;
            float oy = py - t * dy;
            float past = (float) Math.sqrt(ox * ox + oy * oy) - out;
            field[index] = Math.min(field[index], past);
        }
    }

    // Keeps the cut within the sign's grid: no corner further inside than it lies from the grid's edge.
    private void keepWithin() {
        for (int i = 0; i < field.length; i++) {
            float x = i % across * step;
            float y = i / across * step;
            float edge = Math.min(Math.min(x, pixelsAcross - x), Math.min(y, pixelsUp - y));
            field[i] = Math.max(field[i], -edge);
        }
    }

    // Closes the cut's holes: every corner outside it that cannot be reached from the grid's edge, past none inside.
    private void closeHoles() {
        boolean[] open = new boolean[field.length];
        Deque<Integer> next = new ArrayDeque<>();
        for (int i = 0; i < field.length; i++) {
            int x = i % across;
            int y = i / across;
            boolean edge = x == 0 || y == 0 || x == width || y == height;
            open[i] = edge && field[i] >= 0;
            if (open[i]) {
                next.add(i);
            }
        }
        while (!next.isEmpty()) {
            int i = next.poll();
            for (int beside : new int[] {i - 1, i + 1, i - across, i + across}) {
                spread(open, next, i, beside);
            }
        }
        float[] fromOpen = distances(open);
        for (int i = 0; i < field.length; i++) {
            boolean deep = !open[i] && fromOpen[i] * step > DEEP;
            field[i] = open[i] ? field[i] : deep || field[i] >= 0 ? Math.min(field[i], -1) : field[i];
        }
    }

    // How far each corner lies from the nearest open one, in steps, as a chamfer sweep measures it: down the grid and
    // back up, each corner taking the nearest of those it has passed beside it.
    private float[] distances(boolean[] open) {
        float[] far = new float[field.length];
        for (int i = 0; i < far.length; i++) {
            far[i] = open[i] ? 0 : FAR;
        }
        for (int i = 0; i < far.length; i++) {
            far[i] = Math.min(far[i], nearest(far, i, -1));
        }
        for (int i = far.length - 1; i >= 0; i--) {
            far[i] = Math.min(far[i], nearest(far, i, 1));
        }
        return far;
    }

    // The nearest distance to a corner through those before it in a sweep's way: beside it in its row, and in the row
    // it came from, straight and diagonal.
    private float nearest(float[] far, int i, int way) {
        int x = i % across;
        int y = i / across;
        float best = FAR;
        best = x + way >= 0 && x + way < across ? Math.min(best, far[i + way] + 1) : best;
        int row = y + way;
        if (row < 0 || row > height) {
            return best;
        }
        best = Math.min(best, far[row * across + x] + 1);
        best = x > 0 ? Math.min(best, far[row * across + x - 1] + DIAGONAL) : best;
        return x < width ? Math.min(best, far[row * across + x + 1] + DIAGONAL) : best;
    }

    // Opens a corner beside one open, in the grid and its row, if it lies outside the cut.
    private void spread(boolean[] open, Deque<Integer> next, int from, int beside) {
        boolean sameRowOrColumn = beside / across == from / across || beside % across == from % across;
        if (beside >= 0 && beside < field.length && sameRowOrColumn && !open[beside] && field[beside] >= 0) {
            open[beside] = true;
            next.add(beside);
        }
    }

    /**
     * How far into a pixel, coming in from one side, the cut is met all the way across it, as a share of the pixel:
     * from below, above, the left or the right; the further of where it is met along the pixel's two edges that way,
     * so metal as wide as the pixel meets the acrylic its whole width; nought where it is met at the side, all of it
     * where it is not met.
     */
    float met(int x, int y, int from) {
        return Math.max(metAlong(x, y, from, 0), metAlong(x, y, from, 1));
    }

    // Where the cut is met along one edge of a pixel, its first or second that way, coming in from a side.
    private float metAlong(int x, int y, int from, int edge) {
        float before = FAR;
        for (int s = 0; s <= perPixel; s++) {
            int along = from == 0 || from == 2 ? s : perPixel - s;
            int i = from < 2 ? (x + edge) * perPixel : x * perPixel + along;
            int j = from < 2 ? y * perPixel + along : (y + edge) * perPixel;
            float value = at(i, j);
            if (value < 0) {
                return s == 0 ? 0 : (s - 1 + before / (before - value)) / perPixel;
            }
            before = value;
        }
        return 1;
    }
}
