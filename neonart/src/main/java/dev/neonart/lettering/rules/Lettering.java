package dev.neonart.lettering.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.TubeFont.Glyph;
import dev.neonart.shapes.rules.Strokes;
import dev.neonart.shapes.rules.Strokes.Key;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * A line of text set in the {@link TubeFont} at a height, as tubes on a design's grid: its capitals so many pixels
 * high, the line's top left at a place. Each glyph is a whole number of pixels wide (an even one where it is on the
 * font's grid), its key points scaled between its edges as {@link Strokes#scaled} snaps them, so a glyph comes out the
 * same, and as symmetric as it is drawn, wherever it stands; the glyphs are spaced by their widths and a gap, in whole
 * pixels. A pointed glyph's sharp corners on the line's top and baseline overshoot them, so once bent round they stand
 * as tall as the rest. A line is set whole or not at all: one reaching past the grid, or past a design's limits, is
 * refused.
 */
public final class Lettering {
    /** The heights a line is set at, in pixels: from 4 to a whole block and on to the most a sign is high. */
    public static final List<Integer> HEIGHTS = List.of(4, 6, 8, 10, 12, 16, 20, 24, 32, 40, 48, 64, 80, 96);
    // The most whole pixels a pointed corner overshoots its line by: a bold tube's bend round its sharpest corner.
    private static final int MOST_OVERSHOOT = 6;
    // How many times each pointed corner is pushed again as its neighbors were: enough for an N's two to settle.
    private static final int OVERSHOOT_PASSES = 3;

