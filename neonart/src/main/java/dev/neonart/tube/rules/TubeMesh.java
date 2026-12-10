package dev.neonart.tube.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.Crossings.Crossing;
import java.util.Arrays;
import java.util.List;

/**
 * The quads a design is drawn as, in its sign's own space, in blocks: x to the right and y up from the design's lower
 * left corner as seen from the front, z out from the wall. Each tube runs along its sampled path ({@link TubePath})
 * as the front half of a six-sided glass tube round a bright core, both standing off the wall, with a glow of its color
 * on the wall each side of it, fading out; an open tube's ends are capped. Where the design has a board, it stands
 * behind the tubes, a dark slab over the whole grid. Built once a design, and sampled as finely as keeps it within its
 * budget ({@link #budget}). Each quad knows its tube, and each corner how far along it it lies, so a frame can draw
 * each tube as bright as its effect has it then ({@link dev.neonart.effects.rules.Brightness}) without building it
 * again.
 *
 * <p>Each quad's corners wind counterclockwise seen from the side it faces, which is the side drawn.
 */
public final class TubeMesh {
    /** The most quads a design is drawn with, however many points its tubes hold. */
    public static final int MOST_QUADS = 16_384;
    /** The most quads a design is drawn with for each of its blocks, so a single block cannot cost what a 6×4 does. */
    public static final int QUADS_PER_BLOCK = 1_024;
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
    // How far the glow lies in front of what it lies on, in pixels, so neither flickers through the other.
    private static final float LIFT = 0.1F;
    // How far short of its glass an open tube's core ends, in pixels: a cap in the plane of the glass's cap in front of
    // it would fight it for depth, the glass flickering between tinting the core and not.
    private static final float CORE_SHORT = 0.05F;
    // How far a join's corners may reach out along its miter, as a share of the radius. Sharp corners are bent round
    // arcs first, so only a turn nearly straight back, or a design sampled at its coarsest, comes past it: the tube
    // narrows there, and its glow reaches no further off its sign.
    private static final float MOST_MITER = 2F;
    // How far the glow's outer edge reaches out along a join's miter, as a share of its distance: less than the glass,
    // so a sharp tip's glow rounds off rather than reaching out past it in a spike.
    private static final float OUTER_MITER = 1.25F;
    // How finely a path is sampled, in pixels, finest first; the last leaves each piece one line.
    private static final double[] TOLERANCES = {0.1, 0.2, 0.4, 0.8, 1.6, Double.MAX_VALUE};
    // The longest line of a tube whose light varies along it, chase's or write-on's, in pixels, short of the coarsest
    // sampling: a quarter of chase's band spacing. A frame lights a quad's corners alone, so a longer straight line
    // would light whole between its ends rather than let a band or write-on's front run along it.
    private static final float ALONG_STEP = Effects.CHASE_SPACING / 4;
    // The glass's faces round the front half of the tube, and the core's.
    private static final int GLASS_FACES = 3;
    private static final int CORE_FACES = 2;
    // How far out from the glass each of the glow's rings lies, in pixels, out to its reach: it fades evenly from one
    // to the next, as opaque at each as its look has it there ({@link TubeLook#glow}), and to nothing at the last, so
    // no edge shows. Each side of a tube, its glow is a strip under the glass and one between each two rings. A design
    // whose sampling does not fit its budget with the first is drawn with the fewer before it is sampled coarser.
    private static final float[][] RINGS = {{0, 1, 2.5F, 5, TubeLook.GLOW}, {0, 2.5F, TubeLook.GLOW}};
    // The pieces an open tube's glow is carried round its end in, a half turn: a quarter of one each.
    private static final int END_STEPS = 4;
    // The quads an open tube's end takes besides its glow: its glass, a fan of two, and its core.
    private static final int CAP_QUADS = 2 + 1;

    /** What a quad is drawn as: the board, lit as any surface; a core, solid; or see-through over what is behind it. */
    public enum Layer {
        /** Opaque, lit by the world as any surface is, a light renderer's light too: the board behind the tubes. */
        BOARD,
        /** Opaque, at full brightness: each tube's core. */
        SOLID,
        /** See-through, at full brightness: each tube's glass, over its core. */
        GLASS,
        /** See-through, at full brightness, on the wall or the board: each tube's glow. */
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

