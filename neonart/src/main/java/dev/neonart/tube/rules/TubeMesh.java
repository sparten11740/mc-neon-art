package dev.neonart.tube.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.Crossings.Crossing;
import dev.neonart.tube.rules.GlowField.Grid;
import dev.neonart.tube.rules.GlowField.Nearest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The quads a design is drawn as, in its sign's own space, in blocks: x to the right and y up from the design's lower
 * left corner as seen from the front, z out from the wall. Each tube runs along its sampled path ({@link TubePath})
 * as the front half of a six-sided glass tube round a bright core, both standing off the wall, its light glowing on the
 * wall round it, summed over the whole tube ({@link GlowField}) on a grid of points a pixel apart; an open tube's ends
 * are rounded off, its glass's over its core's. Where the design has a board, it stands behind the tubes, a dark slab
 * over the whole grid. Built once a design, and sampled as finely as keeps it within its budget ({@link #budget}).
 * Each quad knows its tube, and each corner how far along it it lies, so a frame can draw each tube as bright as its
 * effect has it then ({@link dev.neonart.effects.rules.Brightness}) without building it again.
 *
 * <p>Each quad's corners wind counterclockwise seen from the side it faces, which is the side drawn.
 */
public final class TubeMesh {
    /**
     * The most quads a design's tubes are drawn with for each of its blocks, its glow besides, so a single block cannot
     * cost what a 6×4 does: what eight bold curls crowding one block were drawn with while their glow still shared
     * their budget. A cap for designs past what anyone draws, not a mark of quality: no template comes near it.
     */
    public static final int QUADS_PER_BLOCK = 558;
    /**
     * The most quads any design's tubes are drawn with, its glow besides: what the fullest sign, 64 bold tubes over 24
     * blocks, drew its tubes with while its glow still shared their budget, which still draws it as it was: sampled
     * at the coarsest, bent at its first 64 crossings.
     */
    public static final int MOST_TUBE_QUADS = 8_529;
    /** How far the board's face stands off the wall, in pixels. */
    public static final float BOARD = 0.5F;
    /** How far a tube's axis stands off the wall, in pixels: a bold tube's back at the board's face. */
    public static final float AXIS = 1.5F;
    /**
     * The most crossings a design's tubes bend at, the first found; past them, or past its budget, the rest are drawn
     * through each other, flat.
     */
    public static final int MOST_CROSSOVERS = 64;
    /**
     * How far past its grid a design's quads may reach, in blocks: the boldest tube's glow, from a tube along the
     * grid's edge.
     */
    public static final float REACH = (TubeLook.GLOW + Thickness.BOLD.pixels() / 2) / Limits.PIXELS;
    /** The tube a quad of the board is of: none. */
    public static final int NO_TUBE = -1;
    // How far round a design its glow's cells reach, in whole pixels: as far as the boldest tube's glow.
    private static final int GLOW_MARGIN = (int) Math.ceil(REACH * Limits.PIXELS);
    // How far the glow lies in front of what it lies on, in pixels, so neither flickers through the other.
    private static final float LIFT = 0.1F;
    // How far a join's corners may reach out along its miter, as a share of the radius. Sharp corners are bent round
    // arcs first, so only a turn nearly straight back, or a design sampled at its coarsest, comes past it: the tube
    // narrows there.
    private static final float MOST_MITER = 2F;
    // How far a join's corners reach along it for each pixel of radius past which it is a crease: a turn sharper than
    // a step of a corner bent round an arc ({@link TubePath#ARC_STEP_DEGREES}).
    private static final float CREASE = (float) (1 / Math.cos(Math.toRadians(TubePath.ARC_STEP_DEGREES) / 2)) + 1e-3F;
    // How finely a path is sampled, in pixels, finest first; the last leaves each piece one line.
    private static final double[] TOLERANCES = {0.1, 0.2, 0.4, 0.8, 1.6, Double.MAX_VALUE};
    // The longest line of a tube whose light varies along it, chase's or write-on's, in pixels, short of the coarsest
    // sampling: a quarter of chase's band spacing. A frame lights a quad's corners alone, so a longer straight line
    // would light whole between its ends rather than let a band or write-on's front run along it.
    private static final float ALONG_STEP = Effects.CHASE_SPACING / 4;
    // The glass's faces round the front half of the tube, and the core's.
    private static final int GLASS_FACES = 3;
    private static final int CORE_FACES = 2;
    // How far apart the points the glow's light is summed at lie, in pixels, finest first: a pixel keeps its tight halo
    // smooth, where two pixels already show it in steps. A design that does not fit its budget at a spacing is sampled
    // coarser, short of the coarsest, before its glow is spaced wider.
    private static final float[] SPACINGS = {1, 2, 4};
    // How many steps an open tube's rounded end takes from the last ring of its faces over to its tip, a quarter turn;
    // and the quads its glass and its core take there, a ring of faces at each step.
    private static final int END_STEPS = 2;
    private static final int CAP_QUADS = (GLASS_FACES + CORE_FACES) * END_STEPS;

    /** What a quad is drawn as: the board, lit as any surface; a core, solid; or see-through over what is behind it. */
    public enum Layer {
        /** Opaque, lit by the world as any surface is, a light renderer's light too: the board behind the tubes. */
        BOARD,
        /** Opaque, at full brightness: each tube's core. */
        SOLID,
        /** See-through, at full brightness: each tube's glass, over its core. */
        GLASS,
        /**
         * See-through, at full brightness, on the wall or the board: each tube's glow, as cells. The frame's own pass
         * draws only those of the tubes whose glow is no picture ({@link #glowCells}), the rest as {@link #pictures};
         * a light renderer's light, which takes no textures, gets them all.
         */
        GLOW
    }

    /**
     * The quads of one layer: each one's four corners in turn, x, y and z each, and each corner's color as ARGB, lit
     * and unlit ({@link TubeLook#mixed}), one array for both where the layer looks alike either way; the tube each quad
     * is of, by its place among the design's tubes ({@link #NO_TUBE} for the board's); and how far along that tube
     * each corner lies, as a share of its length from its start, 0 to 1 (0 on the board).
     */
    public record Quads(float[] corners, int[] colors, int[] unlit, int[] tubes, float[] along) {
        /** How many quads there are. */
        public int count() {
            return colors.length / 4;
        }
    }

    /**
     * The glow of a group of tubes lit alike ({@link Effects#uniform}) in one color as one picture: its grid's points a
     * step apart from its lower left, in pixels, so many across and up, each point's alpha a byte, first row lowest;
     * on the wall or the board at a depth off the wall, in pixels; in its color, as bright as its first tube is. Drawn
     * as one quad from its first point to its last, its alpha smoothed between points as a cell of the grid smooths it.
     */
    public record Picture(int tube, int color, float left, float bottom, float step, int across, int up, byte[] alpha,
        float at) {
        /** How opaque a point of the grid is, 0 to 255, by how far across and up it lies. */
        public int alphaAt(int i, int j) {
            return alpha[j * across + i] & 0xFF;
        }
    }

    private final Quads board;
    private final Quads solid;
    private final Quads glass;
    private final Quads glow;
    private final Quads glowCells;
    private final List<Picture> pictures;
    private final List<Animation> animations;
    private final float[] lengths;
    private final boolean steady;

    private TubeMesh(Quads[] layers, Quads glowCells, List<Picture> pictures, List<Animation> animations,
        float[] lengths) {
        this.board = layers[0];
        this.solid = layers[1];
        this.glass = layers[2];
        this.glow = layers[3];
        this.glowCells = glowCells;
        this.pictures = pictures;
        this.animations = animations;
        this.lengths = lengths;
        this.steady = animations.stream().allMatch(animation -> animation.effect() == Effect.STEADY);
    }

    /**
     * The quads a design is drawn as, sampled as finely as keeps them within its budget, or at the coarsest, each piece
     * of its tubes one line, where even that passes it.
     */
    public static TubeMesh of(Design design) {
        return of(design, budget(design));
    }

    /** The quads a design is drawn as within a budget of so many quads, sampled as {@link #of(Design)} samples. */
    public static TubeMesh of(Design design, int budget) {
        float glowAt = (design.backing() == Backing.BOARD ? BOARD : 0) + LIFT;
        List<Crossing> crossings = Crossings.withoutClashes(design).crossings();
        int kept = Math.min(crossings.size(), MOST_CROSSOVERS);
        List<List<Crossovers.Bend>> bends = Crossovers.of(design, crossings.subList(0, kept), glowAt);
        Glow[] glows = new Glow[SPACINGS.length];
        Fit fit = fitted(design, budget, bends, glows);
        while (kept > 0 && !fit.within(design, budget)) {
            kept /= 2;
            bends = Crossovers.of(design, crossings.subList(0, kept), glowAt);
            fit = fitted(design, budget, bends, glows);
        }
        float[][] paths = fit.paths();
        Builder board = new Builder();
        Builder solid = new Builder();
        Builder glass = new Builder();
        Builder glow = new Builder();
        Builder glowCells = new Builder();
        if (design.backing() == Backing.BOARD) {
            board(board, design.width(), design.height());
        }
        float[] lengths = new float[paths.length];
        boolean[][] buried = BuriedEnds.of(design.tubes(), paths);
        for (int i = 0; i < paths.length; i++) {
            float[] along = TubePath.along(paths[i], design.tubes().get(i).closed());
            lengths[i] = along[along.length - 1];
            for (int sample = 0; sample < along.length; sample++) {
                along[sample] /= lengths[i];
            }
            solid.tube(i);
            glass.tube(i);
            float[] axes = Crossovers.depths(paths[i], design.tubes().get(i).closed(), bends.get(i));
            for (int sample = 0; sample < axes.length; sample++) {
                axes[sample] += AXIS;
            }
            tube(design.tubes().get(i), new Line(paths[i], along, axes), buried[i], solid, glass);
        }
        fit.glow().draw(glow, glowAt, true);
        List<Picture> pictures = fit.glow().pictures(glowAt);
        Quads glowQuads = glow.build(design);
        // Where no tube's glow is a picture its cells are all drawn as quads: the glow itself, held once.
        if (!pictures.isEmpty()) {
            fit.glow().draw(glowCells, glowAt, false);
        }
        return new TubeMesh(new Quads[] {board.build(design), solid.build(design), glass.build(design), glowQuads},
            pictures.isEmpty() ? glowQuads : glowCells.build(design), pictures,
            design.tubes().stream().map(Animation::of).toList(), lengths);
    }

    /**
     * The most quads a design is drawn with: its tubes' allowance ({@link #tubeAllowance}); for its glow a cell for
     * each pixel of it and round it as far as its glow reaches, so its glow is summed a pixel apart over the whole sign
     * once; and its board's.
     */
    public static int budget(Design design) {
        int glow = (design.pixelsAcross() + 2 * GLOW_MARGIN) * (design.pixelsUp() + 2 * GLOW_MARGIN);
        return tubeAllowance(design) + glow + boardQuads(design);
    }

    /**
     * The most quads a design's tubes are drawn with, cores and glass, whatever budget it is drawn within:
     * {@value #QUADS_PER_BLOCK} for each of its blocks and no more than {@value #MOST_TUBE_QUADS}, never more where
     * its glow takes less than its share.
     */
    public static int tubeAllowance(Design design) {
        return Math.min(MOST_TUBE_QUADS, QUADS_PER_BLOCK * design.width() * design.height());
    }

    // The quads of a design's board, where it has one.
    private static int boardQuads(Design design) {
        return design.backing() == Backing.BOARD ? boardQuads(design.width(), design.height()) : 0;
    }

    /** The bytes its quads take as held: their arrays' contents. */
    public long bytes() {
        long pictured = pictures.stream().mapToLong(picture -> picture.alpha().length).sum();
        return bytes(board) + bytes(solid) + bytes(glass) + bytes(glow) + (glowCells == glow ? 0 : bytes(glowCells))
            + pictured
            + Float.BYTES * (long) lengths.length;
    }

    private static long bytes(Quads quads) {
        return Float.BYTES * (long) (quads.corners().length + quads.along().length)
            + Integer.BYTES * (long) (quads.colors().length + quads.tubes().length
            + (quads.unlit() == quads.colors() ? 0 : quads.unlit().length));
    }

    /** The quads drawn as a layer. */
    public Quads layer(Layer layer) {
        return switch (layer) {
            case BOARD -> board;
            case SOLID -> solid;
            case GLASS -> glass;
            case GLOW -> glow;
        };
    }

    /** The glow's cells the frame's own pass draws as quads: those of the tubes whose glow is no picture. */
    public Quads glowCells() {
        return glowCells;
    }

    /** The glow of each group of tubes lit alike in one color, as a picture, in the design's order of their first. */
    public List<Picture> pictures() {
        return pictures;
    }

    /** Each tube's effect with its timing, in the design's order. */
    public List<Animation> animations() {
        return animations;
    }

    /** Each tube's length along its path as drawn, in pixels, in the design's order. */
    public float[] lengths() {
        return lengths.clone();
    }

    /** Whether every tube is steady, so every frame draws it as built. */
    public boolean steady() {
        return steady;
    }

    /** How many quads it is drawn with, in every layer together. */
    public int quads() {
        return board.count() + solid.count() + glass.count() + glow.count();
    }

    /** Each tube's path as sampled, the design's glow, and the quads its tubes are drawn with along those paths. */
    private record Fit(float[][] paths, Glow glow, int tubeQuads) {
        // Tubes along paths with a glow: their cores and glass, and a rounded end where an end is free, as drawn.
        static Fit of(Design design, float[][] paths, Glow glow) {
            boolean[][] buried = BuriedEnds.of(design.tubes(), paths);
            int quads = 0;
            for (int i = 0; i < paths.length; i++) {
                boolean closed = design.tubes().get(i).closed();
                int samples = paths[i].length / 2;
                int free = closed ? 0 : (buried[i][0] ? 0 : 1) + (buried[i][1] ? 0 : 1);
                quads += (closed ? samples : samples - 1) * (GLASS_FACES + CORE_FACES) + free * CAP_QUADS;
            }
            return new Fit(paths, glow, quads);
        }

        // Whether it is drawn within a budget, its board and glow with its tubes, its tubes within their allowance.
        boolean within(Design design, int budget) {
            return tubeQuads <= tubeAllowance(design) && boardQuads(design) + tubeQuads + glow.cells() <= budget;
        }
    }

    /**
     * Each tube's path, sampled as finely as keeps the design within a budget with its glow's points as close as they
     * may be: at each spacing ({@link #SPACINGS}) tried finest sampling first, short of the coarsest, which only the
     * widest tries; at the widest and coarsest, where none fits. Each spacing's glow is summed once, when first tried.
     */
    private static Fit fitted(Design design, int budget, List<List<Crossovers.Bend>> bends, Glow[] glows) {
        Fit fit = null;
        for (int spacing = 0; spacing < SPACINGS.length && (fit == null || !fit.within(design, budget)); spacing++) {
            if (glows[spacing] == null) {
                glows[spacing] = Glow.of(design, SPACINGS[spacing]);
            }
            fit = sampled(design, budget, bends, glows[spacing], spacing == SPACINGS.length - 1);
        }
        return fit;
    }

    // Each tube's path sampled as finely as keeps the design within a budget with a glow, short of the coarsest unless
    // asked or the tubes pass their own allowance finer, which no coarser glow helps; the last tried, where none does.
    private static Fit sampled(Design design, int budget, List<List<Crossovers.Bend>> bends, Glow glow,
        boolean coarsest) {
        Fit fit = null;
        for (int i = 0; i < TOLERANCES.length && (fit == null || !fit.within(design, budget)); i++) {
            if (TOLERANCES[i] < Double.MAX_VALUE || coarsest || fit.tubeQuads() > tubeAllowance(design)) {
                fit = Fit.of(design, paths(design, TOLERANCES[i], bends), glow);
            }
        }
        return fit;
    }

    /**
     * A design's glow on the wall or its board, its light summed at points a spacing apart ({@link GlowField#WHOLE}):
     * one grid of them for the tubes lit alike in each color and effect, steady, blinking or pulsing ({@link
     * Effects#uniform}), whose light adds up as one, and one for each other tube, whose light is its own, so a frame
     * lights each as bright as it is. For each grid: how opaque its glow is at each point
     * ({@link GlowField#opacity}), as 0 to 255, how far along its tube the nearest part of it lies there, its tube (the
     * first of them) and its color; and how many cells between points any glow shows in, all grids' together.
     */
    private record Glow(List<Grid> grids, List<int[]> alphas, List<float[]> shares, int[] tubes, int[] colors,
        boolean[] pictured, int cells) {
        // A design's glow, summed along its tubes' paths sampled finest, at points a spacing apart.
        static Glow of(Design design, float spacing) {
            List<Tube> tubes = design.tubes();
            float[][] paths = paths(design, TOLERANCES[0], tubes.stream().map(tube -> List.<Crossovers.Bend>of())
                .toList());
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
            return new Glow(grids, alphas, shares, groups.stream().mapToInt(List::getFirst).toArray(),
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

        // Draws each grid's cells any glow shows in, on the wall or the board, a quad each: every grid's, or only those
        // of groups drawn as no picture.
        void draw(Builder to, float at, boolean all) {
            for (int g = 0; g < grids.size(); g++) {
                to.tube(tubes[g]);
                if (all || !pictured[g]) {
                    drawGrid(to, g, at);
                }
            }
        }

        // Each group lit alike's grid as a picture at a depth, in the groups' order.
        List<Picture> pictures(float at) {
            List<Picture> pictures = new ArrayList<>();
            for (int g = 0; g < grids.size(); g++) {
                if (pictured[g]) {
                    pictures.add(picture(g, at));
                }
            }
            return List.copyOf(pictures);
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
            to.quad(corners(block(x0, y0, at), block(x1, y0, at), block(x1, y1, at), block(x0, y1, at)), colors,
                colors, along);
        }
    }

    /**
     * Each tube's path, sampled to a tolerance and held to the grid, short of the coarsest sampling its sharp corners
     * bent round arcs of its radius and its long lines cut where its light varies along it, with samples put in where
     * it bends at a crossing.
     */
    private static float[][] paths(Design design, double tolerance, List<List<Crossovers.Bend>> bends) {
        float[][] paths = new float[design.tubes().size()][];
        for (int tube = 0; tube < paths.length; tube++) {
            Tube each = design.tubes().get(tube);
            float[] held = heldToGrid(TubePath.sample(each, tolerance), each.closed(), design.pixelsAcross(),
                design.pixelsUp());
            if (tolerance < Double.MAX_VALUE) {
                held = TubePath.rounded(held, each.closed(), each.thickness().pixels() / 2);
            }
            if (Effects.alongTube(each.effect()) && tolerance < Double.MAX_VALUE) {
                held = TubePath.cut(held, each.closed(), ALONG_STEP);
            }
            paths[tube] = Crossovers.withBends(held, each.closed(), bends.get(tube));
        }
        return paths;
    }

    /**
     * A tube's path as drawn: its samples, x and y in turn, how far along the tube each lies as a share of its length,
     * and how far its axis stands off the wall at each, in pixels.
     */
    private record Line(float[] path, float[] along, float[] axes) {
    }

    /**
     * A path held to a grid so many pixels across and up: a smooth curve through points at its edge bulges past it,
     * which would draw the tube off its sign. Samples a curve swinging out past a corner both ways would hold onto one
     * point are one, and a closed path's last where it is held onto its first, so no line has no length, which would
     * turn the glass there any way at all. Its points lie on the grid, so at least two samples are left.
     */
    static float[] heldToGrid(float[] path, boolean closed, float across, float up) {
        float[] held = new float[path.length];
        int size = 0;
        for (int i = 0; i < path.length; i += 2) {
            float x = Math.max(0, Math.min(across, path[i]));
            float y = Math.max(0, Math.min(up, path[i + 1]));
            if (size == 0 || x != held[size - 2] || y != held[size - 1]) {
                held[size++] = x;
                held[size++] = y;
            }
        }
        if (closed && size > 4 && held[0] == held[size - 2] && held[1] == held[size - 1]) {
            size -= 2;
        }
        return Arrays.copyOf(held, size);
    }

    // How many quads a board of a size is: its face's cells and its edges' lengths, a quad each.
    private static int boardQuads(int width, int height) {
        return width * height + 2 * (width + height);
    }

    // A dark slab over the whole grid: its face, and its bottom, top, left and right edges, a quad for each cell, so
    // each quad lies in one cell and can be lit as that cell is.
    private static void board(Builder board, int width, int height) {
        float z = BOARD / Limits.PIXELS;
        int color = TubeLook.BOARD_COLOR;
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                board.quad(new float[] {col, row, z, col + 1, row, z, col + 1, row + 1, z, col, row + 1, z}, color);
            }
        }
        for (int col = 0; col < width; col++) {
            board.quad(new float[] {col, 0, 0, col + 1, 0, 0, col + 1, 0, z, col, 0, z}, color);
            board.quad(new float[] {col + 1, height, 0, col, height, 0, col, height, z, col + 1, height, z}, color);
        }
        for (int row = 0; row < height; row++) {
            board.quad(new float[] {0, row + 1, 0, 0, row, 0, 0, row, z, 0, row + 1, z}, color);
            board.quad(new float[] {width, row, 0, width, row + 1, 0, width, row + 1, z, width, row, z}, color);
        }
    }

    // One tube along its path: its glass, its core and its glow, each line by line, and its ends where it is open and
    // not buried in another tube, first and last as given ({@link BuriedEnds}); each corner as far along it as the
    // sample it stands at, as a share of its length.
    private static void tube(Tube tube, Line line, boolean[] buried, Builder solid, Builder glass) {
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
            ring(glass, path, axes, i, j, joins, glassRadius, GLASS_FACES, glassLooks, span);
            ring(solid, path, axes, i, j, joins, coreRadius, CORE_FACES, coreLooks, span);
        }
        int[] rounded = closed ? new int[0]
            : IntStream.of(0, samples - 1).filter(i -> !buried[i == 0 ? 0 : 1]).toArray();
        for (int i : rounded) {
            int facing = i == 0 ? -1 : 1;
            glass.at(i == 0 ? 0 : 1);
            solid.at(i == 0 ? 0 : 1);
            end(glass, new Line(path, along, axes), i, joins[i], facing, glassRadius, GLASS_FACES, glassLooks);
            end(solid, new Line(path, along, axes), i, joins[i], facing, coreRadius, CORE_FACES, coreLooks);
        }
    }

    /**
     * Where a tube's cross section stands at a sample: its normal in the wall's plane, to the path's left, as x and y,
     * and how far its corners reach along it for each pixel of radius, so the lines either side meet in a miter; and
     * the path's direction there, as x and y. Where the path
     * turns straight back on itself, as a letter drawn in one stroke retraces its bar, the section stands as it does at
     * a turn a hair short of that: across the way in, its corners pinched to the axis, so neither line twists.
     */
    private static float[] join(float[] path, int i, boolean closed) {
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

    private static float[] direction(float[] path, int from, int to) {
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
        float[] along = direction(path, i, j);
        float[] own = {-along[1], along[0]};
        float[] start = joins[i][2] > CREASE ? own : joins[i];
        float[] end = joins[j][2] > CREASE ? own : joins[j];
        for (int face = 0; face < faces; face++) {
            double from = Math.PI * face / faces;
            double next = Math.PI * (face + 1) / faces;
            float[] a = around(path, i, joins[i], radius, from, axes[i]);
            float[] b = around(path, i, joins[i], radius, next, axes[i]);
            float[] c = around(path, j, joins[j], radius, next, axes[j]);
            float[] d = around(path, j, joins[j], radius, from, axes[j]);
            int[] lit = shades(looks.lit(), start, end, from, next);
            int[] unlit = looks.alike() ? lit : shades(looks.unlit(), start, end, from, next);
            to.quad(corners(a, b, c, d), lit, unlit, new float[] {span[0], span[0], span[1], span[1]});
        }
    }

    // A face's corners' colors round a tube, from one join's cross section at an angle to the next angle, then along
    // to the next join's at those angles back.
    private static int[] shades(Shade shade, float[] join, float[] next, double from, double to) {
        return new int[] {shaded(shade, join, from), shaded(shade, join, to), shaded(shade, next, to),
            shaded(shade, next, from)};
    }

    // A layer's color on a tube's cross section facing a way in the wall's plane, x and y, as a join's normal is, at an
    // angle round its axis, as the way it faces has it.
    private static int shaded(Shade shade, float[] join, double angle) {
        float across = (float) Math.cos(angle);
        return shade.at(join[0] * across, join[1] * across, (float) Math.sin(angle));
    }

    /**
     * A point on a tube's cross section at a sample, at a radius in pixels and an angle round its axis, which stands so
     * far off the wall: 0 at its left in the plane of its axis, half a turn at its right, a quarter between at its
     * front; in blocks.
     */
    private static float[] around(float[] path, int i, float[] join, float radius, double angle, float axis) {
        float across = (float) Math.cos(angle) * radius * join[2];
        float out = (float) Math.sin(angle) * radius;
        return block(path[2 * i] + join[0] * across, path[2 * i + 1] + join[1] * across, axis + out);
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
        for (int step = 0; step < END_STEPS; step++) {
            for (int face = 0; face < faces; face++) {
                double[] from = {Math.PI * face / faces, Math.PI / 2 * step / END_STEPS};
                double[] next = {Math.PI * (face + 1) / faces, Math.PI / 2 * (step + 1) / END_STEPS};
                double[][] at = facing > 0
                    ? new double[][] {from, {next[0], from[1]}, next, {from[0], next[1]}}
                    : new double[][] {from, {from[0], next[1]}, next, {next[0], from[1]}};
                float[][] points = Arrays.stream(at)
                    .map(angles -> onEnd(line, i, outward, angles[1] == 0 ? radius : flats, angles))
                    .toArray(float[][]::new);
                int[] lit = Arrays.stream(at).mapToInt(angles -> endShade(looks.lit(), outward, angles)).toArray();
                int[] unlit = looks.alike() ? lit
                    : Arrays.stream(at).mapToInt(angles -> endShade(looks.unlit(), outward, angles)).toArray();
                to.quad(corners(points[0], points[1], points[2], points[3]), lit, unlit);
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
        return block(line.path()[2 * i] + facing[0] * radius, line.path()[2 * i + 1] + facing[1] * radius,
            line.axes()[i] + facing[2] * radius);
    }

    // A layer's color on a tube's rounded end at angles round and over, as the way it faces has it.
    private static int endShade(Shade shade, float[] outward, double[] angles) {
        float[] facing = endFacing(outward, angles);
        return shade.at(facing[0], facing[1], facing[2]);
    }

    /** A layer's color where its surface faces a way: x right, y up and z out of the sign, as a unit. */
    @FunctionalInterface
    private interface Shade {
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

    // A point in pixels as the sign's space has it, in blocks.
    private static float[] block(float x, float y, float z) {
        return new float[] {x / Limits.PIXELS, y / Limits.PIXELS, z / Limits.PIXELS};
    }

    private static float[] corners(float[] a, float[] b, float[] c, float[] d) {
        return new float[] {a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }


    /**
     * Gathers quads into arrays as they come, each of the tube last named, its corners as far along it as given, or
     * all at the share last named.
     */
    private static final class Builder {
        private float[] corners = new float[12 * 64];
        private int[] colors = new int[4 * 64];
        private int[] unlit = new int[4 * 64];
        private int[] tubes = new int[64];
        private float[] along = new float[4 * 64];
        private int quads;
        private int tube = NO_TUBE;
        private float at;

        // The tube the quads from now on are of.
        void tube(int index) {
            tube = index;
        }

        // How far along their tube the corners of the quads from now on lie, where not given.
        void at(float share) {
            at = share;
        }

        void quad(float[] points, int argb) {
            quad(points, new int[] {argb, argb, argb, argb});
        }

        void quad(float[] points, int[] argb) {
            quad(points, argb, argb);
        }

        void quad(float[] points, int[] lit, int[] dark) {
            quad(points, lit, dark, new float[] {at, at, at, at});
        }

        void quad(float[] points, int[] lit, int[] dark, float[] shares) {
            if (quads + 1 > tubes.length) {
                corners = Arrays.copyOf(corners, corners.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
                unlit = Arrays.copyOf(unlit, unlit.length * 2);
                tubes = Arrays.copyOf(tubes, tubes.length * 2);
                along = Arrays.copyOf(along, along.length * 2);
            }
            System.arraycopy(points, 0, corners, 12 * quads, 12);
            System.arraycopy(lit, 0, colors, 4 * quads, 4);
            System.arraycopy(dark, 0, unlit, 4 * quads, 4);
            System.arraycopy(shares, 0, along, 4 * quads, 4);
            tubes[quads] = tube;
            quads++;
        }

        /**
         * The quads gathered, each corner held within a design's grid grown by {@link #REACH}, which only a hairpin
         * turn's join passes.
         */
        Quads build(Design design) {
            float[] held = Arrays.copyOf(corners, 12 * quads);
            for (int i = 0; i < held.length; i += 3) {
                held[i] = Math.max(-REACH, Math.min(design.width() + REACH, held[i]));
                held[i + 1] = Math.max(-REACH, Math.min(design.height() + REACH, held[i + 1]));
            }
            int[] lit = Arrays.copyOf(colors, 4 * quads);
            int[] dark = Arrays.copyOf(unlit, 4 * quads);
            return new Quads(held, lit, Arrays.equals(lit, dark) ? lit : dark, Arrays.copyOf(tubes, quads),
                Arrays.copyOf(along, 4 * quads));
        }
    }
}
