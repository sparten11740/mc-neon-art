package dev.neonart.lettering.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.TubeFont.Glyph;
import dev.neonart.shapes.rules.Strokes;
import dev.neonart.shapes.rules.Strokes.Key;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * A line of text set in a {@link Style} at a height, as tubes on a design's grid: its capitals so many pixels high, the
 * line's top left at a place. In the Tube style ({@link TubeFont}), each glyph is a whole number of pixels wide (an
 * even one where it is on the font's grid), its key points scaled between its edges as {@link Strokes#scaled} snaps
 * them, so a glyph comes out the same, and as symmetric as it is drawn, wherever it stands; the glyphs are spaced by
 * their widths and a gap, in whole pixels. Only a glyph's points on the line's top or baseline land on them, and no
 * corner on them is pointed, so every glyph stands between the lines, its glass reaching them as an E's does. The
 * Script style bends a single-line script font ({@link StrokeFont}), its strokes welded into one tube wherever they
 * meet, as a word's letters join. A line is set whole or not at all: one reaching past the grid, or past a design's
 * limits, is refused.
 */
public final class Lettering {
    /** The heights a line is set at, in pixels: from 4 to a whole block and on to the most a sign is high. */
    public static final List<Integer> HEIGHTS = List.of(4, 6, 8, 10, 12, 16, 20, 24, 32, 40, 48, 64, 80, 96);

    // The smallest height a Script line is set at, in pixels: Hershey Script still reads there, two blocks' lettering
    // at a block and a half.
    private static final int SCRIPT_SMALLEST = 24;

    private Lettering() {
    }

    /** The Script style's font, read once a line is first set in it. */
    private static final class Script {
        static final StrokeFont FONT = StrokeFont.load("script");
    }

    /** A style a line is set in. */
    public enum Style {
        /** Rounded single-line capitals, as a neon bender bends them ({@link TubeFont}). */
        TUBE,
        /** Joined-up script from a single-line font, Hershey Script, welded where it joins ({@link StrokeFont}). */
        SCRIPT;

        /** The smallest height, in pixels, a line in the style is set at: below it its strokes crowd. */
        public int smallest() {
            return this == SCRIPT ? SCRIPT_SMALLEST : HEIGHTS.get(0);
        }
    }

    /** As {@link #stepped(int, int)}, kept at or above a style's smallest height. */
    public static int stepped(Style style, int height, int steps) {
        return Math.max(style.smallest(), stepped(height, steps));
    }

    /**
     * The height so many steps of {@link #HEIGHTS} up from one, down for steps below none, kept within them: from a
     * height between steps, a step up is the one above it and a step down the one below.
     */
    public static int stepped(int height, int steps) {
        int found = Collections.binarySearch(HEIGHTS, height);
        int at = found >= 0 ? found + steps : -found - 1 + (steps > 0 ? steps - 1 : steps);
        return HEIGHTS.get(Math.clamp(at, 0, HEIGHTS.size() - 1));
    }

    /** How far apart lines set at a height stand, top to top, in pixels: their height and a third of it between. */
    public static int leading(int height) {
        return height + Math.round(height / 3F);
    }

    /**
     * How far apart lines set in a style at a height stand, top to top, in pixels: as {@link #leading(int)} in the
     * Tube style, whose tails reach a sixth of the height below the baseline, a sixth clear of the next line's tops;
     * in Script, the height and its descenders' depth, a quarter of the height clear of the next line's capitals, as
     * its tallest marks, a slash's or a bracket's, stand a fifth of the height over them.
     */
    public static int leading(Style style, int height) {
        return style == Style.SCRIPT ? height + depth(style, height) + Math.round(height / 4F) : leading(height);
    }

    /**
     * How far below the baseline a style's letters reach set at a height, in pixels: none in the Tube style, whose
     * capitals stand on it; in Script, its descenders' depth, a g's or a y's.
     */
    public static int depth(Style style, int height) {
        return style == Style.SCRIPT ? (int) Math.round(Script.FONT.depth() * height) : 0;
    }

    /**
     * How far right of a line's left the caret stands after so many of its characters, set in a style at a height, in
     * pixels: in the Tube style, at the left for none, else in the middle of the gap after the glyph before it; in
     * Script, where the pen stands to write the next, from where the line's pen starts ({@link StrokeFont#indent}).
     */
    public static double caret(Style style, String line, int column, int height) {
        String before = line.substring(0, column);
        if (style == Style.SCRIPT) {
            return Script.FONT.indent(line, height) + Script.FONT.pen(before, height);
        }
        return before.isEmpty() ? 0 : advance(before, height) - gap(height) / 2.0;
    }

