package dev.neonart.tube.rules;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleUnaryOperator;
import javax.annotation.Nullable;

/**
 * The light a lit tube casts on what lies behind it, summed over the whole of it, as light adds: each short piece of
 * the tube casts a little all round it, so across a long straight tube the light is its look's glow exactly ({@link
 * TubeLook#glow}), and where two parts of a tube come near, inside a bend, a loop or a letter's bowl, their light adds
 * up evenly, with no seam where they meet. How opaque the glow is there eases off toward a cap where much light adds
 * up ({@link #opacity}). The world's mesh and the designer's pictures both paint it.
 */
public final class GlowField {
    /** A lit tube's whole glow, its tight halo inside its wide one, as a hung sign casts it. */
    public static final GlowField WHOLE = new GlowField(beyond -> TubeLook.glow((float) beyond), TubeLook.GLOW);
    /** Its tight halo alone, as the designer's canvas paints it, so its grid and the points near a tube stay clear. */
    public static final GlowField TIGHT = new GlowField(beyond -> TubeLook.tightGlow((float) beyond),
        TubeLook.TIGHT_GLOW);
    // How far apart a tube's path is sampled as its light is summed, in pixels.
    private static final float STEP = 0.2F;
    // How finely the light a point of a tube casts is tabled, out from it, in pixels.
    private static final float TABLE_STEP = 0.02F;
    // How opaque a glow is where its light adds up to as much, and the most it ever is, from 0 to 1: a tube's own glow
    // stays below the knee but right at its glass, so only where light adds up does it ease off.
    private static final float KNEE = 0.45F;
    private static final float CAP = 0.8F;

    private final DoubleUnaryOperator profile;
    private final float reach;
    private final Map<Float, float[]> kernels = new ConcurrentHashMap<>();

    private GlowField(DoubleUnaryOperator profile, float reach) {
        this.profile = profile;
        this.reach = reach;
    }

    /**
     * Points on a grid, in pixels, x right and y up: so many across from the leftmost, and up from the lowest, a step
     * apart, and the light at each, row by row from the lowest.
     */
    public record Grid(float left, float bottom, float step, int across, int up, float[] light) {
        /** A grid of points a step apart, on the multiples of the step, round a box and as far again as a reach. */
        public static Grid around(float[] box, float reach, float step) {
            float left = step * (float) Math.floor((box[0] - reach) / step);
            float bottom = step * (float) Math.floor((box[1] - reach) / step);
            int across = (int) Math.ceil((box[2] + reach - left) / step) + 1;
            int up = (int) Math.ceil((box[3] + reach - bottom) / step) + 1;
            return new Grid(left, bottom, step, across, up, new float[across * up]);
        }

        /** The light at a place, in pixels, from the points round it; none off the grid. */
        public float at(float x, float y) {
            float i = (x - left) / step;
            float j = (y - bottom) / step;
            int i0 = (int) Math.floor(i);
            int j0 = (int) Math.floor(j);
            if (i0 < 0 || j0 < 0 || i0 + 1 >= across || j0 + 1 >= up) {
                return 0;
            }
            float fi = i - i0;
            float fj = j - j0;
            float lower = light[j0 * across + i0] * (1 - fi) + light[j0 * across + i0 + 1] * fi;
            float upper = light[(j0 + 1) * across + i0] * (1 - fi) + light[(j0 + 1) * across + i0 + 1] * fi;
            return lower * (1 - fj) + upper * fj;
        }
    }

