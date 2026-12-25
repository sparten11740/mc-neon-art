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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;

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
 * <p>A free sign with no board shows its tubes' far half too, drawn mirrored through their axis: the same quads, but
 * bent the other way where tubes cross ({@link #farHalf}), so mirrored they bend as the near half does.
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
    /**
     * The quads a design's tubes may take for each pixel of its edge, besides its blocks': what a thin wave framing it
     * takes at the finest sampling, so a frame round a crowded sign is drawn as its style, never as a coarser one's.
     */
    public static final int FRAME_QUADS_PER_EDGE_PIXEL = 7;
    /**
     * The cells of glow a design may take for each pixel of its edge, besides a cell for each pixel of it: a frame's
     * glow, the ring along it where it is lit in a color or an effect of its own, kept a pixel apart.
     */
    public static final int FRAME_GLOW_PER_EDGE_PIXEL = 21;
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
    // How finely a path is sampled, in pixels, finest first; the last leaves each piece one line.
    static final double[] TOLERANCES = {0.1, 0.2, 0.4, 0.8, 1.6, Double.MAX_VALUE};
    // The longest line of a tube whose light varies along it, chase's or write-on's, in pixels, short of the coarsest
    // sampling and at every plainer detail: a quarter of chase's band spacing. A frame lights a quad's corners alone,
    // so a longer straight line would light whole between its ends rather than let a band or write-on's front run
    // along it; and lines half a band long already light bands spaced as closely as chase's stand still or run back.
    private static final float ALONG_STEP = Effects.CHASE_SPACING / 4;
    // The glass's faces round the front half of the tube, and the core's.
    static final int GLASS_FACES = 3;
    static final int CORE_FACES = 2;
    // How far apart the points the glow's light is summed at lie, in pixels, finest first: a pixel keeps its tight halo
    // smooth, where two pixels already show it in steps. A design that does not fit its budget at a spacing is sampled
    // coarser, short of the coarsest, before its glow is spaced wider.
    private static final float[] SPACINGS = {1, 2, 4};
    // How many steps an open tube's rounded end takes from the last ring of its faces over to its tip, a quarter turn;
    // a ring of faces at each.
    static final int END_STEPS = 2;

    /** What a quad is drawn as: the board, lit as any surface; a core, solid; or see-through over what is behind it. */
    public enum Layer {
        /** Opaque, lit by the world as any surface is, a light renderer's light too: the board behind the tubes. */
        BOARD,
        /** Opaque, at full brightness: each tube's core. */
        SOLID,
        /** See-through, at full brightness: each tube's glass, over its core. */
        GLASS,
        /**
         * See-through, at full brightness, on the wall or the board: each tube's glow, as cells: drawn only
         * where a renderer draws no pictures, else as {@link #picturedGlow}'s pictures, whose cells they are,
         * and by which a halo's parts are shared among the lights they stand in for.
         */
        GLOW
    }

    /**
     * How plainly a mesh draws its tubes, and how far apart its glow's points lie at least, for how small its sign
     * shows on the screen (the sign's MeshDetail): fine, as up close, round glass over a core; plainer, each line of a
     * tube one flat band as wide as its glass, in the mean of what fine shows across it ({@link PlainQuads}), its ends
     * cut flat: plain, its glow two pixels apart and its paths sampled to 0.4 of a pixel at finest; flat, its glow
     * four pixels apart and its paths sampled at their coarsest. Its tubes' allowance is as many times
     * less than fine's as its share, and its glow's cells are about as many times fewer.
     */
    public enum Detail {
        FINE(1, 0, 0),
        PLAIN(4, 1, 2),
        // The coarsest sampling, each piece one line: the last of TOLERANCES.
        FLAT(16, 2, 5);

        private final int share;
        private final int spacing;
        private final int tolerance;

        Detail(int share, int spacing, int tolerance) {
            this.share = share;
            this.spacing = spacing;
            this.tolerance = tolerance;
        }

        /** How many times less than fine's its tubes' allowance is, and about how many times fewer its glow's cells. */
        public int share() {
            return share;
        }

        // The quads each line of a tube takes: fine, its glass's faces and its core's; plainer, its band.
        private int lineQuads() {
            return this == FINE ? GLASS_FACES + CORE_FACES : 1;
        }

        // The quads an open tube's free end takes: fine, rounded off, its glass and its core a ring of faces at each
        // step; plainer, none, cut flat.
        private int capQuads() {
            return this == FINE ? (GLASS_FACES + CORE_FACES) * END_STEPS : 0;
        }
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

        // These quads with their corners where others' are, all else held once.
        private Quads placed(Quads others) {
            return new Quads(others.corners(), colors, unlit, tubes, along);
        }
    }

    /**
     * The glow of a group of tubes lit alike ({@link Effects#uniform}) in one color as one picture: its grid's points a
     * step apart from its lower left, in pixels, so many across and up, each point's alpha a byte, first row lowest;
     * on the wall or the board at a depth off the wall, in pixels; in its color, as bright as its first tube is. Drawn
     * as one quad from its first point to its last, its alpha smoothed between points as a cell of the grid smooths it;
     * or, in pixels, out to half a step past them, each point a square pixel round it.
     */
    public record Picture(int tube, int color, float left, float bottom, float step, int across, int up, byte[] alpha,
        float at, boolean pixels) {
        /** How opaque a point of the grid is, 0 to 255, by how far across and up it lies. */
        public int alphaAt(int i, int j) {
            return alpha[j * across + i] & 0xFF;
        }
    }

    private final Quads board;
    private final Quads solid;
    private final Quads glass;
    private final Quads glow;
    private final Quads farSolid;
    private final Quads farGlass;
    @Nullable
    private final Picture panel;
    private final Quads panelEdge;
    private final PicturedGlow pictured;
    private final List<Animation> animations;
    private final float[] lengths;
    private final boolean steady;

    private TubeMesh(Quads[] layers, @Nullable Picture panel, PicturedGlow pictured, List<Animation> animations,
        float[] lengths) {
        this.board = layers[0];
        this.solid = layers[1];
        this.glass = layers[2];
        this.glow = layers[3];
        this.farSolid = layers[4];
        this.farGlass = layers[5];
        this.panel = panel;
        this.panelEdge = layers[6];
        this.pictured = pictured;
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
        return of(design, budget, Detail.FINE);
    }

    /**
     * The quads a design is drawn as within a budget of so many quads, as plainly as a detail draws it, its glow's
     * points as far apart and its paths as coarsely sampled at least, and further as its budget asks.
     */
    public static TubeMesh of(Design design, int budget, Detail detail) {
        float glowAt = glowAt(design);
        List<Crossing> crossings = Crossings.withoutClashes(design).crossings().stream()
            .filter(each -> detail == Detail.FINE || !alike(design.tubes().get(each.under()),
                design.tubes().get(each.over())))
            .toList();
        int kept = Math.min(crossings.size(), MOST_CROSSOVERS);
        List<List<Crossovers.Bend>> bends = Crossovers.of(design, crossings.subList(0, kept), glowAt);
        MeshGlow[] glows = new MeshGlow[SPACINGS.length];
        Fit fit = fitted(design, budget, bends, glows, detail);
        while (kept > 0 && fewerBends(fit, design, budget, detail)) {
            kept /= 2;
            bends = Crossovers.of(design, crossings.subList(0, kept), glowAt);
            fit = fitted(design, budget, bends, glows, detail);
        }
        float[][] paths = fit.paths();
        Builder board = new Builder();
        Builder solid = new Builder();
        Builder glass = new Builder();
        Builder glow = new Builder();
        if (design.backing() == Backing.BOARD) {
            board(board, design.width(), design.height());
        }
        float[] lengths = tubes(design, paths, bends, detail, solid, glass, 1);
        fit.glow().draw(glow, glowAt);
        PicturedGlow pictured = PicturedGlow.of(fit.glow(), glowAt, design.tubes(), lengths);
        Quads near = solid.build(design);
        Quads nearGlass = glass.build(design);
        Quads[] far = {near, nearGlass};
        // Bent as the near half is where no tube bends: the same quads, held once. A board hides the far half.
        if (design.backing() != Backing.BOARD && bends.stream().anyMatch(each -> !each.isEmpty())) {
            Builder farSolid = new Builder();
            Builder farGlass = new Builder();
            tubes(design, paths, bends, detail, farSolid, farGlass, -1);
            far = new Quads[] {near.placed(farSolid.build(design)), nearGlass.placed(farGlass.build(design))};
        }
        Builder panelEdge = new Builder();
        if (design.backing() == Backing.ACRYLIC && !design.tubes().isEmpty()) {
            AcrylicPanel.edge(panelEdge, design, detail.share());
        }
        return new TubeMesh(new Quads[] {board.build(design), near, nearGlass, glow.build(design), far[0], far[1],
            panelEdge.build(design)},
            design.backing() == Backing.ACRYLIC ? AcrylicPanel.picture(design) : null, pictured,
            design.tubes().stream().map(Animation::of).toList(), lengths);
    }

    /**
     * The quads a design is drawn as in the game's own pixels, 16 to a block, as a resource pack may ask: its tubes as
     * square pixels ({@link PixelTubes}), solid, with no glass, alike from behind; its glow and its acrylic panel's
     * faces as pictures of square pixels, and the panel's edge cut along them; its glow's squares two or four pixels
     * wide where so many tubes each glow alone that it would pass its budget ({@link #budget}).
     */
    public static TubeMesh inPixels(Design design) {
        float glowAt = glowAt(design);
        float[][] paths = finestPaths(design);
        float[] lengths = new float[paths.length];
        for (int tube = 0; tube < paths.length; tube++) {
            float[] along = TubePath.along(paths[tube], design.tubes().get(tube).closed());
            lengths[tube] = along[along.length - 1];
        }
        Builder board = new Builder();
        if (design.backing() == Backing.BOARD) {
            board(board, design.width(), design.height());
        }
        Builder solid = new Builder();
        float[][] inPixels = PixelTubes.paths(design, paths);
        PixelTubes.draw(design, inPixels, solid);
        MeshGlow glow = MeshGlow.inPixels(design, inPixels, SPACINGS[0]);
        Quads tubes = solid.build(design);
        for (int i = 1; i < SPACINGS.length && glow.cells() + tubes.count() > budget(design); i++) {
            glow = MeshGlow.inPixels(design, inPixels, SPACINGS[i]);
        }
        Builder cells = new Builder();
        glow.draw(cells, glowAt);
        Footprint panel = design.backing() == Backing.ACRYLIC ? AcrylicPanel.inPixels(design, inPixels) : null;
        Builder panelEdge = new Builder();
        if (panel != null && !design.tubes().isEmpty()) {
            AcrylicPanel.edge(panelEdge, design, panel);
        }
        Quads glass = new Builder().build(design);
        return new TubeMesh(new Quads[] {board.build(design), tubes, glass, cells.build(design), tubes, glass,
            panelEdge.build(design)}, panel == null ? null : AcrylicPanel.picture(panel),
            PicturedGlow.of(glow, glowAt, design.tubes(), lengths), design.tubes().stream().map(Animation::of).toList(),
            lengths);
    }

    // How far off the wall a design's glow lies, in pixels: just in front of the wall, or of its board or panel.
    private static float glowAt(Design design) {
        return (design.backing() == Backing.NONE ? 0 : BOARD) + LIFT;
    }

    // Each tube's quads along its path, a core and its glass, or a flat band where plainer, its axis moved by its bends
    // off the wall one way, or, for the far half drawn mirrored, the other; each tube's length, in pixels.
    private static float[] tubes(Design design, float[][] paths, List<List<Crossovers.Bend>> bends, Detail detail,
        Builder solid, Builder glass, int way) {
        float[] lengths = new float[paths.length];
        boolean[][] buried = BuriedEnds.of(design.tubes(), paths);
        for (int i = 0; i < paths.length; i++) {
            Tube tube = design.tubes().get(i);
            float[] along = TubePath.along(paths[i], tube.closed());
            lengths[i] = along[along.length - 1];
            for (int sample = 0; sample < along.length; sample++) {
                along[sample] /= lengths[i];
            }
            solid.tube(i);
            glass.tube(i);
            float[] axes = Crossovers.depths(paths[i], tube.closed(), bends.get(i));
            for (int sample = 0; sample < axes.length; sample++) {
                axes[sample] = AXIS + way * axes[sample];
            }
            Line line = new Line(paths[i], along, axes);
            if (detail == Detail.FINE) {
                TubeQuads.tube(tube, line, buried[i], solid, glass);
            } else {
                PlainQuads.tube(tube, line, buried[i], solid);
            }
        }
        return lengths;
    }

    /**
     * The most quads a design is drawn with: its tubes' allowance ({@link #tubeAllowance}); for its glow a cell for
     * each pixel of it and round it as far as its glow reaches, so its glow is summed a pixel apart over the whole sign
     * once, and {@value #FRAME_GLOW_PER_EDGE_PIXEL} for each pixel of its edge, for a frame's; and its board's; an
     * acrylic panel's edge besides ({@link AcrylicEdge#MOST_WALLS}).
     */
    public static int budget(Design design) {
        int glow = (design.pixelsAcross() + 2 * GLOW_MARGIN) * (design.pixelsUp() + 2 * GLOW_MARGIN);
        return tubeAllowance(design) + glow + FRAME_GLOW_PER_EDGE_PIXEL * edge(design) + boardQuads(design);
    }

    /**
     * The most quads a design's tubes are drawn with, cores and glass, whatever budget it is drawn within:
     * {@value #QUADS_PER_BLOCK} for each of its blocks and {@value #FRAME_QUADS_PER_EDGE_PIXEL} for each pixel of its
     * edge, for a frame, the two together no more than {@value #MOST_TUBE_QUADS}, which a sign of 16 blocks reaches
     * without a frame's share, as its tubes have room for one; never more where its glow takes less than its share.
     */
    public static int tubeAllowance(Design design) {
        int blocks = QUADS_PER_BLOCK * design.width() * design.height();
        return Math.min(MOST_TUBE_QUADS, blocks + FRAME_QUADS_PER_EDGE_PIXEL * edge(design));
    }

    // How many pixels a design's edge runs round it.
    private static int edge(Design design) {
        return 2 * (design.pixelsAcross() + design.pixelsUp());
    }

    // The quads of a design's board, where it has one; an acrylic panel's two faces, its edge left out, as
    // no coarser sampling thins it (AcrylicEdge.MOST_WALLS).
    private static int boardQuads(Design design) {
        return switch (design.backing()) {
            case BOARD -> boardQuads(design.width(), design.height());
            case ACRYLIC -> 2;
            case NONE -> 0;
        };
    }

    /** The bytes its quads take as held: their arrays' contents. */
    public long bytes() {
        return bytes(board) + bytes(solid) + bytes(glass) + bytes(glow)
            + (panel == null ? 0 : panel.alpha().length) + bytes(panelEdge)
            + (farSolid == solid ? 0 : Float.BYTES * (long) (farSolid.corners().length + farGlass.corners().length))
            + pictured.bytes() + Float.BYTES * (long) lengths.length;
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

    /**
     * The quads of a layer of tubes as a frame mirrored through their axis draws them, for the far half of tubes with
     * no board behind them: each the layer's own quad, bent the other way off the wall where tubes cross, so mirrored
     * it lies behind the near half's. The layer itself where no tube bends, or on a board, which has no such frame.
     */
    public Quads farHalf(Layer layer) {
        return switch (layer) {
            case SOLID -> farSolid;
            case GLASS -> farGlass;
            default -> layer(layer);
        };
    }

    /**
     * A clear acrylic panel, as a picture drawn with the glow's ({@link AcrylicPanel#picture}), on its face and back;
     * none without one.
     */
    @Nullable
    public Picture panel() {
        return panel;
    }

    /** The walls of a clear acrylic panel's cut edge ({@link AcrylicEdge}), see-through as glass; none without one. */
    public Quads panelEdge() {
        return panelEdge;
    }

    /** The glow as pictures, one for each group of tubes glowing as one. */
    public PicturedGlow picturedGlow() {
        return pictured;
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
        return board.count() + solid.count() + glass.count() + glow.count() + panelEdge.count()
            + (panel == null ? 0 : 2);
    }

    /**
     * Each tube's path as sampled, the design's glow, the quads its tubes are drawn with along those paths, and the
     * most they may be drawn with: their allowance ({@link #tubeAllowance}), as many times fewer as a detail's share.
     */
    private record Fit(float[][] paths, MeshGlow glow, int tubeQuads, int allowance) {
        // Tubes along paths with a glow: their cores and glass, and a rounded end where an end is free, as drawn at a
        // detail.
        static Fit of(Design design, float[][] paths, MeshGlow glow, Detail detail) {
            boolean[][] buried = BuriedEnds.of(design.tubes(), paths);
            int quads = 0;
            for (int i = 0; i < paths.length; i++) {
                boolean closed = design.tubes().get(i).closed();
                int samples = paths[i].length / 2;
                int free = closed ? 0 : (buried[i][0] ? 0 : 1) + (buried[i][1] ? 0 : 1);
                quads += (closed ? samples : samples - 1) * detail.lineQuads() + free * detail.capQuads();
            }
            return new Fit(paths, glow, quads, tubeAllowance(design) / detail.share());
        }

        // Whether it is drawn within a budget, its board and glow with its tubes, its tubes within their allowance.
        boolean within(Design design, int budget) {
            return tubeQuads <= allowance && boardQuads(design) + tubeQuads + glow.cells() <= budget;
        }
    }

    // Whether two tubes look alike wherever they cross, at every moment: lit alike in one color, as the glow groups
    // them (MeshGlow), so a plainer mesh's flat cores may meet in one plane there, neither showing over the other.
    private static boolean alike(Tube one, Tube other) {
        return Effects.uniform(one.effect()) && (one.color() & 0xFFFFFF) == (other.color() & 0xFFFFFF)
            && Animation.of(one).equals(Animation.of(other));
    }

    // Whether a fit's crossings are bent fewer to fit: fine, where it passes its budget; plainer, only where its tubes
    // pass the allowance fine has, so it keeps the bends fine keeps and no two tubes' flat cores cross in one plane
    // where fine's bend apart.
    private static boolean fewerBends(Fit fit, Design design, int budget, Detail detail) {
        return !fit.within(design, budget) && (detail == Detail.FINE || fit.tubeQuads() > tubeAllowance(design));
    }

    /**
     * Each tube's path, sampled as finely as keeps the design within a budget with its glow's points as close as they
     * may be: at each spacing ({@link #SPACINGS}) tried finest sampling first, short of the coarsest, which only the
     * widest tries; at the widest and coarsest, where none fits. No finer, either, than a detail draws it. Each
     * spacing's glow is summed once, when first tried.
     */
    private static Fit fitted(Design design, int budget, List<List<Crossovers.Bend>> bends, MeshGlow[] glows,
        Detail detail) {
        Fit fit = null;
        for (int spacing = detail.spacing; spacing < SPACINGS.length && (fit == null || !fit.within(design, budget));
            spacing++) {
            if (glows[spacing] == null) {
                glows[spacing] = MeshGlow.of(design, SPACINGS[spacing]);
            }
            fit = sampled(design, budget, bends, glows[spacing], spacing == SPACINGS.length - 1, detail);
        }
        return fit;
    }

    // Each tube's path sampled as finely as keeps the design within a budget with a glow, short of the coarsest unless
    // asked or the tubes pass their own allowance finer, which no coarser glow helps; the last tried, where none does.
    // No finer than a detail samples it.
    private static Fit sampled(Design design, int budget, List<List<Crossovers.Bend>> bends, MeshGlow glow,
        boolean coarsest, Detail detail) {
        Fit fit = null;
        for (int i = detail.tolerance; i < TOLERANCES.length && (fit == null || !fit.within(design, budget)); i++) {
            if (TOLERANCES[i] < Double.MAX_VALUE || coarsest || fit == null || fit.tubeQuads() > fit.allowance()) {
                fit = Fit.of(design, paths(design, TOLERANCES[i], bends, detail), glow, detail);
            }
        }
        return fit;
    }

    /** Each tube's path sampled finest, bent at no crossing ({@link #paths}). */
    static float[][] finestPaths(Design design) {
        return paths(design, TOLERANCES[0], Collections.nCopies(design.tubes().size(), List.of()));
    }

    /**
     * Each tube's path, sampled to a tolerance and held to the grid, short of the coarsest sampling its sharp corners
     * bent round arcs of its radius and its long lines cut where its light varies along it, with samples put in where
     * it bends at a crossing.
     */
    static float[][] paths(Design design, double tolerance, List<List<Crossovers.Bend>> bends) {
        return paths(design, tolerance, bends, Detail.FINE);
    }

    // Each tube's path as paths(design, tolerance, bends) samples it, drawn at a detail: plainer, at the coarsest too,
    // its long lines cut where its light varies along it, so a sign far off chases as one near does.
    private static float[][] paths(Design design, double tolerance, List<List<Crossovers.Bend>> bends,
        Detail detail) {
        float[][] paths = new float[design.tubes().size()][];
        for (int tube = 0; tube < paths.length; tube++) {
            Tube each = design.tubes().get(tube);
            float[] held = heldToGrid(TubePath.sample(each, tolerance), each.closed(), design.pixelsAcross(),
                design.pixelsUp());
            if (tolerance < Double.MAX_VALUE) {
                held = TubePath.rounded(held, each.closed(), each.thickness().pixels() / 2);
            }
            if (Effects.alongTube(each.effect()) && (tolerance < Double.MAX_VALUE || detail != Detail.FINE)) {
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
    record Line(float[] path, float[] along, float[] axes) {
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

    // A point in pixels as the sign's space has it, in blocks.
    static float[] block(float x, float y, float z) {
        return new float[] {x / Limits.PIXELS, y / Limits.PIXELS, z / Limits.PIXELS};
    }

    static float[] corners(float[] a, float[] b, float[] c, float[] d) {
        return new float[] {a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]};
    }

    /**
     * Gathers quads into arrays as they come, each of the tube last named, its corners as far along it as given, or
     * all at the share last named.
     */
    static final class Builder {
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
