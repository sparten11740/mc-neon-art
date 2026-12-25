package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Tube;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;

/**
 * Pixels of a design's grid, as a mask: those a design's tubes cover ({@link #of}), and what is cut from them, as a
 * clear acrylic panel is ({@link AcrylicPanel}). Pixel (x, y) is the square from x to x + 1 across and y to y + 1
 * up, in the design's pixels from its lower left corner as seen from the front.
 */
public final class Footprint {
    // How finely a tube's path is sampled to find the pixels it covers, in pixels off its curve.
    private static final double TOLERANCE = 0.25;
    // How far past a pixel's middle its square reaches toward its corners: half its diagonal.
    private static final float HALF_DIAGONAL = 0.71F;

    private final int width;
    private final int height;
    private final boolean[] on;

    private Footprint(int width, int height, boolean[] on) {
        this.width = width;
        this.height = height;
        this.on = on;
    }

    /** No pixel of a grid so many pixels across and up. */
    public static Footprint empty(int width, int height) {
        return new Footprint(width, height, new boolean[width * height]);
    }

    /** The pixels of a box on a grid so many pixels across and up, from x1, y1 to before x2, y2, held to the grid. */
    public static Footprint box(int width, int height, int x1, int y1, int x2, int y2) {
        Footprint box = empty(width, height);
        box.fill(i -> box.x(i) >= x1 && box.x(i) < x2 && box.y(i) >= y1 && box.y(i) < y2);
        return box;
    }

    /** The pixels of a grid so many pixels across and up that a test passes, by each pixel's index, row by row. */
    public static Footprint where(int width, int height, IntPredicate pixel) {
        Footprint where = empty(width, height);
        where.fill(pixel);
        return where;
    }

    /** The pixels a design's tubes cover: each pixel any of whose square their glass touches. */
    public static Footprint of(Design design) {
        Footprint all = empty(design.width() * Limits.PIXELS, design.height() * Limits.PIXELS);
        for (Tube tube : design.tubes()) {
            all.cover(tube);
        }
        return all;
    }

    /** The pixels one tube of a design covers, as {@link #of} finds them. */
    public static Footprint of(Design design, int tube) {
        Footprint one = empty(design.width() * Limits.PIXELS, design.height() * Limits.PIXELS);
        one.cover(design.tubes().get(tube));
        return one;
    }

    // Covers each pixel whose square lies within the tube's glass of a line of its sampled path.
    private void cover(Tube tube) {
        float[] path = TubePath.sample(tube, TOLERANCE);
        float reach = tube.thickness().pixels() / 2 + HALF_DIAGONAL;
        int samples = path.length / 2;
        int lines = tube.closed() && samples > 2 ? samples : samples - 1;
        if (samples == 1) {
            coverLine(new float[] {path[0], path[1], path[0], path[1]}, reach);
        }
        for (int i = 0; i < lines; i++) {
            int j = (i + 1) % samples;
            coverLine(new float[] {path[2 * i], path[2 * i + 1], path[2 * j], path[2 * j + 1]}, reach);
        }
    }

    // Covers each pixel whose middle lies within a reach of a line, from x1, y1 to x2, y2.
    private void coverLine(float[] line, float reach) {
        int left = Math.max(0, (int) Math.floor(Math.min(line[0], line[2]) - reach));
        int right = Math.min(width - 1, (int) Math.ceil(Math.max(line[0], line[2]) + reach));
        int bottom = Math.max(0, (int) Math.floor(Math.min(line[1], line[3]) - reach));
        int top = Math.min(height - 1, (int) Math.ceil(Math.max(line[1], line[3]) + reach));
        int across = right - left + 1;
        for (int k = 0; k < across * (top - bottom + 1); k++) {
            int x = left + k % across;
            int y = bottom + k / across;
            on[y * width + x] |= distance(x + 0.5F, y + 0.5F, line) <= reach;
        }
    }

    /** How far a point lies from a line, from x1, y1 to x2, y2. */
    static float distance(float px, float py, float[] line) {
        float dx = line[2] - line[0];
        float dy = line[3] - line[1];
        float t = along(px, py, line);
        return (float) Math.hypot(px - (line[0] + t * dx), py - (line[1] + t * dy));
    }