    /**
     * How far right of a line's left a glyph typed after it would stand, set at a height, in pixels: no way for no
     * line; for one, its glyphs' widths and the gap after each.
     */
    public static int advance(String line, int height) {
        double scale = (double) height / TubeFont.CAP;
        return TubeFont.glyphs(line).stream().mapToInt(glyph -> across(glyph.width(), scale) + gap(height)).sum();
    }

    /** The gap between glyphs set at a height, in pixels. */
    public static int gap(int height) {
        return pixels(TubeFont.GAP, (double) height / TubeFont.CAP);
    }

    /** What setting a line on a design comes to. */
    public enum Fit {
        /** The line is set. */
        SET,
        /** Nothing to set: no line typed, only spaces, or strokes too small for the pixels. */
        EMPTY,
        /** The line reaches past the design's grid. */
        OFF_GRID,
        /** The design has no room left for the line's tubes or points. */
        PAST_LIMITS,
        /** The line's glass would press into a tube already there further than a crossing would. */
        CLASHES
    }

    /**
     * A line to set, as typed, the capitals' height asked for in pixels, and its style: set at the height asked for,
     * raised to the style's smallest where that is larger, so a line taken to Script at 12 pixels is set at 24 and
     * comes back to 12 in the Tube style, unless the height is changed in Script.
     */
    public record Line(String text, int asked, Style style) {
        /** No line typed, its letters 12 pixels high, in the Tube style. */
        public static final Line NONE = new Line("", 12, Style.TUBE);

        /** The capitals' height the line is set at, in pixels: the height asked for, or the style's smallest. */
        public int height() {
            return Math.max(asked, style.smallest());
        }

        /** The line with other text typed. */
        public Line withText(String typed) {
            return new Line(typed, asked, style);
        }

        /** The line asked to be set at another height. */
        public Line withHeight(int height) {
            return new Line(text, height, style);
        }

        /** The line in another style, at the height asked for. */
        public Line inStyle(Style other) {
            return new Line(text, asked, other);
        }
    }

    /** The box a line's key points reach, in pixels on the grid: its left, bottom, right and top. */
    public record Bounds(int left, int bottom, int right, int top) {
    }

    /**
     * A run of a line's points placed, open or closed into a loop: a tube once its repeats are gone. Its places may lie
     * off the grid, below or left of it, for a line that would, until the line is found to fit.
     */
    record Placed(List<Spot> spots, boolean closed) {
        Placed {
            spots = List.copyOf(spots);
        }

        /** The run's points, on the grid. */
        List<Point> points() {
            return spots.stream().map(Spot::point).toList();
        }
    }

    /** A place a key point lands on, in pixels, which may lie off the grid; a sharp corner or a smooth bend. */
    record Spot(int x, int y, boolean sharp) {
        /** The point it is, on the grid. */
        Point point() {
            return new Point(x, y, sharp);
        }
    }

    /** A line laid out: each glyph with its left, in pixels; the pixels a grid step takes; the baseline and top. */
    private record Laid(List<Glyph> glyphs, List<Integer> lefts, double scale, int baseline, int top) {
        // A glyph's key point's place, x and y, snapped: off the grid where the line reaches past it. A point between
        // the lines stays off them where a pixel lies between: snapped onto a line, a dot's two points would fall on
        // one pixel, and a curve's point beside its peak would bend it past the line.
        int[] at(int glyph, Key key) {
            Glyph shape = glyphs.get(glyph);
            int left = lefts.get(glyph);
            int y = Strokes.scaled(key.y(), TubeFont.CAP, baseline, top);
            boolean between = key.y() > 0 && key.y() < TubeFont.CAP && top - baseline >= 2;
            return new int[] {Strokes.scaled(key.x(), shape.width(), left, left + across(shape.width(), scale)),
                between ? Math.clamp(y, baseline + 1, top - 1) : y};
        }

        Spot spot(int glyph, Key key) {
            int[] at = at(glyph, key);
            return new Spot(at[0], at[1], key.sharp());
        }
    }

