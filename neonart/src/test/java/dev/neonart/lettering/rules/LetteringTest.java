package dev.neonart.lettering.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering.Bounds;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.tube.rules.Crossings;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * A line set in the Tube style: its top left where it was put, its capitals the height asked for, its glyphs spaced by
 * their widths, each the same and as symmetric as drawn wherever it stands, in the look given; held in from the grid's
 * edges by an inset, so no tube is cut; refused whole where it reaches past the grid or the design's limits, and
 * nothing set for a blank line; its height stepped through the heights.
 */
class LetteringTest {
    private static final int PINK = 0xFF2D95;
    private static final Design WIDE = Design.blank(3, 1);
    private static final String GLYPHS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789&!?.,'\"-+#@$%:/()*\u2665";

    @Test
    void aLineLandsWithItsTopLeftWherePutAtItsHeight() {
        assertEquals(Optional.of(new Bounds(4, 2, 4 + 8 + 3 + 8, 14)), Lettering.bounds("LL", 12, 4, 14),
            "two Ls twelve high, eight across each and three apart, from 4,14 down");
        assertEquals(Optional.of(new Bounds(0, 0, 4, 6)), Lettering.bounds("L", 6, 0, 6), "half the size, half high");
        assertEquals(Optional.of(new Bounds(10, 0, 18, 12)), Lettering.bounds(" L", 12, 3, 12),
            "a space first, seven across with its gap");
        assertEquals(Optional.empty(), Lettering.bounds("  ", 12, 0, 12));
    }

    @Test
    void aLinesGlyphsAreSpacedByTheirWidths() {
        int wide = Lettering.bounds("MI", 12, 0, 12).orElseThrow().right();
        int narrow = Lettering.bounds("II", 12, 0, 12).orElseThrow().right();
        assertEquals(10 + 3 + 0, wide, "an M ten across, then an I");
        assertEquals(0 + 3 + 0, narrow, "an I takes no width but its gap");
    }

    @Test
    void aGlyphComesOutTheSameWhereverItStandsAndAsSymmetricAsDrawn() {
        Design large = Design.blank(8, 3);
        for (int height : List.of(6, 8, 10, 16, 20, 40)) {
            List<Tube> tubes = Lettering.set(large, "OOO", height, 0, height, PINK, Thickness.REGULAR);
            List<Integer> first = xs(tubes.get(0));
            for (Tube later : tubes.subList(1, 3)) {
                int shift = xs(later).get(0) - first.get(0);
                assertEquals(first, xs(later).stream().map(x -> x - shift).toList(), "an O at " + height + " moved on");
            }
            int across = first.stream().mapToInt(x -> x).min().orElseThrow()
                + first.stream().mapToInt(x -> x).max().orElseThrow();
            assertEquals(first.stream().sorted().toList(), first.stream().map(x -> across - x).sorted().toList(),
                "an O at " + height + " mirrored on itself");
        }
    }

    private static List<Integer> xs(Tube tube) {
        return tube.points().stream().map(Point::x).toList();
    }

    @Test
    void aLineIsSetAsTubesInTheLookOneOrAFewForEachGlyph() {
        List<Tube> open = Lettering.set(WIDE, "open", 12, 2, 14, PINK, Thickness.BOLD);
        assertEquals(1 + 1 + 2 + 1, open.size(), "O, P, E's two and N");
        assertTrue(open.stream().allMatch(tube -> tube.color() == PINK && tube.thickness() == Thickness.BOLD));
        assertEquals(List.of(Point.sharp(35, 2), Point.sharp(35, 16), Point.sharp(43, 0), Point.sharp(43, 14)),
            open.get(4).points(), "the N's four corners, three past the E's eight, its pointed two overshooting");
        assertTrue(open.get(0).closed(), "the O a loop");
    }

