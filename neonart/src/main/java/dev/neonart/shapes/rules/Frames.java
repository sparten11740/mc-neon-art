package dev.neonart.shapes.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Frames laid round a whole sign (docs/backlog/23-sign-frames.md): tubes following the sign's rectangle {@link #INSET}
 * in from its edges, their pattern the same size on every side of every size of sign, unlike a Frames shape dragged to
 * the sign's size, whose details stretch with it. A pattern repeats every {@link #REPEAT} pixels, crest to crest, two
 * repeats a block, so every side holds a whole number of them: a wave ends each side on an outward crest a corner's
 * two sides share, a zigzag turns each corner square and a scallop sweeps round it. Every style but dashed is one
 * closed loop within a tube's points, laid counterclockwise from the bottom side, as {@link #ROUNDED}'s matches the
 * templates' rounded frames; the same style at the same size is always the same tubes, so a frame can be found again
 * by its points.
 */
public final class Frames {
    /** How far in from the sign's edges a frame's outer edge lies, in pixels, clear of the edge for its glow. */
    public static final int INSET = 2;
    /** How long a pattern's repeat is, crest to crest, in pixels: two a block. */
    public static final int REPEAT = 8;
    /** How far in from its outer edge a pattern swings, in pixels, where the glass is thin enough for it. */
    public static final int SWING = 4;
    // How far a rounded corner's straight sides stop short of the corner, in pixels, as the shapes panel's do.
    private static final int CORNER = 3;
    // How far in a deco corner steps, in pixels, both ways.
    private static final int STEP = 3;
    // How far in the double frame's inner loop lies from its outer one, in pixels.
    private static final int DOUBLED = 4;
    // A dashed frame's dashes and the gaps between them, in pixels, and each corner's arms: a dash and a gap a block.
    private static final int DASH = 12;
    private static final int GAP = 4;
    private static final int ARM = 4;

    /** A frame's look, in the order the designer offers them. */
    public enum Style {
        STRAIGHT,
        ROUNDED,
        DOUBLE,
        WAVY,
        ZIGZAG,
        SCALLOPED,
        DASHED,
        DECO
    }

    private Frames() {
    }

    /**
     * The tubes a frame of a style makes round a sign so many blocks across and up, steady, in a color and thickness:
     * one closed loop, or two for {@link Style#DOUBLE}, or a corner and dashes for {@link Style#DASHED}.
     */
    public static List<Tube> laid(Style style, int across, int up, int color, Thickness thickness) {
        int right = across * Limits.PIXELS - INSET;
        int top = up * Limits.PIXELS - INSET;
        List<Tube> tubes = switch (style) {
            case STRAIGHT -> List.of(Tube.loop(color, box(INSET, INSET, right, top)));
            case ROUNDED -> List.of(rounded(color, INSET, INSET, right, top));
            case DOUBLE -> List.of(Tube.loop(color, box(INSET, INSET, right, top)),
                Tube.loop(color, box(INSET + DOUBLED, INSET + DOUBLED, right - DOUBLED, top - DOUBLED)));
            case WAVY -> List.of(Tube.loop(color, FramePatterns.waves(across, up, swing(thickness))));
            case ZIGZAG -> List.of(Tube.loop(color, FramePatterns.zigzags(across, up, SWING)));
            case SCALLOPED -> List.of(Tube.loop(color, FramePatterns.scallops(across, up)));
            case DASHED -> dashed(color, right, top);
            case DECO -> List.of(Tube.loop(color, deco(INSET, INSET, right, top)));
        };
        return tubes.stream().map(tube -> tube.withThickness(thickness)).toList();
    }

    /**
     * Whether a style's pattern shows round a sign so many blocks across and up: a repeating or stepped style's does
     * not round a single block, where each side holds one crest or step and it lays a plain loop, or a cross.
     */
    public static boolean shows(Style style, int across, int up) {
        boolean patterned = style == Style.WAVY || style == Style.ZIGZAG || style == Style.SCALLOPED
            || style == Style.DECO;
        return !patterned || across > 1 || up > 1;
    }

    /** Whether a style's points differ with the glass, as a wave swings less the bolder its glass. */
    public static boolean swings(Style style) {
        return style == Style.WAVY;
    }

