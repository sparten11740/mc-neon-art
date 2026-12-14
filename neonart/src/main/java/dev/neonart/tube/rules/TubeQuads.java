package dev.neonart.tube.rules;

import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeMesh.Builder;
import dev.neonart.tube.rules.TubeMesh.Line;
import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * One tube's quads in its sign's mesh ({@link TubeMesh}), line by line along its sampled path: the front half of its
 * six-sided glass round a bright core, each face shaded by the way it faces, lit and unlit, with joins mitered between
 * lines, and an open tube's ends rounded off where they are not buried in another tube.
 */
final class TubeQuads {
    // How far a join's corners may reach out along its miter, as a share of the radius. Sharp corners are bent round
    // arcs first, so only a turn nearly straight back, or a design sampled at its coarsest, comes past it: the tube
    // narrows there.
    private static final float MOST_MITER = 2F;
    // How far a join's corners reach along it for each pixel of radius past which it is a crease: a turn sharper than
    // a step of a corner bent round an arc ({@link TubePath#ARC_STEP_DEGREES}).
    private static final float CREASE = (float) (1 / Math.cos(Math.toRadians(TubePath.ARC_STEP_DEGREES) / 2)) + 1e-3F;

    private TubeQuads() {
    }

    /**
     * One tube along its path: its glass, its core and its glow, each line by line, and its ends where it is open and
     * not buried in another tube, first and last as given ({@link BuriedEnds}); each corner as far along it as the
     * sample it stands at, as a share of its length.
     */
    static void tube(Tube tube, Line line, boolean[] buried, Builder solid, Builder glass) {
        float[] path = line.path();
        float[] along = line.along();
        float[] axes = line.axes();
        int samples = path.length / 2;
        boolean closed = tube.closed();
        float glassRadius = tube.thickness().pixels() / 2;
        float coreRadius = glassRadius * TubeLook.CORE;
        int color = tube.color() & 0xFFFFFF;
        int core = 0xFF000000 | TubeLook.core(color);
        Looks glassLooks = new Looks((x, y, z) -> TubeLook.lit(color, x, y, z),
            (x, y, z) -> TubeLook.glass(color, x, y, z));
        Looks coreLooks = Looks.alike((x, y, z) -> core);
        float[][] joins = new float[samples][];
        for (int i = 0; i < samples; i++) {
            joins[i] = join(path, i, closed);
        }
        int lines = closed ? samples : samples - 1;
        for (int i = 0; i < lines; i++) {
            int j = (i + 1) % samples;
            float[] span = {along[i], along[i + 1]};
            ring(glass, path, axes, i, j, joins, glassRadius, TubeMesh.GLASS_FACES, glassLooks, span);
            ring(solid, path, axes, i, j, joins, coreRadius, TubeMesh.CORE_FACES, coreLooks, span);
        }
        int[] rounded = closed ? new int[0]
            : IntStream.of(0, samples - 1).filter(i -> !buried[i == 0 ? 0 : 1]).toArray();
        for (int i : rounded) {
            int facing = i == 0 ? -1 : 1;
            glass.at(i == 0 ? 0 : 1);
            solid.at(i == 0 ? 0 : 1);
            end(glass, new Line(path, along, axes), i, joins[i], facing, glassRadius, TubeMesh.GLASS_FACES, glassLooks);
            end(solid, new Line(path, along, axes), i, joins[i], facing, coreRadius, TubeMesh.CORE_FACES, coreLooks);
        }
    }

    /**
     * Where a tube's cross section stands at a sample: its normal in the wall's plane, to the path's left, as x and y,
     * and how far its corners reach along it for each pixel of radius, so the lines either side meet in a miter; and
     * the path's direction there, as x and y. Where the path
     * turns straight back on itself, as a letter drawn in one stroke retraces its bar, the section stands as it does at
     * a turn a hair short of that: across the way in, its corners pinched to the axis, so neither line twists.
     */
    static float[] join(float[] path, int i, boolean closed) {
        int samples = path.length / 2;
        float[] in = i > 0 || closed ? direction(path, Math.floorMod(i - 1, samples), i) : null;
        float[] out = i < samples - 1 || closed ? direction(path, i, (i + 1) % samples) : null;
        float[] back = in == null ? null : new float[] {-in[1], in[0]};
        float[] along = in == null ? out : out == null ? in : unit(in[0] + out[0], in[1] + out[1], back);
        float[] normal = {-along[1], along[0]};
        float[] side = in != null ? in : out;
        float cos = normal[0] * -side[1] + normal[1] * side[0];
        float reach = Math.min(MOST_MITER, 1 / Math.max(cos, 1 / MOST_MITER));
        return new float[] {normal[0], normal[1], reach, along[0], along[1]};
    }