    /** A box round a path, in pixels: its least x and y, then its most. */
    public static float[] box(float[] path) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < path.length; i += 2) {
            box[0] = Math.min(box[0], path[i]);
            box[1] = Math.min(box[1], path[i + 1]);
            box[2] = Math.max(box[2], path[i]);
            box[3] = Math.max(box[3], path[i + 1]);
        }
        return box;
    }

    /** How far out from its axis a tube of a glass's radius casts light, in pixels. */
    public float reach(float glass) {
        return glass + reach;
    }

    /** Adds the light a tube casts, along its path in pixels, of a glass's radius, to a grid's points. */
    public void add(float[] path, boolean closed, float glass, Grid grid) {
        add(path, closed, glass, grid, null, null);
    }

    /**
     * Adds the light a tube casts, along its path in pixels, of a glass's radius, to a grid's points; and, given how
     * far along the tube each of its samples lies (one more than its pieces), notes at each point how far along the
     * tube its nearest part lies, where that is nearer than any part noted there before.
     */
    public void add(float[] path, boolean closed, float glass, Grid grid, @Nullable float[] along,
        @Nullable Nearest nearest) {
        float[] kernel = kernels.computeIfAbsent(glass, this::kernel);
        float most = reach(glass);
        int samples = path.length / 2;
        int pieces = closed ? samples : samples - 1;
        for (int i = 0; i < pieces; i++) {
            int j = (i + 1) % samples;
            float ax = path[2 * i];
            float ay = path[2 * i + 1];
            float dx = path[2 * j] - ax;
            float dy = path[2 * j + 1] - ay;
            float length = (float) Math.hypot(dx, dy);
            int steps = Math.max(1, (int) Math.ceil(length / STEP));
            for (int step = 0; step < steps; step++) {
                float t = (step + 0.5F) / steps;
                float share = along == null ? 0 : along[i] + (along[i + 1] - along[i]) * t;
                cast(grid, kernel, most, ax + dx * t, ay + dy * t, length / steps, nearest, share);
            }
        }
    }

    /**
     * At each point of a grid, how near the nearest part of a tube noted there lies, in pixels squared, and how far
     * along it that lies, as a share of its length.
     */
    public record Nearest(float[] distance, float[] share) {
        /** Nothing noted yet at any of a grid's points. */
        public static Nearest of(Grid grid) {
            float[] distance = new float[grid.light().length];
            Arrays.fill(distance, Float.MAX_VALUE);
            return new Nearest(distance, new float[distance.length]);
        }
    }

    // Adds the light a short piece of a tube, of a length, casts round its middle, to the grid's points it reaches.
    private static void cast(Grid grid, float[] kernel, float most, float x, float y, float length,
        @Nullable Nearest nearest, float share) {
        int i0 = Math.max(0, (int) Math.ceil((x - most - grid.left()) / grid.step()));
        int i1 = Math.min(grid.across() - 1, (int) Math.floor((x + most - grid.left()) / grid.step()));
        int j0 = Math.max(0, (int) Math.ceil((y - most - grid.bottom()) / grid.step()));
        int j1 = Math.min(grid.up() - 1, (int) Math.floor((y + most - grid.bottom()) / grid.step()));
        for (int j = j0; j <= j1; j++) {
            castRow(grid, kernel, j, i0, i1, x, y, length, nearest, share);
        }
    }

    // Adds the light a short piece of a tube casts to one row of a grid's points, from one across to another.
    private static void castRow(Grid grid, float[] kernel, int j, int i0, int i1, float x, float y, float length,
        @Nullable Nearest nearest, float share) {
        float[] light = grid.light();
        float oy = grid.bottom() + j * grid.step() - y;
        for (int i = i0; i <= i1; i++) {
            float ox = grid.left() + i * grid.step() - x;
            float squared = ox * ox + oy * oy;
            int at = j * grid.across() + i;
            light[at] += length * tabled(kernel, (float) Math.sqrt(squared));
            if (nearest != null && squared < nearest.distance()[at]) {
                nearest.distance()[at] = squared;
                nearest.share()[at] = share;
            }
        }
    }

    // The light a point of a tube casts at a distance from it, for each pixel of the tube's length, from its table.
    private static float tabled(float[] kernel, float distance) {
        float at = distance / TABLE_STEP;
        int i = (int) at;
        return i + 1 >= kernel.length ? 0 : kernel[i] + (kernel[i + 1] - kernel[i]) * (at - i);
    }

    /**
     * The light a point of a tube of a glass's radius casts out from it, tabled every {@link #TABLE_STEP} pixels: so
     * much that summed along a straight tube it gives the profile at every distance from its glass (the inverse Abel
     * transform of the profile, from the glass's edge out). The profile's last step to nothing at its reach is left
     * out, so the light fades to nothing there rather than stepping down.
     */
    private float[] kernel(float glass) {
        float most = reach(glass);
        float[] table = new float[(int) Math.ceil(most / TABLE_STEP) + 2];
        for (int i = 0; i < table.length - 1; i++) {
            double from = i * TABLE_STEP;
            double sum = 0;
            for (double u = TABLE_STEP / 2; u < most; u += TABLE_STEP) {
                double r = Math.hypot(from, u);
                sum += slope(r - glass) / r * TABLE_STEP;
            }
            table[i] = (float) (-sum / Math.PI);
        }
        return table;
    }

    // How steeply the profile falls at a distance beyond the glass, for each pixel out: none under the glass, nor at or
    // past its reach.
    private double slope(double beyond) {
        double h = 1e-3;
        if (beyond <= 0 || beyond >= reach - h) {
            return 0;
        }
        return beyond < h ? (profile.applyAsDouble(beyond + h) - profile.applyAsDouble(beyond)) / h
            : (profile.applyAsDouble(beyond + h) - profile.applyAsDouble(beyond - h)) / (2 * h);
    }

    /**
     * How opaque a glow is where its light adds up to so much, from 0 to 1: as much up to {@link #KNEE}, then easing
     * off toward {@link #CAP}, so where much light adds up, inside a tight bend, the glow brightens without going
     * solid.
     */
    public static float opacity(float light) {
        return light <= KNEE ? Math.max(0, light)
            : KNEE + (CAP - KNEE) * (1 - (float) Math.exp(-(light - KNEE) / (CAP - KNEE)));
    }
}