    /**
     * Every glyph keeps each of its strokes at every height from 6 to 40 pixels, a dot as a dot: no two points of a
     * stroke snap onto one pixel and leave it too short to set.
     */
    @Test
    void everyGlyphKeepsEachStrokeAtEveryHeight() {
        Design room = Design.blank(6, 4);
        List<String> lost = new ArrayList<>();
        for (int height : Lettering.HEIGHTS.stream().filter(height -> height >= 6 && height <= 40).toList()) {
            GLYPHS.codePoints().filter(glyph -> Lettering.set(room, Character.toString(glyph), height, 2, 10 + height,
                PINK, Thickness.REGULAR).size() != TubeFont.glyph(glyph).orElseThrow().strokes().size())
                .mapToObj(glyph -> Character.toString(glyph) + " " + height).forEach(lost::add);
        }
        assertEquals(List.of(), lost);
    }

    /**
     * A pointed letter's sharp corners on the line's top and baseline overshoot them, so once bent round, as a hung
     * sign bends them, its tube reaches each line within half a pixel, as an O's or an E's does: an N's, an M's, a V's
     * and a W's, at heights from 12 up, in every thickness. A Z's corners, along its bars, stay on the lines; and a
     * corner on the grid's edge is not pushed off it.
     */
    @Test
    void aPointedLettersCornersOvershootSoTheyReachTheLinesOnceBent() {
        Design sign = Design.blank(6, 4);
        for (int height : List.of(12, 16, 24, 32)) {
            for (Thickness thickness : Thickness.values()) {
                assertCornersReach("NMVW".chars().mapToObj(letter -> Lettering.set(sign, String.valueOf((char) letter),
                    height, 2, height + 8, PINK, thickness)).flatMap(List::stream).toList(), height + 8, 8);
            }
        }
        List<Tube> z = Lettering.set(sign, "Z", 16, 2, 40, PINK, Thickness.BOLD);
        assertTrue(z.stream().flatMap(tube -> tube.points().stream()).allMatch(at -> at.y() == 40 || at.y() == 24),
            "a Z's corners on its lines");
        List<Tube> low = Lettering.set(sign, "N", 16, 2, 16, PINK, Thickness.BOLD);
        assertTrue(low.stream().flatMap(tube -> tube.points().stream()).allMatch(at -> at.y() >= 0), "on the grid");
    }

    // Each sharp corner of a line's tubes at or past its top or baseline, its lines both leaving it inward, reaches the
    // line within half a pixel once bent round; and there are some.
    private static void assertCornersReach(List<Tube> tubes, int top, int baseline) {
        int corners = 0;
        for (Tube tube : tubes) {
            float[] bent = TubePath.rounded(TubePath.sample(tube, 0.1), tube.closed(), tube.thickness().pixels() / 2);
            List<Point> points = tube.points();
            for (int i = 1; i < points.size() - 1; i++) {
                corners += assertCornerReaches(bent, points.subList(i - 1, i + 2), top, baseline);
            }
        }
        assertTrue(corners >= 7, corners + " pointed corners");
    }

    // Whether a corner, with the points either side, is a pointed one past a line, 1, its bent axis reaching the line
    // within half a pixel; else 0.
    private static int assertCornerReaches(float[] bent, List<Point> three, int top, int baseline) {
        Point before = three.get(0);
        Point at = three.get(1);
        Point after = three.get(2);
        int way = at.y() >= top ? 1 : at.y() <= baseline ? -1 : 0;
        int line = way > 0 ? top : baseline;
        if (way == 0 || (before.y() - line) * way >= 0 || (after.y() - line) * way >= 0) {
            return 0;
        }
        double reach = -Double.MAX_VALUE;
        for (int i = 0; i < bent.length; i += 2) {
            boolean near = Math.hypot(bent[i] - at.x(), bent[i + 1] - at.y()) < Math.abs(at.y() - line) + 4;
            reach = near ? Math.max(reach, way * bent[i + 1]) : reach;
        }
        assertEquals(line, way * reach, 0.5, "the corner at " + at + " reaches " + way * reach);
        return 1;
    }

    @Test
    void aHeightStepsThroughTheHeightsKeptWithinThem() {
        assertEquals(16, Lettering.stepped(12, 1));
        assertEquals(8, Lettering.stepped(12, -2));
        assertEquals(4, Lettering.stepped(4, -1), "the least kept");
        assertEquals(96, Lettering.stepped(80, 3), "the most kept");
        assertEquals(16, Lettering.stepped(14, 1), "from between the steps, up to the one above");
        assertEquals(12, Lettering.stepped(14, -1), "and down to the one below");
    }

