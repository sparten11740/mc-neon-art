package dev.neonart.lettering.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Placed;
import dev.neonart.lettering.rules.Lettering.Spot;
import dev.neonart.lettering.rules.Lettering.Style;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests for {@link StrokeFont}: a converted single-line font bent into tubes at a size, as Script sets it. */
class StrokeFontTest {
    private static final StrokeFont SCRIPT = StrokeFont.load("script");
    private static final int PINK = 0xFF2D95;

    /** The Script font draws every letter and figure the lettering sets, read from the generated resources. */
    @Test
    void theScriptFontDrawsEveryLetterAndFigure() {
        String needed = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        needed.codePoints().forEach(codePoint -> assertTrue(SCRIPT.draws(codePoint), Character.toString(codePoint)));
    }

    /**
     * A line set at a height stands on its baseline, the height below the top asked for, y up: a b reaches from it
     * to that top and a g's descender 0.571 of the height below it, each point snapped to the font's own place,
     * scaled from the pen's start at the x asked for.
     */
    @Test
    void aLineStandsOnItsBaselineItsDescendersBelow() {
        assertEquals(new Lettering.Bounds(11, 16, 27, 40), Lettering.bounds(Style.SCRIPT, "b", 24, 10, 40)
            .orElseThrow(), "b from x 48 to 713 of 1000, y 0 to 1000");
        assertEquals(new Lettering.Bounds(11, 2, 28, 26), Lettering.bounds(Style.SCRIPT, "g", 24, 10, 40)
            .orElseThrow(), "g from x 48 to 761, y -571 to 429");
    }

    /**
     * Where a letter's exit meets the next one's entry, the two are welded into one tube, as a script's join: nun's
     * six strokes (each n a leg and an arch, each u a cup and a stem) come out as four runs, each n's arch running on
     * into the u; and a run's open ends are sharp, as a tube's ends are, its curves bending smoothly.
     */
    @Test
    void aLettersExitWeldsToTheNextOnesEntry() {
        List<Placed> runs = SCRIPT.placed("nun", 32, 0, 40);
        assertEquals(4, runs.size(), "six strokes, two joins welded");
        for (Placed run : runs) {
            List<Spot> spots = run.spots();
            assertTrue(spots.get(0).sharp() && spots.get(spots.size() - 1).sharp(), "its ends sharp");
        }
        assertTrue(runs.stream().mapToLong(run -> run.spots().stream().filter(Spot::sharp).count()).sum()
            < runs.stream().mapToInt(run -> run.spots().size()).sum() / 2, "most of it bends smoothly");
    }

    /**
     * A curve keeps no more points than the font draws it with, each a whole pixel, its tube bending smoothly through
     * them: an o at 32 pixels takes the font's 22, sharp only at its two ends and where its loop, back at its top,
     * turns down into its exit.
     */
    @Test
    void aCurveKeepsNoMorePointsThanTheFontDraws() {
        List<Spot> spots = SCRIPT.placed("o", 32, 0, 40).get(0).spots();
        assertEquals(22, spots.size(), "the o's 22 points, none lost and none added");
        assertEquals(3, spots.stream().filter(Spot::sharp).count(), "sharp at its ends and its loop's turn");
    }

    /**
     * A run holding more points than a tube is split at the join nearest its middle, each piece within the limit, the
     * pieces meeting at the cut, so the word still reads as one line: a font whose zigzag letters all join, twenty of
     * them a run of 201 points.
     */
    @Test
    void aRunTooLongForATubeSplitsAtAJoin() {
        StrokeFont zigzag = StrokeFont.read(JsonParser.parseString("{\"cap\": 100, \"descent\": 0, \"space\": 50, "
            + "\"glyphs\": {\"z\": {\"advance\": 100, \"strokes\": [[0,0, 10,100, 20,0, 30,100, 40,0, 50,100, 60,0, "
            + "70,100, 80,0, 90,100, 100,0]]}}}").getAsJsonObject());
        List<Placed> runs = zigzag.placed("z".repeat(20), 32, 0, 40);
        assertEquals(2, runs.size(), "the twenty welded into one run, split once");
        runs.forEach(run -> assertTrue(run.spots().size() <= Limits.MAX_TUBE_POINTS, run.spots().size() + " points"));
        assertEquals(201, runs.stream().mapToInt(run -> run.spots().size()).sum() - (runs.size() - 1),
            "every point kept, the cuts shared");
        for (int i = 1; i < runs.size(); i++) {
            List<Spot> before = runs.get(i - 1).spots();
            assertEquals(before.get(before.size() - 1), runs.get(i).spots().get(0), "meeting at the cut");
        }
    }