    private final Quads board;
    private final Quads solid;
    private final Quads glass;
    private final Quads glow;
    private final List<Effect> effects;
    private final float[] lengths;
    private final boolean steady;

    private TubeMesh(Quads board, Quads solid, Quads glass, Quads glow, List<Effect> effects, float[] lengths) {
        this.board = board;
        this.solid = solid;
        this.glass = glass;
        this.glow = glow;
        this.effects = effects;
        this.lengths = lengths;
        this.steady = effects.stream().allMatch(effect -> effect == Effect.STEADY);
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
        List<Crossing> crossings = Crossings.of(design).crossings();
        int kept = Math.min(crossings.size(), MOST_CROSSOVERS);
        List<List<Crossovers.Bend>> bends = Crossovers.of(design, crossings.subList(0, kept), glowAt);
        Fit fit = fitted(design, budget, bends);
        while (kept > 0 && fit.quads(design) > budget) {
            kept /= 2;
            bends = Crossovers.of(design, crossings.subList(0, kept), glowAt);
            fit = fitted(design, budget, bends);
        }
        float[][] paths = fit.paths();
        Builder board = new Builder();
        Builder solid = new Builder();
        Builder glass = new Builder();
        Builder glow = new Builder();
        if (design.backing() == Backing.BOARD) {
            board(board, design.width(), design.height());
        }
        float[] lengths = new float[paths.length];
        for (int i = 0; i < paths.length; i++) {
            float[] along = TubePath.along(paths[i], design.tubes().get(i).closed());
            lengths[i] = along[along.length - 1];
            for (int sample = 0; sample < along.length; sample++) {
                along[sample] /= lengths[i];
            }
            solid.tube(i);
            glass.tube(i);
            glow.tube(i);
            float[] axes = Crossovers.depths(paths[i], design.tubes().get(i).closed(), bends.get(i));
            for (int sample = 0; sample < axes.length; sample++) {
                axes[sample] += AXIS;
            }
            tube(design.tubes().get(i), new Line(paths[i], along, axes), fit.rings(), glowAt, solid, glass, glow);
        }
        return new TubeMesh(board.build(design), solid.build(design), glass.build(design), glow.build(design),
            design.tubes().stream().map(Tube::effect).toList(), lengths);
    }

    /**
     * The most quads a design is drawn with: {@value #QUADS_PER_BLOCK} for each of its blocks, and no more than
     * {@value #MOST_QUADS} for any.
     */
    public static int budget(Design design) {
        return Math.min(MOST_QUADS, QUADS_PER_BLOCK * design.width() * design.height());
    }

