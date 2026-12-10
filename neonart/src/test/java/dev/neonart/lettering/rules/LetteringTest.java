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
import java.util.Locale;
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
        assertEquals(List.of(Point.sharp(35, 2), Point.sharp(35, 14), Point.sharp(36, 14), Point.sharp(42, 2),
            Point.sharp(43, 2), Point.sharp(43, 14)), open.get(4).points(),
            "the N's six corners, three past the E's eight, flat a step where its diagonal meets the lines");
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
     * Every glyph, at every height from 6 to 32 pixels and in every thickness, once bent as a hung sign bends it
     * ({@link TubePath#rounded}), reaches exactly as high and as low as its highest and lowest points: no corner
     * pointed into a line and no curve bulging past one. So each letter and digit, its points on both lines, stands as
     * tall as every other, as an E does.
     */
    @Test
    void everyGlyphReachesItsLinesExactlyOnceBent() {
        Design room = Design.blank(6, 4);
        List<String> off = new ArrayList<>();
        for (int height : Lettering.HEIGHTS.stream().filter(height -> height >= 6 && height <= 32).toList()) {
            for (Thickness thickness : Thickness.values()) {
                GLYPHS.codePoints().mapToObj(Character::toString)
                    .map(glyph -> offLines(room, glyph, height, thickness)).flatMap(Optional::stream).forEach(off::add);
            }
        }
        assertEquals(List.of(), off);
        for (int height : List.of(6, 12, 32)) {
            assertTrue("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".codePoints().mapToObj(Character::toString)
                .map(glyph -> Lettering.bounds(glyph, height, 2, 40).orElseThrow())
                .allMatch(box -> box.top() == 40 && box.bottom() == 40 - height), "letters and digits on both lines");
        }
    }

    // A glyph set alone at a height in a thickness, named with how far its bent axis reaches past its highest and
    // lowest points, where either is off by a hundredth of a pixel or more; empty where it sets nothing.
    private static Optional<String> offLines(Design room, String glyph, int height, Thickness thickness) {
        int top = 10 + height;
        List<Tube> tubes = Lettering.set(room, glyph, height, 2, top, PINK, thickness);
        Optional<Bounds> box = Lettering.bounds(glyph, height, 2, top);
        if (tubes.isEmpty() || box.isEmpty()) {
            return Optional.empty();
        }
        float high = -Float.MAX_VALUE;
        float low = Float.MAX_VALUE;
        for (Tube tube : tubes) {
            float[] bent = TubePath.rounded(TubePath.sample(tube, 0.1), tube.closed(), tube.thickness().pixels() / 2);
            for (int i = 1; i < bent.length; i += 2) {
                high = Math.max(high, bent[i]);
                low = Math.min(low, bent[i]);
            }
        }
        double over = high - box.get().top();
        double under = box.get().bottom() - low;
        return Math.abs(over) < 0.01 && Math.abs(under) < 0.01 ? Optional.empty()
            : Optional.of(String.format(Locale.ROOT, "%s %d %s %+.2f %+.2f", glyph, height, thickness, over, under));
    }

    /**
     * Lines stand their height and a third apart, top to top. A glyph typed after a line stands its glyphs' widths and
     * gaps right of its left, where the line's own next glyph stands; a heart half typed adds nothing. A line is drawn
     * whole wherever it stands, as it is set where it fits, and off the grid too.
     */
    @Test
    void linesStandAThirdApartAndAGlyphTypedAfterOneStandsWhereItsNextWould() {
        assertEquals(List.of(5, 16, 21, 128), List.of(4, 12, 16, 96).stream().map(Lettering::leading).toList());
        assertEquals(0, Lettering.advance("", 12));
        assertEquals(11, Lettering.advance("H", 12), "the H's 8 and a gap of 3");
        assertEquals(Lettering.advance("A", 12), Lettering.advance("A<", 12), "a heart half typed");
        for (int height : List.of(6, 8, 12, 16)) {
            List<Tube> hi = Lettering.set(WIDE, "HI", height, 2, 16, PINK, Thickness.REGULAR);
            assertEquals(2 + Lettering.advance("H", height), hi.get(hi.size() - 1).points().get(0).x(),
                "the I at " + height);
            assertEquals(hi, Lettering.drawn("HI", height, 2, 16, PINK, Thickness.REGULAR), "drawn as set");
        }
        assertEquals(List.of(), Lettering.set(WIDE, "OPEN BAR", 12, 0, 14, PINK, Thickness.REGULAR));
        assertEquals(5 + 6, Lettering.drawn("OPEN BAR", 12, 0, 14, PINK, Thickness.REGULAR).size(),
            "drawn past the grid: OPEN's five tubes and BAR's six");
        assertEquals(List.of(), Lettering.drawn("I", 12, 2, 6, PINK, Thickness.REGULAR), "an I reaching under it");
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