    /**
     * Script's lines stand apart by its descenders: at every height from its smallest, a line's g, j and y reach no
     * lower than a quarter of the height over the next line's capitals and ascenders, and its tallest marks stay
     * clear of them too.
     */
    @Test
    void scriptLinesStandClearOfEachOthersDescenders() {
        for (int height : List.of(24, 32, 48, 64, 96)) {
            int below = Lettering.bounds(Style.SCRIPT, "gjy", height, 0, 300).orElseThrow().bottom();
            int next = 300 - Lettering.leading(Style.SCRIPT, height);
            int capitals = Lettering.bounds(Style.SCRIPT, "Hbl", height, 0, next).orElseThrow().top();
            int marks = Lettering.bounds(Style.SCRIPT, "(/$", height, 0, next).orElseThrow().top();
            assertTrue(below - capitals >= height / 4, height + ": capitals " + (below - capitals) + " below");
            assertTrue(below > marks, height + ": marks " + (below - marks) + " below");
        }
    }

    /**
     * The caret stands where Script's pen does after the letters before it, from where the line's pen starts: at the
     * left for none in a line whose strokes stay right of their pens; past a j's loop swinging back, in one starting
     * with a j.
     */
    @Test
    void theCaretStandsWhereThePenDoes() {
        assertEquals(0, Lettering.caret(Style.SCRIPT, "on", 0, 24));
        assertEquals((666 + 856) * 24 / 1000.0, Lettering.caret(Style.SCRIPT, "on", 2, 24), 1e-9,
            "o's and n's advances");
        assertEquals(332 * 24 / 1000.0, Lettering.caret(Style.SCRIPT, "jo", 0, 24), 1e-9, "past the j's 332 back");
    }

    /**
     * A line's left is where its strokes reach furthest left: a j, f or p starting it swings its descender back left of
     * its pen, and the line starts there, all of it on the grid, nothing left out; a j later in a word swings under the
     * letter before and moves nothing.
     */
    @Test
    void aLineStartsAtItsLeftmostStroke() {
        for (String word : List.of("jazz", "fizz", "pop")) {
            assertEquals(4, Lettering.bounds(Style.SCRIPT, word, 24, 4, 40).orElseThrow().left(), word);
            assertEquals(Fit.SET, Lettering.fit(Style.SCRIPT, Design.blank(6, 3), word, 24, 1, 40), word + " at 1");
            assertEquals(SCRIPT.placed(word, 24, 4, 40).size(), Lettering.drawn(Style.SCRIPT, word, 24, 1, 40, PINK,
                Thickness.BOLD).size(), word + ": every run drawn");
        }
        assertEquals(0, SCRIPT.indent("ajar", 24), "the j's loop under the a");
    }

    /**
     * A stroke welds onto any open run of its word that one of its ends meets, not only the last: an i's stem drawn
     * after its dot still runs on from the n before it; a stroke drawn from its exit back to its entry is turned
     * round; one ending where a run starts goes before it. A space ends the word, so nothing welds across it. (Runs
     * aren't merged once a weld makes one meet another: the fonts write their words left to right.)
     */
    @Test
    void aStrokeWeldsOntoAnyRunOfItsWordAtEitherEnd() {
        StrokeFont font = font("\"n\": {\"advance\": 100, \"strokes\": [[0,0, 50,100, 100,0]]}, "
            + "\"i\": {\"advance\": 100, \"strokes\": [[50,150, 50,160], [0,0, 50,100, 100,0]]}, "
            + "\"r\": {\"advance\": 100, \"strokes\": [[100,0, 50,100, 0,0]]}, "
            + "\"e\": {\"advance\": 100, \"strokes\": [[50,100, 100,0], [0,0, 50,100]]}");
        assertEquals(List.of(5, 2), sizes(font.placed("ni", 100, 0, 100)), "the i's stem welded on after the n, its dot"
            + " alone");
        assertEquals(List.of(5), sizes(font.placed("nr", 100, 0, 100)), "the r turned round");
        List<Placed> e = font.placed("e", 100, 0, 100);
        assertEquals(List.of(3), sizes(e), "the e's second stroke welded before its first");
        assertEquals(new Spot(0, 0, true), e.get(0).spots().get(0), "starting at the second stroke's start");
        assertEquals(List.of(3, 3), sizes(font.placed("n n", 100, 0, 100)), "a space between, two runs");
    }

    /**
     * A run holding more points than a tube, with no join to cut at, is split at its middle; a loop too long for a
     * tube is opened and split as a run is, so no tube is ever made past the limit, and no piece of a split run is
     * taken for a loop.
     */
    @Test
    void aRunOrLoopTooLongForATubeSplitsAtItsMiddle() {
        StringBuilder zigzag = new StringBuilder("0,0");
        StringBuilder circle = new StringBuilder("6000,3000");
        for (int i = 1; i <= 300; i++) {
            zigzag.append(", ").append(i * 10).append(",").append(i % 2 * 100);
            double turn = 2 * Math.PI * i / 300;
            circle.append(", ").append(Math.round(3000 + 3000 * Math.cos(turn))).append(",")
                .append(Math.round(3000 + 3000 * Math.sin(turn)));
        }
        StrokeFont font = font("\"z\": {\"advance\": 3000, \"strokes\": [[" + zigzag + "]]}, "
            + "\"o\": {\"advance\": 6000, \"strokes\": [[" + circle + "]]}");
        for (String glyph : List.of("z", "o")) {
            List<Placed> runs = font.placed(glyph, 100, 0, 100);
            assertTrue(runs.size() > 1, glyph + " split");
            runs.forEach(run -> assertTrue(run.spots().size() <= Limits.MAX_TUBE_POINTS, glyph + ": "
                + run.spots().size() + " points"));
            runs.forEach(run -> assertTrue(!run.closed(), glyph + ": no piece a loop"));
        }
    }