    /** How far along a line, from x1, y1 to x2, y2, a point lies nearest it, from 0 to 1. */
    static float along(float px, float py, float[] line) {
        float dx = line[2] - line[0];
        float dy = line[3] - line[1];
        float lengthSquared = dx * dx + dy * dy;
        return lengthSquared == 0 ? 0
            : Math.max(0, Math.min(1, ((px - line[0]) * dx + (py - line[1]) * dy) / lengthSquared));
    }

    // Sets each pixel, by its index, that a test passes.
    private void fill(IntPredicate set) {
        for (int i = 0; i < on.length; i++) {
            on[i] |= set.test(i);
        }
    }

    // A pixel's x and y by its index.
    private int x(int index) {
        return index % width;
    }

    private int y(int index) {
        return index / width;
    }

    /** How many pixels across the grid is. */
    public int width() {
        return width;
    }

    /** How many pixels up the grid is. */
    public int height() {
        return height;
    }

    /** Whether a pixel is in the mask; none off the grid. */
    public boolean has(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height && on[y * width + x];
    }

    /** Whether a pixel is in the mask, by its index, row by row from the lower left. */
    public boolean at(int index) {
        return on[index];
    }

    /** Whether any pixel is. */
    public boolean any() {
        return bounds() != null;
    }

    /** Whether any pixel of a box is, from x1, y1 to before x2, y2. */
    public boolean anyIn(int x1, int y1, int x2, int y2) {
        int left = Math.max(0, x1);
        int bottom = Math.max(0, y1);
        int across = Math.min(width, x2) - left;
        int up = Math.min(height, y2) - bottom;
        for (int k = 0; across > 0 && k < across * up; k++) {
            if (on[(bottom + k / across) * width + left + k % across]) {
                return true;
            }
        }
        return false;
    }

    /** Whether any pixel is in another mask of the same grid too. */
    public boolean meets(Footprint other) {
        for (int i = 0; i < on.length; i++) {
            if (on[i] && other.on[i]) {
                return true;
            }
        }
        return false;
    }

    /** How many pixels are. */
    public int count() {
        int count = 0;
        for (boolean each : on) {
            count += each ? 1 : 0;
        }
        return count;
    }

    /** The smallest box holding every pixel, as left, bottom, right and top, each pixel's own; none for no pixel. */
    @Nullable
    public int[] bounds() {
        int[] box = {width, height, -1, -1};
        for (int i = 0; i < on.length; i++) {
            if (on[i]) {
                box[0] = Math.min(box[0], x(i));
                box[1] = Math.min(box[1], y(i));
                box[2] = Math.max(box[2], x(i));
                box[3] = Math.max(box[3], y(i));
            }
        }
        return box[2] < 0 ? null : box;
    }

    /** These pixels and every pixel within so many of one, by the round distance between their middles. */
    public Footprint grown(float by) {
        Footprint grown = empty(width, height);
        int reach = (int) Math.ceil(by);
        int side = 2 * reach + 1;
        for (int k = 0; k < side * side; k++) {
            int dx = k % side - reach;
            int dy = k / side - reach;
            if (dx * dx + dy * dy <= by * by) {
                grown.fill(i -> has(grown.x(i) - dx, grown.y(i) - dy));
            }
        }
        return grown;
    }

    /**
     * The smallest box holding every pixel in one of these masks of the same grid and not the other, as {@link
     * #bounds} gives it; none where they hold the same.
     */
    @Nullable
    public int[] differing(Footprint other) {
        Footprint differ = empty(width, height);
        differ.fill(i -> on[i] != other.on[i]);
        return differ.bounds();
    }

    /** These pixels turned half round about the grid's upright middle, as a free board's back face has its tubes. */
    public Footprint mirrored() {
        Footprint turned = empty(width, height);
        turned.fill(i -> has(width - 1 - turned.x(i), turned.y(i)));
        return turned;
    }

    /** These pixels and another mask's of the same grid. */
    public Footprint with(Footprint other) {
        Footprint both = empty(width, height);
        both.fill(i -> on[i] || other.on[i]);
        return both;
    }

    /** How many of the grid's blocks hold any pixel. */
    public int blocks() {
        int across = width / Limits.PIXELS;
        int count = 0;
        for (int block = 0; block < across * (height / Limits.PIXELS); block++) {
            int x = block % across * Limits.PIXELS;
            int y = block / across * Limits.PIXELS;
            count += anyIn(x, y, x + Limits.PIXELS, y + Limits.PIXELS) ? 1 : 0;
        }
        return count;
    }
}