    static float[] direction(float[] path, int from, int to) {
        return unit(path[2 * to] - path[2 * from], path[2 * to + 1] - path[2 * from + 1], new float[] {1, 0});
    }

    // The unit vector along x and y, or a fallback where they are both nothing.
    private static float[] unit(float x, float y, float[] fallback) {
        float length = (float) Math.hypot(x, y);
        return length < 1e-6F ? fallback : new float[] {x / length, y / length};
    }

    /**
     * The faces round the front half of a tube between two samples, from its left side over its front to its right,
     * at a radius, each a quad from one sample's cross section to the next's, each corner shaded as the way it faces
     * has it, each sample as far along the tube as its span has it. At a crease the line's faces keep the way the line
     * itself faces up to its miter, as a straight tube welded there does; round a curve the faces share each join's.
     */
    private static void ring(Builder to, float[] path, float[] axes, int i, int j, float[][] joins, float radius,
        int faces, Looks looks, float[] span) {
        float[][] shading = shading(path, joins, i, j);
        float[] start = shading[0];
        float[] end = shading[1];
        for (int face = 0; face < faces; face++) {
            double from = Math.PI * face / faces;
            double next = Math.PI * (face + 1) / faces;
            float[] a = around(path, i, joins[i], radius, from, axes[i]);
            float[] b = around(path, i, joins[i], radius, next, axes[i]);
            float[] c = around(path, j, joins[j], radius, next, axes[j]);
            float[] d = around(path, j, joins[j], radius, from, axes[j]);
            int[] lit = shades(looks.lit(), start, end, from, next);
            int[] unlit = looks.alike() ? lit : shades(looks.unlit(), start, end, from, next);
            to.quad(TubeMesh.corners(a, b, c, d), lit, unlit, new float[] {span[0], span[0], span[1], span[1]});
        }
    }

    /**
     * The ways a line's faces are shaded as facing at its two ends: each join's, short of a crease, where the line
     * keeps the way it faces itself, as a straight tube welded there does.
     */
    static float[][] shading(float[] path, float[][] joins, int i, int j) {
        float[] along = direction(path, i, j);
        float[] own = {-along[1], along[0]};
        return new float[][] {joins[i][2] > CREASE ? own : joins[i], joins[j][2] > CREASE ? own : joins[j]};
    }

    /**
     * What fine's glass shows, seen from the front, at a cross section facing a way, so far across the tube as a share
     * of its radius, from its left side at 1 to its right at -1: the face there, its color between its corners' as a
     * quad mixes them.
     */
    static int fineGlass(Shade shade, float[] join, double across) {
        double step = Math.PI / TubeMesh.GLASS_FACES;
        double angle = Math.acos(Math.max(-1, Math.min(1, across)));
        double from = step * Math.min(TubeMesh.GLASS_FACES - 1, (int) (angle / step));
        double share = (across - Math.cos(from)) / (Math.cos(from + step) - Math.cos(from));
        return TubeLook.mixed(shaded(shade, join, from), shaded(shade, join, from + step), (float) share);
    }

    // A face's corners' colors round a tube, from one join's cross section at an angle to the next angle, then along
    // to the next join's at those angles back.
    private static int[] shades(Shade shade, float[] join, float[] next, double from, double to) {
        return new int[] {shaded(shade, join, from), shaded(shade, join, to), shaded(shade, next, to),
            shaded(shade, next, from)};
    }

    // A layer's color on a tube's cross section facing a way in the wall's plane, x and y, as a join's normal is, at an
    // angle round its axis, as the way it faces has it.
    static int shaded(Shade shade, float[] join, double angle) {
        float across = (float) Math.cos(angle);
        return shade.at(join[0] * across, join[1] * across, (float) Math.sin(angle));
    }

