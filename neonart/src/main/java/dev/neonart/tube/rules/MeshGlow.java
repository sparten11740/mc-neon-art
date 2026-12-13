package dev.neonart.tube.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.GlowField.Grid;
import dev.neonart.tube.rules.GlowField.Nearest;
import dev.neonart.tube.rules.TubeMesh.Builder;
import dev.neonart.tube.rules.TubeMesh.Picture;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * A design's glow on the wall or its board, its light summed at points a spacing apart ({@link GlowField#WHOLE}):
 * one grid of them for the tubes lit alike in each color and effect, steady, blinking or pulsing ({@link
 * Effects#uniform}), whose light adds up as one, and one for each other tube, whose light is its own, so a frame
 * lights each as bright as it is. For each grid: how opaque its glow is at each point
 * ({@link GlowField#opacity}), as 0 to 255, how far along its tube the nearest part of it lies there, its tube (the
 * first of them) and its color; and how many cells between points any glow shows in, all grids' together.
 */
record MeshGlow(List<Grid> grids, List<int[]> alphas, List<float[]> shares, int[] tubes, int[] colors,
    boolean[] pictured, int cells) {
    /** A design's glow, summed along its tubes' paths sampled finest, at points a spacing apart. */
    static MeshGlow of(Design design, float spacing) {
        List<Tube> tubes = design.tubes();
        float[][] paths = TubeMesh.paths(design, TubeMesh.TOLERANCES[0],
            tubes.stream().map(tube -> List.<Crossovers.Bend>of()).toList());
        List<List<Integer>> groups = groups(tubes);
        List<Grid> grids = new ArrayList<>();
        List<int[]> alphas = new ArrayList<>();
        List<float[]> shares = new ArrayList<>();
        int cells = 0;
        for (List<Integer> group : groups) {
            Grid grid = gridFor(tubes, paths, group, spacing);
            Nearest nearest = Nearest.of(grid);
            group.forEach(i -> GlowField.WHOLE.add(paths[i], tubes.get(i).closed(),
                tubes.get(i).thickness().pixels() / 2, grid, shares(paths[i], tubes.get(i).closed()), nearest));
            int[] alpha = new int[grid.light().length];
            for (int at = 0; at < alpha.length; at++) {
                alpha[at] = Math.round(0xFF * GlowField.opacity(grid.light()[at]));
            }
            grids.add(grid);
            alphas.add(alpha);
            shares.add(nearest.share());
            cells += (int) IntStream.range(0, (grid.across() - 1) * (grid.up() - 1))
                .filter(cell -> shows(alpha, grid, cell % (grid.across() - 1), cell / (grid.across() - 1)))
                .count();
        }
        boolean[] pictured = new boolean[groups.size()];
        for (int g = 0; g < pictured.length; g++) {
            pictured[g] = Effects.uniform(tubes.get(groups.get(g).getFirst()).effect());
        }
        return new MeshGlow(grids, alphas, shares, groups.stream().mapToInt(List::getFirst).toArray(),
            groups.stream().mapToInt(group -> tubes.get(group.getFirst()).color() & 0xFFFFFF).toArray(), pictured,
            cells);
    }

    // The design's tubes in groups glowing as one: those lit alike in each color and effect with its timing, and
    // each other alone, in the order of their first.
    private static List<List<Integer>> groups(List<Tube> tubes) {
        Map<List<Object>, List<Integer>> alike = new HashMap<>();
        List<List<Integer>> groups = new ArrayList<>();
        for (int i = 0; i < tubes.size(); i++) {
            Tube tube = tubes.get(i);
            List<Integer> group = Effects.uniform(tube.effect()) ? alike.computeIfAbsent(
                List.of(tube.color() & 0xFFFFFF, Animation.of(tube)), key -> new ArrayList<>())
                : new ArrayList<>();
            if (group.isEmpty()) {
                groups.add(group);
            }
            group.add(i);
        }
        return groups;
    }

    // The points a group of tubes' light is summed at: round all their paths, as far as the boldest one's reaches.
    private static Grid gridFor(List<Tube> tubes, float[][] paths, List<Integer> group, float spacing) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        float reach = 0;
        for (int i : group) {
            float[] own = GlowField.box(paths[i]);
            box = new float[] {Math.min(box[0], own[0]), Math.min(box[1], own[1]), Math.max(box[2], own[2]),
                Math.max(box[3], own[3])};
            reach = Math.max(reach, GlowField.WHOLE.reach(tubes.get(i).thickness().pixels() / 2));
        }
        return Grid.around(box, reach, spacing);
    }

    // How far along a path each of its samples lies, as a share of its length, one more than its pieces.
    private static float[] shares(float[] path, boolean closed) {
        float[] along = TubePath.along(path, closed);
        float length = along[along.length - 1];
        for (int i = 0; i < along.length; i++) {
            along[i] = length > 0 ? along[i] / length : 0;
        }
        return along;
    }

    // Whether any glow shows in a grid's cell, from a point across and up to the next both ways.
    private static boolean shows(int[] alpha, Grid grid, int i, int j) {
        int at = j * grid.across() + i;
        return (alpha[at] | alpha[at + 1] | alpha[at + grid.across()] | alpha[at + grid.across() + 1]) != 0;
    }

    /**
     * Draws each grid's cells any glow shows in, on the wall or the board, a quad each: every grid's, or only those
     * of groups drawn as no picture.
     */
    void draw(Builder to, float at, boolean all) {
        for (int g = 0; g < grids.size(); g++) {
            to.tube(tubes[g]);
            if (all || !pictured[g]) {
                drawGrid(to, g, at);
            }
        }
    }

    /** Each group's grid as a picture at a depth, in the groups' order. */
    List<Picture> pictures(float at) {
        List<Picture> pictures = new ArrayList<>();
        for (int g = 0; g < grids.size(); g++) {
            pictures.add(picture(g, at));
        }
        return List.copyOf(pictures);
    }

    /** Whether a group's glow is a picture in the frame's own pass, its tubes lit alike: by its place in the groups. */
    boolean pictured(int g) {
        return pictured[g];
    }

    /** How far along its tube the nearest part of it lies at each point of a group's grid, by its place, as shares. */
    float[] shares(int g) {
        return shares.get(g);
    }

    private Picture picture(int g, float at) {
        Grid grid = grids.get(g);
        int[] alpha = alphas.get(g);
        byte[] bytes = new byte[alpha.length];
        for (int point = 0; point < alpha.length; point++) {
            bytes[point] = (byte) alpha[point];
        }
        return new Picture(tubes[g], colors[g], grid.left(), grid.bottom(), grid.step(), grid.across(), grid.up(),
            bytes, at);
    }

    private void drawGrid(Builder to, int g, float at) {
        Grid grid = grids.get(g);
        for (int j = 0; j + 1 < grid.up(); j++) {
            for (int i = 0; i + 1 < grid.across(); i++) {
                cell(to, g, i, j, at);
            }
        }
    }

    // A grid's cell, from a point across and up to the next both ways, winding counterclockwise seen off the wall,
    // each corner as opaque as its point's glow and as far along its tube as the nearest part to it; none where
    // no glow shows.
    private void cell(Builder to, int g, int i, int j, float at) {
        Grid grid = grids.get(g);
        int[] alpha = alphas.get(g);
        if (!shows(alpha, grid, i, j)) {
            return;
        }
        int a = grid.across();
        int[] points = {j * a + i, j * a + i + 1, (j + 1) * a + i + 1, (j + 1) * a + i};
        float x0 = grid.left() + i * grid.step();
        float y0 = grid.bottom() + j * grid.step();
        float x1 = x0 + grid.step();
        float y1 = y0 + grid.step();
        int[] colors = Arrays.stream(points).map(point -> alpha[point] << 24 | this.colors[g]).toArray();
        float[] along = new float[4];
        for (int corner = 0; corner < 4; corner++) {
            along[corner] = shares.get(g)[points[corner]];
        }
        to.quad(TubeMesh.corners(TubeMesh.block(x0, y0, at), TubeMesh.block(x1, y0, at), TubeMesh.block(x1, y1, at),
            TubeMesh.block(x0, y1, at)), colors, colors, along);
    }
}
