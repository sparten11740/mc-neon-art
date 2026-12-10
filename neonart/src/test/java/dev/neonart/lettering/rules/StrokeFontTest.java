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
     * An H set at a height stands from the baseline, the height below the top asked for, up to that top, its pen
     * starting at the x asked for; every point a whole pixel, as a tube's are.
     */
    @Test
    void anHStandsFromTheBaselineToTheTopAsked() {
        List<Spot> spots = SCRIPT.placed("H", 24, 10, 40).stream().flatMap(run -> run.spots().stream()).toList();
        assertEquals(40, spots.stream().mapToInt(Spot::y).max().orElseThrow(), "its top at the top asked");
        assertTrue(spots.stream().mapToInt(Spot::y).min().orElseThrow() >= 40 - 24 - 1, "its foot at the baseline");
        assertTrue(spots.stream().mapToInt(Spot::x).min().orElseThrow() >= 10, "from the pen's start");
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
        assertTrue(spots.size() <= 22, spots.size() + " points for an o");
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

    /** The caret stands where Script's pen does after the letters before it: at the left for none. */
    @Test
    void theCaretStandsWhereThePenDoes() {
        assertEquals(0, Lettering.caret(Style.SCRIPT, "", 24));
        assertEquals(SCRIPT.pen("on", 24), Lettering.caret(Style.SCRIPT, "on", 24));
        assertEquals((666 + 856) * 24 / 1000.0, Lettering.caret(Style.SCRIPT, "on", 24), 1e-9, "o's and n's advances");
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