    /**
     * A stroke welded before a run's start, drawn toward it or away from it, moves the run's joins on by its points, so
     * a run then too long for a tube is cut at the join nearest its middle: a zigzag of 100 points with one of 60
     * drawn after it, ending where it starts, splits into the 60 and the 100; with the 100 drawn as 30 and 70, into
     * the 60 and 30 together and the 70, cut where the 30 meets the 70.
     */
    @Test
    void aStrokeWeldedBeforeARunsStartMovesItsJoinsOn() {
        String before = zigzag(410, 60, 1);
        List<String> points = new ArrayList<>(List.of(before.split(", ")));
        Collections.reverse(points);
        String away = String.join(", ", points);
        for (String stroke : List.of(before, away)) {
            List<Placed> runs = font("\"z\": {\"advance\": 3000, \"strokes\": [[" + zigzag(1000, 100, 0) + "], ["
                + stroke + "]]}").placed("z", 100, 0, 100);
            assertEquals(List.of(60, 100), sizes(runs), "cut where the two meet");
            assertEquals(new Spot(1000, 0, true), runs.get(0).spots().get(59), "the first piece ends there");
            assertEquals(new Spot(1000, 0, true), runs.get(1).spots().get(0), "the second starts there");
        }
        List<Placed> runs = font("\"z\": {\"advance\": 3000, \"strokes\": [[" + zigzag(1000, 30, 0) + "], ["
            + zigzag(1290, 70, 1) + "], [" + before + "]]}").placed("z", 100, 0, 100);
        assertEquals(List.of(89, 70), sizes(runs), "the 30's join with the 70 moved on by the 60's points");
        assertEquals(new Spot(1290, 100, true), runs.get(1).spots().get(0), "cut where the 30 meets the 70");
    }

    // A zigzag's points from x, so many 10 apart, each at 0 or 100 up, the first at 100 times first.
    private static String zigzag(int x, int points, int first) {
        StringBuilder zigzag = new StringBuilder();
        for (int i = 0; i < points; i++) {
            zigzag.append(i == 0 ? "" : ", ").append(x + i * 10).append(",").append((i + first) % 2 * 100);
        }
        return zigzag.toString();
    }

    /** A character past the Basic Multilingual Plane, one the font does not draw, moves the pen on as a space. */
    @Test
    void aCharacterPastThePlaneIsASpace() {
        assertEquals(SCRIPT.pen("o o", 24), SCRIPT.pen("o\uD83D\uDE00o", 24));
        assertEquals(sizes(SCRIPT.placed("o o", 24, 0, 40)), sizes(SCRIPT.placed("o\uD83D\uDE00o", 24, 0, 40)));
    }

    private static StrokeFont font(String glyphs) {
        return StrokeFont.read(JsonParser.parseString("{\"cap\": 100, \"descent\": 0, \"space\": 50, \"glyphs\": {"
            + glyphs + "}}").getAsJsonObject());
    }

    private static List<Integer> sizes(List<Placed> runs) {
        return runs.stream().map(run -> run.spots().size()).toList();
    }

    /** A character the font does not draw moves the pen on as a space does, drawing nothing. */
    @Test
    void aCharacterNotDrawnIsASpace() {
        assertEquals(SCRIPT.pen(" ", 24), SCRIPT.pen("☃", 24));
        assertTrue(SCRIPT.placed("☃", 24, 0, 40).isEmpty());
    }

    /**
     * The Script style sets through Lettering as the Tube style does: a word that fits a design is set as its tubes,
     * one reaching past the grid is refused, and the − button stops at the style's smallest height.
     */
    @Test
    void theScriptStyleSetsThroughLettering() {
        Design design = Design.blank(6, 3);
        assertEquals(Fit.SET, Lettering.fit(Style.SCRIPT, design, "neon", 24, 4, 36));
        List<Tube> tubes = Lettering.set(Style.SCRIPT, design, "neon", 24, 4, 36, PINK, Thickness.BOLD);
        assertEquals(SCRIPT.placed("neon", 24, 4, 36).size(), tubes.size(), "a tube for each run");
        assertEquals(Fit.OFF_GRID, Lettering.fit(Style.SCRIPT, design, "neon sign bar", 24, 4, 36));
        assertEquals(24, Lettering.stepped(Style.SCRIPT, 24, -3), "no smaller than 24");
    }
}
