package dev.neonart.designer.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.AcrylicPanel;
import dev.neonart.tube.rules.Crossings;
import dev.neonart.tube.rules.Crossings.Crossing;
import dev.neonart.tube.rules.Footprint;
import dev.neonart.tube.rules.GlowField;
import dev.neonart.tube.rules.GlowField.Grid;
import dev.neonart.tube.rules.TubeLook;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The designer's picture of a design, painted in plain Java so every version shows the same: {@link #SCALE} texels to
 * each of the grid's pixels, as ARGB, row by row from the top, the wall or the board behind, and each tube as it looks
 * lit: its glow fading out over what is behind, its glass, its bright core. Painted again only where tubes changed:
 * within the boxes of those taken away and of those put in, every tube that reaches into them painted again there, in
 * order. A tube reshaped in its place, as a point dragged or switched leaves it, is painted again only round the pieces
 * of its path those points shape, as they ran and as they run. A design of another size or backing is painted whole.
 * Each tube is painted as bright as its effect has it at the moment painted ({@link Effects}), as the world draws it,
 * its seed its place among the design's tubes; at a new moment, only the tubes that look otherwise then are painted
 * again. Where a tube crosses behind another ({@link Crossings}), its glass is left out within {@link #GAP} of the
 * other's, as a bender blacks out a crossover, so the front tube shows passing over it. The designer's canvas paints
 * each tube's glow its tight halo alone ({@link #canvas}), so its grid and the points near a tube stay clear.
 */
public final class Raster implements Picture {
    /** The texels to each of the grid's pixels, across and up. */
    public static final int SCALE = 4;
    /** What stands behind the tubes where the design has no board: a dim wall, the identity's brick. */
    static final int WALL = 0xFF2E2326;
    /** What stands behind the tubes on a clear acrylic panel: the wall, a little paler through it. */
    static final int ACRYLIC = 0xFF4A4148;
    /** The panel's cut edge, catching the light. */
    static final int ACRYLIC_EDGE = 0xFF7A737C;
    /** How far beyond the glass of a tube in front a tube crossing behind it is left out, in pixels. */
    static final double GAP = 0.5;
    // How closely a tube's curve is followed, in pixels: finer than a texel.
    private static final double TRACED = 0.1;
    // How far along a tube in front, either way from a crossing, its stretch is kept to leave the gap by, in pixels.
    private static final double NEAR_CROSSING = 4;
    // How far apart the points a tube's light is summed at lie, in pixels; each texel's is taken from those round it.
    private static final float LIGHT_STEP = 0.5F;

    // Whether each tube's glow is painted its tight halo alone.
    private final boolean tight;
    private Design design;
    private int width;
    private int height;
    private int[] pixels;
    // The moment painted, in ticks of the game's clock.
    private double ticks;
    // Where the design last found its crossings had them.
    private Design crossed;
    private Crossings crossings;
    // The acrylic panel of the design it was last cut for, where it has one.
    private Footprint panel;
    // Each tube's curve followed and how far along it each sample lies, as the cuts at its crossings are found from
    // them, for the design the crossings were found for; filled as asked.
    private final Map<Integer, float[][]> traced = new HashMap<>();

    private Raster(Design design, boolean tight) {
        this.tight = tight;
        paintWhole(design);
    }

    /** A design's picture, painted whole, each tube's glow whole, as a sign hangs. */
    public static Raster of(Design design) {
        return new Raster(design, false);
    }

    /**
     * A design's picture for the designer's canvas, painted whole, each tube's glow its tight halo alone
     * ({@link TubeLook#tightGlow}).
     */
    public static Raster canvas(Design design) {
        return new Raster(design, true);
    }

    /** The picture's width in texels. */
    public int width() {
        return width;
    }

    /** The picture's height in texels. */
    public int height() {
        return height;
    }

    /** The picture's texels, as ARGB, row by row from the top: the raster's own, read only. */
    public int[] pixels() {
        return pixels;
    }

    /**
     * Paints another design: only within the boxes of the tubes it changed where it keeps the size and backing, and
     * on acrylic round the pixels its panel gained or lost; whole otherwise. How many texels it wrote.
     */
    public int paint(Design next) {
        if (next.width() != design.width() || next.height() != design.height() || next.backing() != design.backing()) {
            paintWhole(next);
            return width * height;
        }
        List<int[]> boxes = new ArrayList<>();
        int reshaped = reshaped(design.tubes(), next.tubes());
        if (reshaped >= 0) {
            boxesOfReshaping(design.tubes().get(reshaped), next.tubes().get(reshaped), boxes);
        } else {
            changed(design.tubes(), next.tubes()).forEach(tube -> boxes.add(boxOf(tube)));
            changed(next.tubes(), design.tubes()).forEach(tube -> boxes.add(boxOf(tube)));
        }
        if (next.backing() == Backing.ACRYLIC && !next.tubes().equals(design.tubes())) {
            int[] changed = AcrylicPanel.of(next).differing(panel);
            if (changed != null) {
                int up = height / SCALE;
                // A pixel round those too, whose edge or inside changes with them.
                boxes.add(new int[] {(changed[0] - 1) * SCALE, (up - 2 - changed[3]) * SCALE, (changed[2] + 2) * SCALE,
                    (up + 1 - changed[1]) * SCALE});
            }
        }
        design = next;
        return paintWithin(boxes);
    }

    /** The moment painted, in ticks of the game's clock: 0 until another is painted. */
    public double moment() {
        return ticks;
    }

    /** Whether every tube is steady, so the picture is the same at every moment. */
    public boolean steady() {
        return design.tubes().stream().allMatch(tube -> tube.effect() == Effect.STEADY);
    }

    /**
     * Paints the tubes as bright as their effects have them at another moment, in ticks of the game's clock: only
     * within the boxes of those that look otherwise then, so a blink's lit half and a flicker's lit spells paint
     * nothing. How many texels it wrote.
     */
    public int at(double moment) {
        if (moment == ticks) {
            return 0;
        }
        double was = ticks;
        ticks = moment;
        List<int[]> boxes = IntStream.range(0, design.tubes().size()).filter(index -> changes(index, was, moment))
            .mapToObj(index -> boxOf(design.tubes().get(index))).toList();
        return boxes.isEmpty() ? 0 : paintWithin(boxes);
    }

    // Whether a tube, by its place among the design's tubes, looks otherwise at one moment than at another: a chase or
    // write-on tube always, another where its brightness, alike all along it, differs; a steady one never.
    private boolean changes(int index, double was, double now) {
        Animation animation = Animation.of(design.tubes().get(index));
        Effect effect = animation.effect();
        if (effect == Effect.STEADY || Effects.alongTube(effect)) {
            return effect != Effect.STEADY;
        }
        long seed = Effects.seed(0, index);
        return Effects.at(animation, was, seed, 0, 0) != Effects.at(animation, now, seed, 0, 0);
    }

    /**
     * Where the tubes differ in one tube alone, at the same place in both, and in its points' places or sharpness
     * alone, as many of them: its place; -1 otherwise. The tubes painted after it still are, so only its own path
     * changes the picture.
     */
    private static int reshaped(List<Tube> from, List<Tube> to) {
        if (from.size() != to.size()) {
            return -1;
        }
        int[] differ = IntStream.range(0, from.size()).filter(i -> !from.get(i).equals(to.get(i))).toArray();
        if (differ.length != 1) {
            return -1;
        }
        Tube was = from.get(differ[0]);
        Tube now = to.get(differ[0]);
        boolean reshaped = was.points().size() == now.points().size() && was.withPoints(now.points()).equals(now);
        return reshaped ? differ[0] : -1;
    }

    // Adds the boxes round the pieces of a tube's path that its changed points shape, as they ran and as they run.
    private void boxesOfReshaping(Tube was, Tube now, List<int[]> boxes) {
        double reach = reach(was);
        int[] pieces = IntStream.range(0, was.points().size())
            .filter(point -> !was.points().get(point).equals(now.points().get(point)))
            .flatMap(point -> TubePath.shapedBy(was, point).stream().mapToInt(Integer::intValue)).distinct().toArray();
        for (int piece : pieces) {
            boxes.add(boxAround(TubePath.piece(was, piece, TRACED), reach));
            boxes.add(boxAround(TubePath.piece(now, piece, TRACED), reach));
        }
    }

    private void paintWhole(Design next) {
        design = next;
        width = next.pixelsAcross() * SCALE;
        height = next.pixelsUp() * SCALE;
        pixels = new int[width * height];
        paintWithin(List.of(new int[] {0, 0, width, height}));
    }

    // The tubes of one list not in the other, counted, so a tube drawn twice and taken away once is one.
    private static List<Tube> changed(List<Tube> from, List<Tube> to) {
        Map<Tube, Integer> left = new HashMap<>();
        to.forEach(tube -> left.merge(tube, 1, Integer::sum));
        List<Tube> gone = new ArrayList<>();
        for (Tube tube : from) {
            int kept = left.getOrDefault(tube, 0);
            left.put(tube, kept - 1);
            if (kept <= 0) {
                gone.add(tube);
            }
        }
        return gone;
    }

    // Paints again every texel within the boxes, as x0, y0, x1, y1 in texels, x1 and y1 past the box; how many.
    private int paintWithin(List<int[]> boxes) {
        boolean[] dirty = new boolean[width * height];
        int[] bounds = {width, height, 0, 0};
        int written = 0;
        int behind = design.backing() == Backing.BOARD ? TubeLook.BOARD_COLOR : WALL;
        if (crossed != design) {
            crossings = Crossings.withoutClashes(design);
            panel = design.backing() == Backing.ACRYLIC ? AcrylicPanel.of(design) : null;
            crossed = design;
            traced.clear();
        }
        for (int[] box : boxes) {
            written += mark(box, dirty, bounds, behind);
        }
        for (int index = 0; index < design.tubes().size(); index++) {
            Tube tube = design.tubes().get(index);
            int[] box = within(boxOf(tube), bounds);
            if (box[0] < box[2] && box[1] < box[3]) {
                paintTube(tube, index, box, dirty);
            }
        }
        return written;
    }

    // Marks a box's texels to paint, set to what stands behind, and grows the bounds round it; how many it marked.
    private int mark(int[] box, boolean[] dirty, int[] bounds, int behind) {
        int[] held = within(box, new int[] {0, 0, width, height});
        int marked = 0;
        for (int y = held[1]; y < held[3]; y++) {
            for (int x = held[0]; x < held[2]; x++) {
                marked += dirty[y * width + x] ? 0 : 1;
                dirty[y * width + x] = true;
                pixels[y * width + x] = panel == null ? behind : onPanel(x / SCALE, height / SCALE - 1 - y / SCALE);
            }
        }
        bounds[0] = Math.min(bounds[0], held[0]);
        bounds[1] = Math.min(bounds[1], held[1]);
        bounds[2] = Math.max(bounds[2], held[2]);
        bounds[3] = Math.max(bounds[3], held[3]);
        return marked;
    }

    // What stands behind the tubes at a pixel of an acrylic sign: its panel, its edge, or the wall round it.
    private int onPanel(int x, int y) {
        if (!panel.has(x, y)) {
            return WALL;
        }
        boolean edge = !panel.has(x - 1, y) || !panel.has(x + 1, y) || !panel.has(x, y - 1) || !panel.has(x, y + 1);
        return edge ? ACRYLIC_EDGE : ACRYLIC;
    }

    private static int[] within(int[] box, int[] bounds) {
        return new int[] {Math.max(box[0], bounds[0]), Math.max(box[1], bounds[1]), Math.min(box[2], bounds[2]),
            Math.min(box[3], bounds[3])};
    }

    // The texels a tube paints, as x0, y0, x1, y1: round its curve, as far as its glow reaches, held to the picture.
    private int[] boxOf(Tube tube) {
        return boxAround(TubePath.sample(tube, TRACED), reach(tube));
    }

    // The texels round a polyline as far as a reach, as x0, y0, x1, y1, held to the picture.
    private int[] boxAround(float[] path, double reach) {
        double least = Double.MAX_VALUE;
        double most = -Double.MAX_VALUE;
        double lowest = Double.MAX_VALUE;
        double highest = -Double.MAX_VALUE;
        for (int i = 0; i < path.length; i += 2) {
            least = Math.min(least, path[i]);
            most = Math.max(most, path[i]);
            lowest = Math.min(lowest, path[i + 1]);
            highest = Math.max(highest, path[i + 1]);
        }
        int up = design.pixelsUp();
        return within(new int[] {(int) Math.floor((least - reach) * SCALE) - 1,
            (int) Math.floor((up - highest - reach) * SCALE) - 1, (int) Math.ceil((most + reach) * SCALE) + 1,
            (int) Math.ceil((up - lowest + reach) * SCALE) + 1}, new int[] {0, 0, width, height});
    }

    private double reach(Tube tube) {
        return tube.thickness().pixels() / 2 + (tight ? TubeLook.TIGHT_GLOW : TubeLook.GLOW);
    }

    // Paints a tube, at its place among the design's, over the marked texels within a box, from each texel's distance
    // to its curve, its sharp corners bent round as a hung sign's are, those within its reach, as bright as its effect
    // has it there now: for an effect that varies along a tube, as bright as the place along it nearest the texel is,
    // measured along the curve as it was, where its crossings were found.
    private void paintTube(Tube tube, int index, int[] box, boolean[] dirty) {
        int across = box[2] - box[0];
        float[] distance = new float[across * (box[3] - box[1])];
        Arrays.fill(distance, Float.MAX_VALUE);
        TubePath.Rounded rounded = TubePath.roundedAlong(TubePath.sample(tube, TRACED), tube.closed(),
            tube.thickness().pixels() / 2);
        float[] path = rounded.path();
        float[] along = rounded.along();
        float length = along[along.length - 1] - along[0];
        float[] shares = Effects.alongTube(tube.effect()) ? new float[distance.length] : null;
        float[] offsets = new float[2 * distance.length];
        int samples = path.length / 2;
        int pieces = tube.closed() ? samples : samples - 1;
        double reach = reach(tube);
        List<Behind> behind = behind(index);
        for (int i = 0; i < pieces; i++) {
            int j = (i + 1) % samples;
            nearer(new Piece(path[2 * i], path[2 * i + 1], path[2 * j], path[2 * j + 1], along[i] / length,
                along[i + 1] / length), reach, box, new Nearest(distance, offsets, shares,
                skipped(behind, along[i], along[i + 1])));
        }
        int rgb = tube.color() & 0xFFFFFF;
        Look look = new Look(rgb, TubeLook.core(rgb), tube.thickness().pixels() / 2);
        Grid light = light(path, tube.closed(), look.glass(), box);
        long seed = Effects.seed(0, index);
        Animation animation = Animation.of(tube);
        float whole = Effects.at(animation, ticks, seed, 0, length);
        boolean[] away = cutAway(cuts(index), box);
        int up = design.pixelsUp();
        for (int i = 0; i < distance.length; i++) {
            int at = (box[1] + i / across) * width + box[0] + i % across;
            float brightness = shares == null ? whole : Effects.at(animation, ticks, seed, shares[i], length);
            boolean shown = dirty[at] && distance[i] < reach * reach && !away[i];
            float glow = GlowField.opacity(light.at((box[0] + i % across + 0.5F) / SCALE,
                up - (box[1] + i / across + 0.5F) / SCALE));
            pixels[at] = shown
                ? lit(pixels[at], look, offsets[2 * i], offsets[2 * i + 1], glow, brightness) : pixels[at];
        }
    }

    // The light a tube, along its path in pixels, of a glass's radius, casts over a box of texels, summed at points
    // LIGHT_STEP pixels apart: as a hung sign casts it, or its tight halo alone.
    private Grid light(float[] path, boolean closed, float glass, int[] box) {
        int up = design.pixelsUp();
        float[] pixelBox = {(float) box[0] / SCALE, up - (float) box[3] / SCALE, (float) box[2] / SCALE,
            up - (float) box[1] / SCALE};
        Grid grid = Grid.around(pixelBox, LIGHT_STEP, LIGHT_STEP);
        (tight ? GlowField.TIGHT : GlowField.WHOLE).add(path, closed, glass, grid);
        return grid;
    }

    /** A stretch of a tube in front of one crossing behind it, and how far from it the tube behind is left out. */
    private record Cut(Piece piece, double reach) {
        // Whether a place, in pixels, lies within the cut's reach of its stretch.
        boolean covers(double x, double y) {
            double t = piece.nearest(x, y);
            double ox = x - piece.ax() - t * (piece.bx() - piece.ax());
            double oy = y - piece.ay() - t * (piece.by() - piece.ay());
            return ox * ox + oy * oy < reach * reach;
        }
    }

    // Which texels of a box, row by row from its top, lie within a cut's reach, their middles tried: those round each
    // cut alone gone over, so it costs as much as the cuts are many, not as much again for each texel.
    private boolean[] cutAway(List<Cut> cuts, int[] box) {
        boolean[] away = new boolean[(box[2] - box[0]) * (box[3] - box[1])];
        for (Cut cut : cuts) {
            cutRound(cut, box, away);
        }
        return away;
    }

    // Marks the texels of a box within a cut's reach.
    private void cutRound(Cut cut, int[] box, boolean[] away) {
        Piece piece = cut.piece();
        int up = design.pixelsUp();
        int x0 = Math.max(box[0], (int) Math.floor((Math.min(piece.ax(), piece.bx()) - cut.reach()) * SCALE));
        int x1 = Math.min(box[2], (int) Math.ceil((Math.max(piece.ax(), piece.bx()) + cut.reach()) * SCALE));
        int y0 = Math.max(box[1], (int) Math.floor((up - Math.max(piece.ay(), piece.by()) - cut.reach()) * SCALE));
        int y1 = Math.min(box[3], (int) Math.ceil((up - Math.min(piece.ay(), piece.by()) + cut.reach()) * SCALE));
        int across = box[2] - box[0];
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int at = (y - box[1]) * across + x - box[0];
                away[at] = away[at] || cut.covers((x + 0.5) / SCALE, up - (y + 0.5) / SCALE);
            }
        }
    }

    // The stretches of the other tubes a tube crosses behind, near each crossing; where it crosses itself, its earlier
    // pass is left out as its pieces are gone over (behind).
    private List<Cut> cuts(int index) {
        List<Cut> cuts = new ArrayList<>();
        for (Crossing crossing : crossings.under(index)) {
            cuts.addAll(crossing.over() == index ? List.of() : cutsAt(crossing));
        }
        return cuts;
    }

    /**
     * Where a tube crosses itself: its earlier pass, from one length along it to another, left out within the cuts of
     * its later pass, which lies about a length along it.
     */
    private record Behind(float from, float to, float later, List<Cut> cuts) {
        // The cuts a piece of the tube, from one length along it to another, is left out within: only a piece of the
        // earlier pass, and none near the later too, as a tight loop's two passes may be.
        List<Cut> of(float start, float end) {
            boolean earlier = end >= from && start <= to;
            boolean near = end >= later - NEAR_CROSSING && start <= later + NEAR_CROSSING;
            return earlier && !near ? cuts : List.of();
        }
    }

    // Each place a tube crosses itself, the earlier pass behind the later.
    private List<Behind> behind(int index) {
        return crossings.under(index).stream().filter(crossing -> crossing.over() == index)
            .map(crossing -> new Behind((float) (crossing.underAlong() - NEAR_CROSSING),
                (float) (crossing.underAlong() + NEAR_CROSSING), crossing.overAlong(), cutsAt(crossing))).toList();
    }

    // The cuts a piece of a tube, from one length along it to another, is left out within, where it crosses itself.
    private static List<Cut> skipped(List<Behind> behind, float start, float end) {
        return behind.isEmpty() ? List.of() : behind.stream().flatMap(at -> at.of(start, end).stream()).toList();
    }

    // The stretch of the tube in front at a crossing, within NEAR_CROSSING along it either way: its pieces from the
    // last starting before that stretch, found by halving, to the last starting within it.
    private List<Cut> cutsAt(Crossing crossing) {
        Tube over = design.tubes().get(crossing.over());
        float[][] followed = traced.computeIfAbsent(crossing.over(), this::followed);
        float[] path = followed[0];
        float[] along = followed[1];
        int samples = path.length / 2;
        int pieces = over.closed() ? samples : samples - 1;
        double reach = over.thickness().pixels() / 2 + GAP;
        int found = Arrays.binarySearch(along, 0, pieces, (float) (crossing.overAlong() - NEAR_CROSSING));
        List<Cut> cuts = new ArrayList<>();
        for (int i = Math.max(0, (found < 0 ? -found - 1 : found) - 1); i < pieces; i++) {
            int j = (i + 1) % samples;
            if (along[i] > crossing.overAlong() + NEAR_CROSSING) {
                break;
            }
            boolean near = along[i + 1] >= crossing.overAlong() - NEAR_CROSSING;
            cuts.addAll(!near ? List.of() : List.of(new Cut(new Piece(path[2 * i], path[2 * i + 1], path[2 * j],
                path[2 * j + 1], 0, 0), reach)));
        }
        return cuts;
    }

    // A tube's curve followed, and how far along it each sample lies.
    private float[][] followed(int index) {
        Tube tube = design.tubes().get(index);
        float[] path = TubePath.sample(tube, TRACED);
        return new float[][] {path, TubePath.along(path, tube.closed())};
    }

    // Whether a place, in pixels, lies within any cut's reach of its stretch.
    private static boolean cut(List<Cut> cuts, double x, double y) {
        for (Cut cut : cuts) {
            if (cut.covers(x, y)) {
                return true;
            }
        }
        return false;
    }

    /**
     * A texel's color with a tube painted over it, so far right and up of the nearest place on the tube's curve, in
     * pixels, as bright as its effect has it there, in the order the world draws it: its glow over what is behind, as
     * opaque as given ({@link GlowField#opacity}), faded by the brightness; its core, and its glass over it, round as
     * {@link TubeLook#glass} shades it where it faces there, lit or unlit as bright as it is, both dulled by it ({@link
     * TubeLook#dimmed}). Each edge is softened across a texel.
     */
    static int lit(int behind, Look look, double right, double up, float glow, float brightness) {
        int rgb = look.rgb();
        float glass = look.glass();
        double distance = Math.hypot(right, up);
        int out = over(behind, rgb, glow * brightness);
        if (distance >= glass + 0.5 / SCALE) {
            return out;
        }
        out = over(out, TubeLook.dimmed(look.core(), brightness), covered(glass * TubeLook.CORE, distance));
        double across = Math.min(1, distance / glass);
        double sideways = distance == 0 ? 0 : across / distance;
        int shaded = TubeLook.glass(rgb, (float) (right * sideways), (float) (up * sideways),
            (float) Math.sqrt(1 - across * across), brightness);
        return over(out, TubeLook.dimmed(shaded, brightness), (shaded >>> 24) / 255.0 * covered(glass, distance));
    }

    /** A tube as painted: its color and its core's, as RGB, and its glass's radius, in pixels. */
    record Look(int rgb, int core, float glass) {
    }

    // How much of a texel a disc's edge covers, at a distance from its middle, softened across a texel.
    private static double covered(double radius, double distance) {
        return Math.max(0, Math.min(1, (radius - distance) * SCALE + 0.5));
    }

    // A color laid over an opaque one, as RGB, as opaque as a share.
    private static int over(int behind, int rgb, double share) {
        if (share <= 0) {
            return behind;
        }
        int r = mix(behind >> 16 & 0xFF, rgb >> 16 & 0xFF, share);
        int g = mix(behind >> 8 & 0xFF, rgb >> 8 & 0xFF, share);
        int b = mix(behind & 0xFF, rgb & 0xFF, share);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int mix(int from, int to, double share) {
        return (int) (from + (to - from) * share + 0.5);
    }

    /**
     * A piece of a tube's curve, from one place to another, in pixels, and how far along the tube each lies, as a share
     * of its length.
     */
    private record Piece(double ax, double ay, double bx, double by, float from, float to) {
        // How far along the piece the place on it nearest a point lies, from 0 at its start to 1 at its end.
        double nearest(double x, double y) {
            double dx = bx - ax;
            double dy = by - ay;
            double length = dx * dx + dy * dy;
            return length == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
        }
    }

    /**
     * What is kept of each texel within a box as a tube's curve is gone over: its squared distance to the nearest place
     * on the curve so far, how far right and up of that place it lies, and, where kept, how far along the tube the
     * place lies, as a share of its length; and the cuts within which the piece gone over leaves texels be.
     */
    private record Nearest(float[] distance, float[] offsets, float[] shares, List<Cut> skip) {
    }

    // Lowers each texel's squared distance within a box to that to a piece of the curve, row by row, only across the
    // texels of each row within reach of the piece: those beside the part of it within reach of the row; and keeps
    // where the place nearest it lies.
    private void nearer(Piece piece, double reach, int[] box, Nearest nearest) {
        double ax = piece.ax();
        double ay = piece.ay();
        double bx = piece.bx();
        double by = piece.by();
        int up = design.pixelsUp();
        int y0 = Math.max(box[1], (int) Math.floor((up - Math.max(ay, by) - reach) * SCALE));
        int y1 = Math.min(box[3], (int) Math.ceil((up - Math.min(ay, by) + reach) * SCALE));
        for (int y = y0; y < y1; y++) {
            double gy = up - (y + 0.5) / SCALE;
            double[] span = within(ay, by, gy, reach);
            if (span == null) {
                continue;
            }
            double from = ax + (bx - ax) * span[0];
            double to = ax + (bx - ax) * span[1];
            int x0 = Math.max(box[0], (int) Math.floor((Math.min(from, to) - reach) * SCALE));
            int x1 = Math.min(box[2], (int) Math.ceil((Math.max(from, to) + reach) * SCALE));
            int row = (y - box[1]) * (box[2] - box[0]) - box[0];
            for (int x = x0; x < x1; x++) {
                closer(piece, (x + 0.5) / SCALE, gy, row + x, nearest);
            }
        }
    }

    // The part of a piece, as a share along it from its start to its end, within a reach of a row's height; null for
    // none.
    private static double[] within(double ay, double by, double gy, double reach) {
        double dy = by - ay;
        if (dy == 0) {
            return Math.abs(ay - gy) <= reach ? new double[] {0, 1} : null;
        }
        double one = (gy - reach - ay) / dy;
        double other = (gy + reach - ay) / dy;
        double from = Math.max(0, Math.min(one, other));
        double to = Math.min(1, Math.max(one, other));
        return from <= to ? new double[] {from, to} : null;
    }

    // Lowers a texel's squared distance to how far a place lies from a piece, squared, where it lies nearer, keeping
    // how far right and up of the place on the piece nearest it the texel lies and, where shares are kept, how far
    // along the tube that place lies.
    private static void closer(Piece piece, double x, double y, int at, Nearest nearest) {
        if (!nearest.skip().isEmpty() && cut(nearest.skip(), x, y)) {
            return;
        }
        double t = piece.nearest(x, y);
        double ox = x - piece.ax() - t * (piece.bx() - piece.ax());
        double oy = y - piece.ay() - t * (piece.by() - piece.ay());
        float squared = (float) (ox * ox + oy * oy);
        if (squared < nearest.distance()[at]) {
            nearest.distance()[at] = squared;
            nearest.offsets()[2 * at] = (float) ox;
            nearest.offsets()[2 * at + 1] = (float) oy;
            if (nearest.shares() != null) {
                nearest.shares()[at] = (float) (piece.from() + (piece.to() - piece.from()) * t);
            }
        }
    }
}