    /**
     * A point on a tube's cross section at a sample, at a radius in pixels and an angle round its axis, which stands so
     * far off the wall: 0 at its left in the plane of its axis, half a turn at its right, a quarter between at its
     * front; in blocks.
     */
    static float[] around(float[] path, int i, float[] join, float radius, double angle, float axis) {
        float across = (float) Math.cos(angle) * radius * join[2];
        float out = (float) Math.sin(angle) * radius;
        return TubeMesh.block(path[2 * i] + join[0] * across, path[2 * i + 1] + join[1] * across, axis + out);
    }

    /**
     * An open tube's end at a sample of a line, facing a way along it (-1 back past its first sample, 1 on past its
     * last), at a radius: rounded off as a bent tube's sealed end is, and as the designer paints it, the front half of
     * a half ball on the end of its axis, in rings of faces from the last ring of the tube's own over to its tip, each
     * face shaded as the way it faces has it and wound as the tube's own faces are, seen from outside. Past that last
     * ring the ball is only as big as the tube's faces stand off its axis at their middles, so an end near the axis of
     * a tube as thick stays inside that tube's faces, as a flat end did.
     */
    private static void end(Builder to, Line line, int i, float[] join, int facing, float radius, int faces,
        Looks looks) {
        float[] outward = {join[0], join[1], 1, facing * join[3], facing * join[4]};
        float flats = radius * (float) Math.cos(Math.PI / 2 / faces);
        for (int step = 0; step < TubeMesh.END_STEPS; step++) {
            for (int face = 0; face < faces; face++) {
                double[] from = {Math.PI * face / faces, Math.PI / 2 * step / TubeMesh.END_STEPS};
                double[] next = {Math.PI * (face + 1) / faces, Math.PI / 2 * (step + 1) / TubeMesh.END_STEPS};
                double[][] at = facing > 0
                    ? new double[][] {from, {next[0], from[1]}, next, {from[0], next[1]}}
                    : new double[][] {from, {from[0], next[1]}, next, {next[0], from[1]}};
                float[][] points = Arrays.stream(at)
                    .map(angles -> onEnd(line, i, outward, angles[1] == 0 ? radius : flats, angles))
                    .toArray(float[][]::new);
                int[] lit = Arrays.stream(at).mapToInt(angles -> endShade(looks.lit(), outward, angles)).toArray();
                int[] unlit = looks.alike() ? lit
                    : Arrays.stream(at).mapToInt(angles -> endShade(looks.unlit(), outward, angles)).toArray();
                to.quad(TubeMesh.corners(points[0], points[1], points[2], points[3]), lit, unlit);
            }
        }
    }

    // Which way a tube's rounded end faces at angles round its axis, from its left, and over from its last ring toward
    // its tip, its join's normal, x and y, and the way out along it, x and y, given: x right, y up and z out.
    private static float[] endFacing(float[] outward, double[] angles) {
        float across = (float) (Math.cos(angles[0]) * Math.cos(angles[1]));
        float along = (float) Math.sin(angles[1]);
        return new float[] {outward[0] * across + outward[3] * along, outward[1] * across + outward[4] * along,
            (float) (Math.sin(angles[0]) * Math.cos(angles[1]))};
    }

    // A point on a tube's rounded end at angles round and over, at a radius, on a line's sample, in blocks.
    private static float[] onEnd(Line line, int i, float[] outward, float radius, double[] angles) {
        float[] facing = endFacing(outward, angles);
        return TubeMesh.block(line.path()[2 * i] + facing[0] * radius, line.path()[2 * i + 1] + facing[1] * radius,
            line.axes()[i] + facing[2] * radius);
    }

    // A layer's color on a tube's rounded end at angles round and over, as the way it faces has it.
    private static int endShade(Shade shade, float[] outward, double[] angles) {
        float[] facing = endFacing(outward, angles);
        return shade.at(facing[0], facing[1], facing[2]);
    }

    /** A layer's color where its surface faces a way: x right, y up and z out of the sign, as a unit. */
    @FunctionalInterface
    interface Shade {
        int at(float x, float y, float z);
    }

    /** A layer's colors where its surface faces a way, lit and unlit: one shade for both where it looks alike. */
    private record Looks(Shade lit, Shade unlit) {
        static Looks alike(Shade shade) {
            return new Looks(shade, shade);
        }

        boolean alike() {
            return lit == unlit;
        }
    }
}