    private static Laid laid(String line, int height, int x, int y) {
        double scale = (double) height / TubeFont.CAP;
        List<Glyph> glyphs = TubeFont.glyphs(line);
        List<Integer> lefts = new ArrayList<>();
        int left = x;
        for (Glyph glyph : glyphs) {
            lefts.add(left);
            left += across(glyph.width(), scale) + gap(height);
        }
        return new Laid(glyphs, lefts, scale, y - height, y);
    }

    // So many of the font's grid steps, in whole pixels.
    private static int pixels(int steps, double scale) {
        return (int) Math.round(steps * scale);
    }

    // A glyph's width in whole pixels: even where its width on the font's grid is, so a key point in its middle stays
    // on a pixel.
    private static int across(int steps, double scale) {
        return steps % 2 == 0 ? 2 * pixels(steps, scale / 2) : pixels(steps, scale);
    }

    /**
     * The box a line set at a height, its top left at x,y, reaches with its key points: none for a line with none, as
     * a blank one. It may reach off the grid, below or left of it, for a line that would.
     */
    public static Optional<Bounds> bounds(String line, int height, int x, int y) {
        return bounds(Style.TUBE, line, height, x, y);
    }

    /** As {@link #bounds(String, int, int, int)}, in a style. */
    public static Optional<Bounds> bounds(Style style, String line, int height, int x, int y) {
        return box(placed(style, line, height, x, y));
    }

    // The box placed points reach; none for none.
    private static Optional<Bounds> box(List<Placed> placed) {
        List<Spot> keys = placed.stream().flatMap(run -> run.spots().stream()).toList();
        if (keys.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Bounds(keys.stream().mapToInt(Spot::x).min().orElseThrow(),
            keys.stream().mapToInt(Spot::y).min().orElseThrow(), keys.stream().mapToInt(Spot::x).max().orElseThrow(),
            keys.stream().mapToInt(Spot::y).max().orElseThrow()));
    }

    // A line's points placed in a style, its top left at x,y.
    private static List<Placed> placed(Style style, String line, int height, int x, int y) {
        return style == Style.SCRIPT ? Script.FONT.placed(line, height, x, y) : placed(laid(line, height, x, y));
    }

    // A line laid out in the Tube style, each glyph's strokes placed.
    private static List<Placed> placed(Laid laid) {
        List<Placed> placed = new ArrayList<>();
        for (int i = 0; i < laid.glyphs().size(); i++) {
            int glyph = i;
            laid.glyphs().get(i).strokes().forEach(stroke -> placed.add(new Placed(stroke.keys().stream()
                .map(key -> laid.spot(glyph, key)).toList(), stroke.closed())));
        }
        return placed;
    }

    /**
     * Where a line set at a height, asked for with its top left at x,y, goes so its tubes keep within a design's grid:
     * moved by as little as brings its key points an inset in from the grid's sides, across and up, so no tube is cut
     * by an edge; onto the grid alone where it is too long for the inset; where asked for a line with no key points,
     * or one longer than the grid. As x and y, never below 0.
     */
    public static Point held(Design design, String line, int height, Point at, int inset) {
        return held(Style.TUBE, design, line, height, at, inset);
    }

    /** As {@link #held(Design, String, int, Point, int)}, in a style. */
    public static Point held(Style style, Design design, String line, int height, Point at, int inset) {
        Optional<Bounds> box = bounds(style, line, height, at.x(), at.y());
        if (box.isEmpty()) {
            return at;
        }
        int x = at.x() + inside(box.get().left(), box.get().right(), design.pixelsAcross(), inset);
        int y = at.y() + inside(box.get().bottom(), box.get().top(), design.pixelsUp(), inset);
        return new Point(Math.max(0, x), Math.max(0, y), at.sharp());
    }

    // How far a span from low to high moves to lie an inset in from 0 and the most; within them where it is too long
    // for the inset; not at all where it is longer than that.
    private static int inside(int low, int high, int most, int inset) {
        if (high - low > most) {
            return 0;
        }
        int keep = high - low <= most - 2 * inset ? inset : 0;
        return low < keep ? keep - low : Math.min(0, most - keep - high);
    }

    /** What setting a line at a height, its top left at x,y, on a design comes to. */
    public static Fit fit(Design design, String line, int height, int x, int y) {
        return fit(Style.TUBE, design, line, height, x, y);
    }

