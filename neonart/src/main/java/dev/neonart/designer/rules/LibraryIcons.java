package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The library panel's pictures: every design kept painted by {@link Raster} as the designer shows it, made smaller by
 * its larger side in blocks so it fits a square of {@link #SIDE} at its own proportions, each texel the mean of those
 * it stands for, and centered, the rest of its square left clear; laid side by side, {@link #ACROSS} to a row, as one
 * picture for one texture. Each design's square is kept once painted, the {@link #KEPT} painted or shown latest, so a
 * library shown again, or a tab turned back to, paints none of them twice: a crowded design takes long to paint.
 */
public final class LibraryIcons implements Picture {
    /** A design's square's side, in texels: one block's, as the designer paints it. */
    public static final int SIDE = Limits.PIXELS * Raster.SCALE;
    /** The squares to a row. */
    public static final int ACROSS = 4;
    /** How many designs' squares are kept, the least lately painted or shown let go first: 4 MiB of them. */
    public static final int KEPT = 256;
    // The squares kept, by design, the least lately painted or shown first; and how many have been painted.
    private static final Map<Design, int[]> SQUARES = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Design, int[]> eldest) {
            return size() > KEPT;
        }
    });
    private static int paintedSoFar;
    private final int rows;
    private final int[] pixels;

    private LibraryIcons(List<Design> designs) {
        rows = Math.max(1, (designs.size() + ACROSS - 1) / ACROSS);
        pixels = new int[ACROSS * SIDE * rows * SIDE];
        for (int index = 0; index < designs.size(); index++) {
            paint(designs.get(index), index);
        }
    }

    /** The pictures of designs, in order. */
    public static LibraryIcons of(List<Design> designs) {
        return new LibraryIcons(designs);
    }

    /** The left of a design's square, in texels, by its place among them. */
    public static int u(int index) {
        return index % ACROSS * SIDE;
    }

    /** The top of a design's square, in texels, by its place among them. */
    public static int v(int index) {
        return index / ACROSS * SIDE;
    }

    /**
     * The texels a design of so many blocks across and up is painted in, by its place among them: made smaller by its
     * larger side in blocks, centered in its square.
     */
    public static DesignerLayout.Box painted(int index, int blocksAcross, int blocksUp) {
        int by = Math.max(1, Math.max(blocksAcross, blocksUp));
        int across = blocksAcross * SIDE / by;
        int up = blocksUp * SIDE / by;
        return new DesignerLayout.Box(u(index) + (SIDE - across) / 2, v(index) + (SIDE - up) / 2, across, up);
    }

    /** How many designs' squares have been painted since the client started, those kept and shown again once. */
    static int paintedSoFar() {
        return paintedSoFar;
    }

    // A design's square put in its place among them, painted where none is kept.
    private void paint(Design design, int index) {
        int[] square = SQUARES.computeIfAbsent(design, LibraryIcons::square);
        for (int y = 0; y < SIDE; y++) {
            System.arraycopy(square, y * SIDE, pixels, (v(index) + y) * width() + u(index), SIDE);
        }
    }

    // A design painted smaller into a square of its own: by its larger side in blocks, centered.
    private static int[] square(Design design) {
        paintedSoFar++;
        Raster raster = Raster.of(design);
        int by = Math.max(design.width(), design.height());
        DesignerLayout.Box box = painted(0, design.width(), design.height());
        int[] square = new int[SIDE * SIDE];
        for (int y = 0; y < box.height(); y++) {
            for (int x = 0; x < box.width(); x++) {
                square[(box.y() + y) * SIDE + box.x() + x] = mean(raster, x * by, y * by, by);
            }
        }
        return square;
    }

    // The mean of a square of a raster's texels, from its top left, so many a side, each of A, R, G and B alike.
    private static int mean(Raster raster, int x0, int y0, int side) {
        long[] sums = new long[4];
        int[] source = raster.pixels();
        for (int y = y0; y < y0 + side; y++) {
            for (int x = x0; x < x0 + side; x++) {
                add(sums, source[y * raster.width() + x]);
            }
        }
        int count = side * side;
        return (int) (sums[0] / count) << 24 | (int) (sums[1] / count) << 16 | (int) (sums[2] / count) << 8
            | (int) (sums[3] / count);
    }

    // A texel's channels added to the sums, A first.
    private static void add(long[] sums, int argb) {
        for (int channel = 0; channel < 4; channel++) {
            sums[channel] += (argb >>> (24 - 8 * channel)) & 0xFF;
        }
    }

    @Override
    public int width() {
        return ACROSS * SIDE;
    }

    @Override
    public int height() {
        return rows * SIDE;
    }

    @Override
    public int[] pixels() {
        return pixels;
    }
}