    /** The bytes its quads take as held: their arrays' contents. */
    public long bytes() {
        return bytes(board) + bytes(solid) + bytes(glass) + bytes(glow) + Float.BYTES * (long) lengths.length;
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

    /** Each tube's effect, in the design's order. */
    public List<Effect> effects() {
        return effects;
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

    /** Each tube's path as sampled, and the rings its glow fades through. */
    private record Fit(float[][] paths, float[] rings) {
        // The quads the design's tubes are drawn with along these paths, and its board.
        int quads(Design design) {
            int quads = design.backing() == Backing.BOARD ? boardQuads(design.width(), design.height()) : 0;
            int lineQuads = GLASS_FACES + CORE_FACES + 2 * rings.length;
            int endQuads = CAP_QUADS + END_STEPS * rings.length;
            for (int i = 0; i < paths.length; i++) {
                boolean closed = design.tubes().get(i).closed();
                int samples = paths[i].length / 2;
                quads += (closed ? samples : samples - 1) * lineQuads + (closed ? 0 : 2 * endQuads);
            }
            return quads;
        }
    }

    /**
     * Each tube's path, sampled as finely as keeps the design within a budget, its glow through as many rings as keep
     * it there at that sampling; at the coarsest, through the fewest, where none does.
     */
    private static Fit fitted(Design design, int budget, List<List<Crossovers.Bend>> bends) {
        Fit fit = null;
        for (double tolerance : TOLERANCES) {
            fit = ringed(design, budget, paths(design, tolerance, bends));
            if (fit.quads(design) <= budget) {
                break;
            }
        }
        return fit;
    }

    // A design's paths, its glow through as many rings as keep it within a budget, or through the fewest.
    private static Fit ringed(Design design, int budget, float[][] paths) {
        Fit fit = new Fit(paths, RINGS[0]);
        for (int fewer = 1; fewer < RINGS.length && fit.quads(design) > budget; fewer++) {
            fit = new Fit(paths, RINGS[fewer]);
        }
        return fit;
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

    // One tube along its path: its glass, its core and its glow, each line by line, and its ends where it is open;
    // each corner as far along it as the sample it stands at, as a share of its length.
    private static void tube(Tube tube, Line line, float[] rings, float glowAt, Builder solid, Builder glass,
        Builder glow) {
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
        int[] glows = glows(color, rings);
        float[][] joins = new float[samples][];
        for (int i = 0; i < samples; i++) {
            joins[i] = join(path, i, closed);
        }
        tightest(joins, closed);
        float[] corePath = closed ? path : shortened(path);
        int lines = closed ? samples : samples - 1;
        for (int i = 0; i < lines; i++) {
            int j = (i + 1) % samples;
            float[] span = {along[i], along[i + 1]};
            ring(glass, path, axes, i, j, joins, glassRadius, GLASS_FACES, glassLooks, span);
            ring(solid, corePath, axes, i, j, joins, coreRadius, CORE_FACES, coreLooks, span);
            band(glow, path, i, j, joins, glassRadius, glowAt, rings, glows, span);
        }
        if (!closed) {
            for (Builder layer : List.of(solid, glass, glow)) {
                layer.at(0);
            }
            end(path, corePath, axes[0], 0, joins[0], -1, glassRadius, coreRadius, glowAt, glassLooks, core,
                new Glows(rings, glows), solid, glass, glow);
            for (Builder layer : List.of(solid, glass, glow)) {
                layer.at(1);
            }
            end(path, corePath, axes[samples - 1], samples - 1, joins[samples - 1], 1, glassRadius, coreRadius,
                glowAt, glassLooks, core, new Glows(rings, glows), solid, glass, glow);
        }
    }

    // An open path with its ends drawn in along it by CORE_SHORT, or a quarter of its end lines where they are shorter.
    private static float[] shortened(float[] path) {
        float[] shorter = path.clone();
        int last = path.length / 2 - 1;
        drawIn(path, shorter, 0, 1);
        drawIn(path, shorter, last, last - 1);
        return shorter;
    }

    private static void drawIn(float[] path, float[] to, int end, int toward) {
        float dx = path[2 * toward] - path[2 * end];
        float dy = path[2 * toward + 1] - path[2 * end + 1];
        float length = (float) Math.hypot(dx, dy);
        float share = Math.min(CORE_SHORT, length / 4) / length;
        to[2 * end] += dx * share;
        to[2 * end + 1] += dy * share;
    }

    /**
     * Where a tube's cross section stands at a sample: its normal in the wall's plane, to the path's left, as x and y,
     * and how far its corners reach along it for each pixel of radius, so the lines either side meet in a miter; and
     * the path's direction there, as x and y; then the side the path bends toward there (1 its left, -1 its right, 0
     * neither) and how tightly, as the radius of the circle its lines either side touch, in pixels. Where the path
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
        float inside = 0;
        float bend = Float.MAX_VALUE;
        if (in != null && out != null) {
            float turn = in[0] * out[1] - in[1] * out[0];
            float halfTurn = (float) Math.sqrt(Math.max(0, (1 - (in[0] * out[0] + in[1] * out[1])) / 2));
            inside = Math.signum(turn);
            float shorter = Math.min(length(path, Math.floorMod(i - 1, samples), i),
                length(path, i, (i + 1) % samples));
            bend = halfTurn < 1e-6F ? Float.MAX_VALUE : shorter / (2 * halfTurn);
        }
        return new float[] {normal[0], normal[1], reach, along[0], along[1], inside, bend};
    }

    /**
     * Gives each join the tightest bend of its own and its neighbors' bending the same way, as a path's samples lie
     * unevenly along it, its points among them, and the bend each one's two lines make jumps from one to the next.
     */
    private static void tightest(float[][] joins, boolean closed) {
        float[] own = new float[joins.length];
        for (int i = 0; i < joins.length; i++) {
            own[i] = joins[i][6];
        }
        for (int i = 0; i < joins.length; i++) {
            joins[i][6] = Math.min(joins[i][6], Math.min(alike(joins, own, i, i - 1, closed),
                alike(joins, own, i, i + 1, closed)));
        }
    }

    // A neighbor's own bend, where there is one bending the same way as a join; no bend at all otherwise.
    private static float alike(float[][] joins, float[] own, int i, int next, boolean closed) {
        int at = closed ? Math.floorMod(next, joins.length) : next;
        return at >= 0 && at < joins.length && joins[at][5] == joins[i][5] ? own[at] : Float.MAX_VALUE;
    }

    private static float length(float[] path, int from, int to) {
        return (float) Math.hypot(path[2 * to] - path[2 * from], path[2 * to + 1] - path[2 * from + 1]);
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
     * has it, each sample as far along the tube as its span has it.
     */
    private static void ring(Builder to, float[] path, float[] axes, int i, int j, float[][] joins, float radius,
        int faces, Looks looks, float[] span) {
        for (int face = 0; face < faces; face++) {
            double from = Math.PI * face / faces;
            double next = Math.PI * (face + 1) / faces;
            float[] a = around(path, i, joins[i], radius, from, axes[i]);
            float[] b = around(path, i, joins[i], radius, next, axes[i]);
            float[] c = around(path, j, joins[j], radius, next, axes[j]);
            float[] d = around(path, j, joins[j], radius, from, axes[j]);
            int[] lit = shades(looks.lit(), joins[i], joins[j], from, next);
            int[] unlit = looks.alike() ? lit : shades(looks.unlit(), joins[i], joins[j], from, next);
            to.quad(corners(a, b, c, d), lit, unlit, new float[] {span[0], span[0], span[1], span[1]});
        }
    }

    // A face's corners' colors round a tube, from one join's cross section at an angle to the next angle, then along
    // to the next join's at those angles back.
    private static int[] shades(Shade shade, float[] join, float[] next, double from, double to) {
        return new int[] {shaded(shade, join, from), shaded(shade, join, to), shaded(shade, next, to),
            shaded(shade, next, from)};
    }

    // A layer's color on a tube's cross section at a join, at an angle round its axis, as the way it faces has it.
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

    // A tube's glow at each of its rings, as ARGB in its color: as opaque as its look has it there, none at the last.
    private static int[] glows(int color, float[] rings) {
        int[] glows = new int[rings.length];
        for (int ring = 0; ring < glows.length - 1; ring++) {
            glows[ring] = Math.round(0xFF * TubeLook.glow(rings[ring])) << 24 | color;
        }
        glows[glows.length - 1] = color;
        return glows;
    }

    /**
     * The glow each side of a tube between two samples, on the wall or the board: from under the tube's axis out to the
     * glass's edge whole, so no wall shows between the glass and its glow seen from aside, the glass standing off the
     * wall, then fading out ring by ring ({@link #placed}), in its colors at each.
     */
    private static void band(Builder to, float[] path, int i, int j, float[][] joins, float radius, float at,
        float[] rings, int[] glows, float[] span) {
        float[] axisI = beside(path, i, joins[i], 0, at);
        float[] axisJ = beside(path, j, joins[j], 0, at);
        for (int side = -1; side <= 1; side += 2) {
            float[] placesI = placed(rings, joins[i], radius, side);
            float[] placesJ = placed(rings, joins[j], radius, side);
            float[] nearI = axisI;
            float[] nearJ = axisJ;
            for (int ring = 0; ring < rings.length; ring++) {
                float[] farI = beside(path, i, joins[i], side * placesI[ring], at);
                float[] farJ = beside(path, j, joins[j], side * placesJ[ring], at);
                strip(to, side, nearI, nearJ, farI, farJ, new int[] {glows[Math.max(0, ring - 1)], glows[ring]}, span);
                nearI = farI;
                nearJ = farJ;
            }
        }
    }

    /**
     * How far out from a join's axis on one of its sides each of a glow's rings lies, in pixels, the first at its
     * glass's edge, out along its miter; the rest out along it no further than {@link #OUTER_MITER}. On the side it
     * bends toward, all are held short of the bend's middle ({@link #held}), the rings past the edge drawn in toward it
     * to fit there, so on the inside of a tight bend the glow still fades to nothing rather than fold back over itself
     * or stop short at an edge.
     */
    private static float[] placed(float[] rings, float[] join, float radius, int side) {
        float edge = held(radius * join[2], join, side);
        float miter = Math.min(join[2], OUTER_MITER);
        float[] places = new float[rings.length];
        for (int ring = 0; ring < places.length; ring++) {
            places[ring] = Math.max(edge, (radius + rings[ring]) * miter);
        }
        float reach = places[places.length - 1] - edge;
        float room = Math.max(edge, held(places[places.length - 1], join, side)) - edge;
        float drawnIn = reach > room ? room / reach : 1;
        for (int ring = 0; ring < places.length; ring++) {
            places[ring] = edge + (places[ring] - edge) * drawnIn;
        }
        return places;
    }

    /**
     * A distance out from a join's axis on one of its sides, held on the side it bends toward to three quarters of the
     * bend's radius: short of its middle, as a path's points on the grid make no true circle, and the middles of
     * neighboring joins' bends lie apart.
     */
    private static float held(float distance, float[] join, int side) {
        return join[5] == side ? Math.min(distance, 0.75F * join[6]) : distance;
    }

    /**
     * A strip of glow between two samples on one side of a tube (1 its left, -1 its right), from an edge nearer its
     * axis to one farther out, each in a color, winding counterclockwise seen off the wall. Where its far edge would
     * still fold back across its near one, at a bend as tight as a thin tube's smallest ring, it is drawn as a strip of
     * no width, losing only its faintest glow. Its near and far colors, and how far along the tube each sample lies.
     */
    private static void strip(Builder to, int side, float[] nearI, float[] nearJ, float[] farI, float[] farJ,
        int[] nearFar, float[] span) {
        float[][] at = side > 0 ? new float[][] {nearI, nearJ, farJ, farI} : new float[][] {nearI, farI, farJ, nearJ};
        if (facesTheWall(at[0], at[1], at[2]) || facesTheWall(at[0], at[2], at[3])) {
            farI = nearI;
            farJ = nearJ;
            at = side > 0 ? new float[][] {nearI, nearJ, farJ, farI} : new float[][] {nearI, farI, farJ, nearJ};
        }
        int near = nearFar[0];
        int far = nearFar[1];
        int[] colors = side > 0 ? new int[] {near, near, far, far} : new int[] {near, far, far, near};
        float[] along = side > 0 ? new float[] {span[0], span[1], span[1], span[0]}
            : new float[] {span[0], span[0], span[1], span[1]};
        to.quad(corners(at[0], at[1], at[2], at[3]), colors, colors, along);
    }

    // Whether three points on the wall's plane wind clockwise seen off it.
    private static boolean facesTheWall(float[] a, float[] b, float[] c) {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]) < 0;
    }

    // A point beside a sample in the wall's plane, at a distance along its join's normal (to its right where negative).
    private static float[] beside(float[] path, int i, float[] join, float distance, float z) {
        return block(path[2 * i] + join[0] * distance, path[2 * i + 1] + join[1] * distance, z);
    }

    /**
     * An open tube's end at a sample, facing a way along it (-1 back past its first sample, 1 on past its last): its
     * glass and its core closed off flat, and its glow carried round the end ({@link #endGlow}).
     */
    private static void end(float[] path, float[] corePath, float axis, int i, float[] join, int facing,
        float glassRadius, float coreRadius, float glowAt, Looks glassLooks, int core, Glows glows, Builder solid,
        Builder glass, Builder glow) {
        float[] flatJoin = {join[0], join[1], 1, join[3], join[4]};
        float[] middle = block(path[2 * i], path[2 * i + 1], axis);
        float[] g0 = around(path, i, flatJoin, glassRadius, 0, axis);
        float[] g1 = around(path, i, flatJoin, glassRadius, Math.PI / 3, axis);
        float[] g2 = around(path, i, flatJoin, glassRadius, 2 * Math.PI / 3, axis);
        float[] g3 = around(path, i, flatJoin, glassRadius, Math.PI, axis);
        float[] coreMiddle = block(corePath[2 * i], corePath[2 * i + 1], axis);
        float[] c0 = around(corePath, i, flatJoin, coreRadius, 0, axis);
        float[] c1 = around(corePath, i, flatJoin, coreRadius, Math.PI / 2, axis);
        float[] c2 = around(corePath, i, flatJoin, coreRadius, Math.PI, axis);
        int[] lit = cap(glassLooks.lit(), flatJoin);
        int[] unlit = cap(glassLooks.unlit(), flatJoin);
        int[][] fans = facing > 0 ? new int[][] {{0, 1, 2, 3}, {0, 3, 4, 4}} : new int[][] {{0, 3, 2, 1}, {0, 4, 4, 3}};
        float[][] at = {middle, g0, g1, g2, g3};
        for (int[] fan : fans) {
            glass.quad(corners(at[fan[0]], at[fan[1]], at[fan[2]], at[fan[3]]), picked(lit, fan), picked(unlit, fan));
        }
        solid.quad(facing > 0 ? corners(coreMiddle, c0, c1, c2) : corners(coreMiddle, c2, c1, c0), core);
        endGlow(glow, block(path[2 * i], path[2 * i + 1], glowAt), join, facing, glassRadius, glows);
    }

    /** The rings a tube's glow fades through, in pixels out from its glass, and its color at each, as ARGB. */
    private record Glows(float[] rings, int[] colors) {
    }

    /**
     * An open tube's glow carried round its end, facing a way along it, on the wall or the board: whole over a half
     * disc as wide as its glass beyond its flat end, then fading out ring by ring as along its sides, each ring a fan
     * of {@link #END_STEPS} pieces round from one side to the other, meeting the strips along its sides there.
     */
    private static void endGlow(Builder glow, float[] middle, float[] join, int facing, float radius, Glows glows) {
        float ax = join[3] * facing;
        float ay = join[4] * facing;
        float[][] before = fan(middle, ax, ay, 0);
        int[] colors = glows.colors();
        int near = colors[0];
        for (int ring = 0; ring < colors.length; ring++) {
            float[][] after = fan(middle, ax, ay, radius + glows.rings()[ring]);
            int far = colors[ring];
            for (int step = 0; step < END_STEPS; step++) {
                glow.quad(corners(before[step], after[step], after[step + 1], before[step + 1]),
                    new int[] {near, far, far, near});
            }
            near = far;
            before = after;
        }
    }

    // The places round a half turn at a distance from an end's middle, out the way it faces, counterclockwise seen off
    // the wall from its right side to its left: END_STEPS pieces' corners.
    private static float[][] fan(float[] middle, float ax, float ay, float distance) {
        float[][] fan = new float[END_STEPS + 1][];
        for (int step = 0; step <= END_STEPS; step++) {
            double turn = Math.PI * step / END_STEPS - Math.PI / 2;
            float x = (float) (ax * Math.cos(turn) - ay * Math.sin(turn)) * distance / Limits.PIXELS;
            float y = (float) (ax * Math.sin(turn) + ay * Math.cos(turn)) * distance / Limits.PIXELS;
            fan[step] = new float[] {middle[0] + x, middle[1] + y, middle[2]};
        }
        return fan;
    }

    // The colors of an end's glass, closed off flat: where it faces out from its middle, then round its edge from one
    // side over its front to the other, at a sixth of a turn each.
    private static int[] cap(Shade shade, float[] flatJoin) {
        return new int[] {shade.at(0, 0, 1), shaded(shade, flatJoin, 0), shaded(shade, flatJoin, Math.PI / 3),
            shaded(shade, flatJoin, 2 * Math.PI / 3), shaded(shade, flatJoin, Math.PI)};
    }

    // The colors at some places among many, in turn.
    private static int[] picked(int[] colors, int[] at) {
        return Arrays.stream(at).map(i -> colors[i]).toArray();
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