    @Test
    void aLineIsHeldAnInsetInFromTheGridsEdgesByAsLittleAsItTakes() {
        assertEquals(Point.sharp(1, 15), Lettering.held(WIDE, "BAR", 12, Point.sharp(0, 16), 1),
            "BAR at the top left corner, moved in a pixel each way");
        assertEquals(Point.sharp(4, 14), Lettering.held(WIDE, "BAR", 12, Point.sharp(4, 14), 1), "in already");
        int right = Lettering.bounds("BAR", 12, 0, 12).orElseThrow().right();
        assertEquals(Point.sharp(48 - 1 - right, 13), Lettering.held(WIDE, "BAR", 12, Point.sharp(40, 4), 1),
            "past the right edge and the foot, brought back in");
        assertEquals(Point.sharp(1, 16), Lettering.held(WIDE, "BAR", 16, Point.sharp(0, 16), 1),
            "as tall as the design: in off the left, and up and down onto the grid alone");
        assertEquals(Point.sharp(0, 13), Lettering.held(WIDE, "OPEN BAR", 12, Point.sharp(0, 12), 1),
            "wider than the design: where asked across, lifted off the foot");
        assertEquals(Fit.SET, Lettering.fit(WIDE, "BAR", 12, 48 - 1 - right, 13));
    }

    @Test
    void aLineReachingPastTheGridIsRefusedWhole() {
        assertEquals(Fit.SET, Lettering.fit(WIDE, "BAR", 12, 0, 12));
        assertEquals(Fit.OFF_GRID, Lettering.fit(WIDE, "BAR", 12, 0, 11), "its foot below the grid");
        assertEquals(Fit.OFF_GRID, Lettering.fit(WIDE, "OPEN BAR", 12, 0, 12), "past the right edge");
        assertEquals(Fit.SET, Lettering.fit(WIDE, "BAR", 16, 0, 16), "as tall as the design");
        assertEquals(Fit.OFF_GRID, Lettering.fit(WIDE, "BAR", 20, 0, 20), "taller than the design");
        assertEquals(List.of(), Lettering.set(WIDE, "OPEN BAR", 12, 0, 12, PINK, Thickness.REGULAR));
    }

    @Test
    void aBlankLineSetsNothingAndALinePastTheLimitsIsRefused() {
        assertEquals(Fit.EMPTY, Lettering.fit(WIDE, "", 12, 0, 12));
        assertEquals(Fit.EMPTY, Lettering.fit(WIDE, "   ", 12, 0, 12));
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES - 1; tube++) {
            tubes.add(Tube.open(PINK, List.of(Point.sharp(0, 0), Point.sharp(4, 4))));
        }
        Design full = WIDE.withTubes(tubes);
        assertEquals(Fit.SET, Lettering.fit(full, "I", 12, 0, 12), "one tube more, the last there is room for");
        assertEquals(Fit.PAST_LIMITS, Lettering.fit(full, "II", 12, 0, 12));
    }

    /**
     * Every glyph is bent as glass can be: from 12 pixels high up, in each thickness, none of its tubes presses into
     * another, or into itself, further than a crossing would; the 8 one tube crossing itself, the @'s bowl clear of
     * its stem. Smaller, a pixel of the grid is narrower than the glass and the strokes crowd each other.
     */
    @Test
    void everyGlyphFromTwelvePixelsUpIsBentWithoutItsGlassClashing() {
        List<String> clashing = new ArrayList<>();
        for (Thickness thickness : Thickness.values()) {
            for (int height : List.of(12, 16, 20, 24, 32, 40, 48)) {
                clashing.addAll(clashingAt(height, thickness));
            }
        }
        assertEquals(List.of(), clashing);
    }

    // The glyphs whose tubes clash, set so high in a thickness, each named with the height and thickness.
    private static List<String> clashingAt(int height, Thickness thickness) {
        Design room = Design.blank(6, 4);
        return GLYPHS.codePoints()
            .mapToObj(Character::toString)
            .filter(glyph -> !Crossings.of(room.withTubes(Lettering.set(room, glyph, height, 2, 62, PINK, thickness)))
                .clashes().isEmpty())
            .map(glyph -> glyph + " " + height + " " + thickness).toList();
    }
}