    /**
     * A rectangle's loop with its corners rounded as the shapes panel's rounded rectangle's are, between a left,
     * bottom, right and top, from the bottom side's left end counterclockwise.
     */
    public static Tube rounded(int color, int left, int bottom, int right, int top) {
        return Tube.loop(color, List.of(Point.sharp(left + CORNER, bottom), Point.sharp(right - CORNER, bottom),
            Point.smooth(right - 1, bottom + 1), Point.sharp(right, bottom + CORNER), Point.sharp(right, top - CORNER),
            Point.smooth(right - 1, top - 1), Point.sharp(right - CORNER, top), Point.sharp(left + CORNER, top),
            Point.smooth(left + 1, top - 1), Point.sharp(left, top - CORNER), Point.sharp(left, bottom + CORNER),
            Point.smooth(left + 1, bottom + 1)));
    }

    /**
     * How far a wave swings in glass of a thickness, in pixels: the most whose crests bend round no tighter than half
     * the glass is wide, so the glass never folds on a crest's inner side.
     */
    public static int swing(Thickness thickness) {
        return switch (thickness) {
            case THIN -> SWING;
            case REGULAR -> SWING - 1;
            case BOLD -> SWING - 2;
        };
    }

    // A rectangle's sharp corners, from its bottom left counterclockwise.
    private static List<Point> box(int left, int bottom, int right, int top) {
        return List.of(Point.sharp(left, bottom), Point.sharp(right, bottom), Point.sharp(right, top),
            Point.sharp(left, top));
    }

    // A rectangle stepped in at each corner, from the bottom side's left end counterclockwise.
    private static List<Point> deco(int left, int bottom, int right, int top) {
        return List.of(Point.sharp(left + STEP, bottom), Point.sharp(right - STEP, bottom),
            Point.sharp(right - STEP, bottom + STEP), Point.sharp(right, bottom + STEP), Point.sharp(right, top - STEP),
            Point.sharp(right - STEP, top - STEP), Point.sharp(right - STEP, top), Point.sharp(left + STEP, top),
            Point.sharp(left + STEP, top - STEP), Point.sharp(left, top - STEP), Point.sharp(left, bottom + STEP),
            Point.sharp(left + STEP, bottom + STEP));
    }

    // A dashed frame: an L at each corner, its arms ARM long, then the dashes, a block apart, a gap GAP long either
    // side of each, taken a side at a time round the sign and each side's from its middle out, so the lights picked
    // among dashes alike lie on every side, its middle first.
    private static List<Tube> dashed(int color, int right, int top) {
        List<Tube> tubes = new ArrayList<>(List.of(
            corner(color, INSET, INSET + ARM, INSET, INSET, INSET + ARM, INSET),
            corner(color, right - ARM, INSET, right, INSET, right, INSET + ARM),
            corner(color, right, top - ARM, right, top, right - ARM, top),
            corner(color, INSET + ARM, top, INSET, top, INSET, top - ARM)));
        List<List<Tube>> sides = List.of(dashes(color, right, (at, to) -> line(at, INSET, to, INSET)),
            dashes(color, top, (at, to) -> line(right, at, right, to)),
            dashes(color, right, (at, to) -> line(right - at + INSET, top, right - to + INSET, top)),
            dashes(color, top, (at, to) -> line(INSET, top - at + INSET, INSET, top - to + INSET)));
        int most = sides.stream().mapToInt(List::size).max().orElse(0);
        for (int dash = 0; dash < most; dash++) {
            int at = dash;
            sides.stream().filter(side -> at < side.size()).map(side -> side.get(at)).forEach(tubes::add);
        }
        return tubes;
    }

    // A corner's L, from one arm's end through the corner to the other's.
    private static Tube corner(int color, int x1, int y1, int x2, int y2, int x3, int y3) {
        return Tube.open(color, List.of(Point.sharp(x1, y1), Point.sharp(x2, y2), Point.sharp(x3, y3)));
    }

    // A side's dashes, laid along it counterclockwise by how far along they start and end, the side running from INSET
    // to an end: between the corners' arms, a gap at either end of each, taken from its middle out, so the lights
    // picked among them light each side's middle first.
    private static List<Tube> dashes(int color, int end, BiFunction<Integer, Integer, List<Point>> along) {
        List<Integer> starts = new ArrayList<>();
        for (int at = INSET + ARM + GAP; at + DASH <= end - ARM - GAP; at += DASH + GAP) {
            starts.add(at);
        }
        double middle = (INSET + end) / 2.0;
        return starts.stream().sorted(Comparator.comparingDouble(at -> Math.abs(at + DASH / 2.0 - middle)))
            .map(at -> Tube.open(color, along.apply(at, at + DASH))).toList();
    }

    // A straight dash's two ends.
    private static List<Point> line(int x1, int y1, int x2, int y2) {
        return List.of(Point.sharp(x1, y1), Point.sharp(x2, y2));
    }
}