    /** As {@link #fit(Design, String, int, int, int)}, in a style. */
    public static Fit fit(Style style, Design design, String line, int height, int x, int y) {
        List<Placed> placed = placed(style, line, height, x, y);
        Optional<Bounds> box = box(placed);
        if (box.isPresent() && !within(box.get(), design)) {
            return Fit.OFF_GRID;
        }
        List<Tube> tubes = tubes(placed, 0, Thickness.REGULAR);
        if (tubes.isEmpty()) {
            return Fit.EMPTY;
        }
        int points = design.pointCount() + tubes.stream().mapToInt(tube -> tube.points().size()).sum();
        return design.tubes().size() + tubes.size() > Limits.MAX_TUBES || points > Limits.MAX_POINTS ? Fit.PAST_LIMITS
            : Fit.SET;
    }

    /**
     * The tubes a line makes set at a height, its top left at x,y, in a look, whether it fits a design or not: they
     * may reach past a grid's right or top and past a design's limits, but a glyph reaching below or left of the
     * grid's corner, where no point is, is left out.
     */
    public static List<Tube> drawn(String line, int height, int x, int y, int color, Thickness thickness) {
        return drawn(Style.TUBE, line, height, x, y, color, thickness);
    }

    /**
     * As {@link #drawn(String, int, int, int, int, Thickness)}, in a style: in Script, a run of joined letters
     * reaching below or left of the grid's corner is left out.
     */
    public static List<Tube> drawn(Style style, String line, int height, int x, int y, int color, Thickness thickness) {
        if (style == Style.SCRIPT) {
            return Script.FONT.placed(line, height, x, y).stream().filter(run -> run.spots().stream()
                .allMatch(spot -> spot.x() >= 0 && spot.y() >= 0)).flatMap(run -> tubes(List.of(run), color, thickness)
                .stream()).toList();
        }
        Laid laid = laid(line, height, x, y);
        List<Tube> tubes = new ArrayList<>();
        for (int i = 0; i < laid.glyphs().size(); i++) {
            int glyph = i;
            boolean placed = laid.glyphs().get(i).strokes().stream().flatMap(stroke -> stroke.keys().stream())
                .map(key -> laid.at(glyph, key)).allMatch(at -> at[0] >= 0 && at[1] >= 0);
            tubes.addAll(placed ? glyphTubes(laid, glyph, color, thickness) : List.of());
        }
        return tubes;
    }

    /**
     * The tubes a line makes set at a height, its top left at x,y, on a design, in a look: none unless it fits there,
     * as {@link #fit} tells.
     */
    public static List<Tube> set(Design design, String line, int height, int x, int y, int color, Thickness thickness) {
        return set(Style.TUBE, design, line, height, x, y, color, thickness);
    }

    /** As {@link #set(Design, String, int, int, int, int, Thickness)}, in a style. */
    public static List<Tube> set(Style style, Design design, String line, int height, int x, int y, int color,
        Thickness thickness) {
        return fit(style, design, line, height, x, y) == Fit.SET
            ? tubes(placed(style, line, height, x, y), color, thickness) : List.of();
    }

    private static boolean within(Bounds box, Design design) {
        return box.left() >= 0 && box.bottom() >= 0 && box.right() <= design.pixelsAcross()
            && box.top() <= design.pixelsUp();
    }

    // A line's tubes in a look, one for each run of points placed, its repeats gone, but a run too short for a tube:
    // none for a line reaching off the grid.
    private static List<Tube> tubes(List<Placed> placed, int color, Thickness thickness) {
        List<Tube> tubes = new ArrayList<>();
        boolean off = placed.stream().flatMap(run -> run.spots().stream())
            .anyMatch(spot -> spot.x() < 0 || spot.y() < 0);
        for (Placed run : off ? List.<Placed>of() : placed) {
            List<Point> points = Tube.withoutRepeats(run.points(), run.closed());
            if (points.size() >= (run.closed() ? Limits.MIN_LOOP_POINTS : Limits.MIN_TUBE_POINTS)) {
                tubes.add(new Tube(points, run.closed(), color, thickness, Effect.STEADY));
            }
        }
        return tubes;
    }

    // A glyph's tubes in a line laid out, in a look.
    private static List<Tube> glyphTubes(Laid laid, int glyph, int color, Thickness thickness) {
        return Strokes.placed(laid.glyphs().get(glyph).strokes(), key -> laid.spot(glyph, key).point(), color,
            thickness);
    }
}
