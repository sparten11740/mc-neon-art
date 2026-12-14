package dev.neonart.tube.rules;

import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeMesh.Builder;
import dev.neonart.tube.rules.TubeMesh.Detail;
import dev.neonart.tube.rules.TubeMesh.Line;
import dev.neonart.tube.rules.TubeQuads.Shade;

/**
 * One tube's quads drawn plainer for a sign showing small ({@link Detail}), line by line along its sampled path as
 * {@link TubeQuads} draws it fine: each line one flat band as wide as the glass, at the glass's front, its color at
 * each end the mean of what fine shows across the tube seen from the front, lit and unlit: the glass over the core in
 * its middle and over the tube's glow at its rims, so a sign keeps its tone as it turns plainer. An open tube's free
 * ends are cut flat a radius past its ends, as far as fine's rounded ends reach, so a dot stays.
 */
final class PlainQuads {
    // How many points evenly across a tube a band's color is the mean of: its middle, the core's share of its width,
    // takes 8 of them.
    private static final int ACROSS = 20;

    private PlainQuads() {
    }

    /** One tube along its path, drawn plainer, its free ends as given ({@link BuriedEnds}), into the solid layer. */
    static void tube(Tube tube, Line line, boolean[] buried, Builder solid) {
        boolean closed = tube.closed();
        float radius = tube.thickness().pixels() / 2;
        float[] path = closed ? line.path() : extended(line.path(), buried, radius);
        float[] along = line.along();
        float[] front = lifted(line.axes(), radius);
        int samples = path.length / 2;
        float[][] joins = new float[samples][];
        for (int i = 0; i < samples; i++) {
            joins[i] = TubeQuads.join(path, i, closed);
        }
        int lines = closed ? samples : samples - 1;
        for (int i = 0; i < lines; i++) {
            int j = (i + 1) % samples;
            float[][] shading = TubeQuads.shading(path, joins, i, j);
            int[][] colors = {colors(tube.color(), shading[0]), colors(tube.color(), shading[1])};
            band(solid, new Line(path, new float[] {along[i], along[i + 1]}, front), new int[] {i, j}, joins, radius,
                colors);
        }
    }

    // One flat band across a line of a tube from one sample to the next, at a radius, each end's corners in its
    // color, lit and unlit; each corner as far along the tube as its span has it.
    private static void band(Builder to, Line line, int[] ends, float[][] joins, float radius, int[][] colors) {
        int i = ends[0];
        int j = ends[1];
        float[] path = line.path();
        float[] axes = line.axes();
        float[] a = TubeQuads.around(path, i, joins[i], radius, 0, axes[i]);
        float[] b = TubeQuads.around(path, i, joins[i], radius, Math.PI, axes[i]);
        float[] c = TubeQuads.around(path, j, joins[j], radius, Math.PI, axes[j]);
        float[] d = TubeQuads.around(path, j, joins[j], radius, 0, axes[j]);
        int[] lit = {colors[0][0], colors[0][0], colors[1][0], colors[1][0]};
        int[] unlit = {colors[0][1], colors[0][1], colors[1][1], colors[1][1]};
        float[] span = line.along();
        to.quad(TubeMesh.corners(a, b, c, d), lit, unlit, new float[] {span[0], span[0], span[1], span[1]});
    }

    // A band's lit and unlit colors at a cross section facing a way: behind the rims, lit, the tube's glow in its
    // color; unlit, the board's dark, for want of the wall's.
    private static int[] colors(int color, float[] join) {
        int rgb = color & 0xFFFFFF;
        int core = 0xFF000000 | TubeLook.core(rgb);
        return new int[] {mean((x, y, z) -> TubeLook.lit(rgb, x, y, z), join, core, 0xFF000000 | rgb),
            mean((x, y, z) -> TubeLook.glass(rgb, x, y, z), join, core, TubeLook.BOARD_COLOR)};
    }

    // The mean of what fine's glass shows at evenly spaced points across the tube, over its core in the middle and
    // over what lies behind its rims.
    private static int mean(Shade glass, float[] join, int core, int rims) {
        int[] seen = new int[ACROSS];
        for (int k = 0; k < ACROSS; k++) {
            double across = -1 + (2 * k + 1.0) / ACROSS;
            int shown = TubeQuads.fineGlass(glass, join, across);
            seen[k] = TubeLook.over(shown, Math.abs(across) <= TubeLook.CORE ? core : rims);
        }
        return TubeLook.mean(seen, ACROSS);
    }

    // A path with its free ends moved out a radius on along it, as far as fine's rounded ends reach.
    private static float[] extended(float[] path, boolean[] buried, float radius) {
        float[] out = path.clone();
        int last = path.length / 2 - 1;
        if (last > 0 && !buried[0]) {
            push(out, 0, 1, radius);
        }
        if (last > 0 && !buried[1]) {
            push(out, last, last - 1, radius);
        }
        return out;
    }

    // Moves a sample of a path so far on, away from another.
    private static void push(float[] path, int sample, int from, float by) {
        float[] way = TubeQuads.direction(path, from, sample);
        path[2 * sample] += way[0] * by;
        path[2 * sample + 1] += way[1] * by;
    }

    // Each sample's axis so far further off the wall, in pixels: the glass's front.
    private static float[] lifted(float[] axes, float by) {
        float[] lifted = axes.clone();
        for (int i = 0; i < lifted.length; i++) {
            lifted[i] += by;
        }
        return lifted;
    }
}