    private Lettering() {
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

    /** A line to set, as typed, and its capitals' height in pixels. */
    public record Line(String text, int height) {
        /** No line typed, its letters 12 pixels high. */
        public static final Line NONE = new Line("", 12);
    }

    /** The box a line's key points reach, in pixels on the grid: its left, bottom, right and top. */
    public record Bounds(int left, int bottom, int right, int top) {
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

        Point place(int glyph, Key key) {
            int[] at = at(glyph, key);
            return new Point(at[0], at[1], key.sharp());
        }
    }

    private static Laid laid(String line, int height, int x, int y) {
        double scale = (double) height / TubeFont.CAP;
        List<Glyph> glyphs = TubeFont.glyphs(line);
        List<Integer> lefts = new ArrayList<>();
        int left = x;
        for (Glyph glyph : glyphs) {
            lefts.add(left);
            left += across(glyph.width(), scale) + pixels(TubeFont.GAP, scale);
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
        List<int[]> keys = keys(laid(line, height, x, y));
        if (keys.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Bounds(keys.stream().mapToInt(at -> at[0]).min().orElseThrow(),
            keys.stream().mapToInt(at -> at[1]).min().orElseThrow(), keys.stream().mapToInt(at -> at[0]).max()
            .orElseThrow(), keys.stream().mapToInt(at -> at[1]).max().orElseThrow()));
    }

    // Every key point of a line laid out, placed, as x and y.
    private static List<int[]> keys(Laid laid) {
        List<int[]> keys = new ArrayList<>();
        for (int i = 0; i < laid.glyphs().size(); i++) {
            int glyph = i;
            laid.glyphs().get(i).strokes().stream().flatMap(stroke -> stroke.keys().stream())
                .map(key -> laid.at(glyph, key)).forEach(keys::add);
        }
        return keys;
    }

    /**
     * Where a line set at a height, asked for with its top left at x,y, goes so its tubes keep within a design's grid:
     * moved by as little as brings its key points an inset in from the grid's sides, across and up, so no tube is cut
     * by an edge; onto the grid alone where it is too long for the inset; where asked for a line with no key points,
     * or one longer than the grid. As x and y, never below 0.
     */
    public static Point held(Design design, String line, int height, Point at, int inset) {
        Optional<Bounds> box = bounds(line, height, at.x(), at.y());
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
        Optional<Bounds> box = bounds(line, height, x, y);
        if (box.isPresent() && !within(box.get(), design)) {
            return Fit.OFF_GRID;
        }
        List<Tube> tubes = box.isEmpty() ? List.of() : tubes(laid(line, height, x, y), 0, Thickness.REGULAR,
            design.pixelsUp());
        if (tubes.isEmpty()) {
            return Fit.EMPTY;
        }
        int points = design.pointCount() + tubes.stream().mapToInt(tube -> tube.points().size()).sum();
        return design.tubes().size() + tubes.size() > Limits.MAX_TUBES || points > Limits.MAX_POINTS ? Fit.PAST_LIMITS
            : Fit.SET;
    }

    /**
     * The tubes a line makes set at a height, its top left at x,y, on a design, in a look: none unless it fits there,
     * as {@link #fit} tells.
     */
    public static List<Tube> set(Design design, String line, int height, int x, int y, int color, Thickness thickness) {
        return fit(design, line, height, x, y) == Fit.SET
            ? tubes(laid(line, height, x, y), color, thickness, design.pixelsUp()) : List.of();
    }

    private static boolean within(Bounds box, Design design) {
        return box.left() >= 0 && box.bottom() >= 0 && box.right() <= design.pixelsAcross()
            && box.top() <= design.pixelsUp();
    }

    // A line's tubes, each glyph's sharp corners on its top and baseline overshooting them, held to a grid so many
    // pixels up.
    private static List<Tube> tubes(Laid laid, int color, Thickness thickness, int up) {
        List<Tube> tubes = new ArrayList<>();
        for (int i = 0; i < laid.glyphs().size(); i++) {
            int glyph = i;
            Strokes.placed(laid.glyphs().get(i).strokes(), key -> laid.place(glyph, key), color, thickness).stream()
                .map(tube -> overshot(tube, laid.top(), laid.baseline(), up)).forEach(tubes::add);
        }
        return tubes;
    }

    /**
     * A glyph's tube with each sharp corner on the line's top or baseline whose lines both leave it inward pushed out
     * past the line by as many whole pixels as bring its axis, bent round as a hung sign bends it ({@link
     * TubePath#rounded}), nearest back onto the line: as type overshoots a pointed letter's apex, so an N, an M or a V
     * stands as tall as the letters round it. A corner along a bar on the line, as a Z's, is left, keeping the bar
     * level; none is pushed off a grid so many pixels up. Each corner is pushed again as its neighbors were, an N's
     * two along the one line between them, until it settles.
     */
    private static Tube overshot(Tube tube, int top, int baseline, int up) {
        List<Point> was = tube.points();
        List<Point> points = new ArrayList<>(was);
        float radius = tube.thickness().pixels() / 2;
        for (int pass = 0; pass < OVERSHOOT_PASSES; pass++) {
            for (int i = 0; i < points.size(); i++) {
                points.set(i, pushed(was, points, i, tube.closed(), radius, new int[] {top, baseline, up}));
            }
        }
        return new Tube(points, tube.closed(), tube.color(), tube.thickness(), tube.effect());
    }

    // A tube's point as it was, pushed out past the line it lay on as overshot has it, its neighbors where they are
    // now, the line's top, its baseline and the grid's height given; as it was where it was no such corner.
    private static Point pushed(List<Point> was, List<Point> points, int i, boolean closed, float radius,
        int[] lines) {
        int count = was.size();
        Point at = was.get(i);
        int way = at.y() == lines[0] ? 1 : at.y() == lines[1] ? -1 : 0;
        Point before = points.get(Math.floorMod(i - 1, count));
        Point after = points.get((i + 1) % count);
        boolean end = !closed && (i == 0 || i == count - 1);
        boolean inward = (was.get(Math.floorMod(i - 1, count)).y() - at.y()) * way < 0
            && (was.get((i + 1) % count).y() - at.y()) * way < 0;
        if (end || !at.sharp() || way == 0 || !inward) {
            return at;
        }
        int best = 0;
        double nearest = Double.MAX_VALUE;
        for (int push = 0; push <= MOST_OVERSHOOT && at.y() + way * push >= 0 && at.y() + way * push <= lines[2];
            push++) {
            float[] bent = TubePath.rounded(new float[] {before.x(), before.y(), at.x(), at.y() + way * push,
                after.x(), after.y()}, false, radius);
            double reach = -Double.MAX_VALUE;
            for (int y = 1; y < bent.length; y += 2) {
                reach = Math.max(reach, way * bent[y]);
            }
            double off = Math.abs(reach - way * at.y());
            best = off < nearest ? push : best;
            nearest = Math.min(nearest, off);
        }
        return new Point(at.x(), at.y() + way * best, true);
    }
}
