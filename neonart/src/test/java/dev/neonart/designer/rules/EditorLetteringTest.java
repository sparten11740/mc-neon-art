package dev.neonart.designer.rules;

import static dev.neonart.designer.rules.EditorFixtures.BLANK;
import static dev.neonart.designer.rules.EditorFixtures.BLUE;
import static dev.neonart.designer.rules.EditorFixtures.RED;
import static dev.neonart.designer.rules.EditorFixtures.drawn;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Style;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * The text tool's actions in the editor: the letters' height and font, where the text typed keeps on the grid as it
 * changes, which way text off the grid doesn't fit, and lines set where clicked, refused where they would press into a
 * tube.
 */
class EditorLetteringTest {
    @Test
    void aHeightTakesUpTheTextToolAndTheTextTypedAndItsHeightAreKept() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4).lettersHigh(8).writing("bar");
        assertEquals(Tool.TEXT, editor.tool());
        assertEquals(new Lettering.Line("bar", 8, Style.TUBE), editor.line());
        assertFalse(editor.isDrawing());
        assertEquals(1, editor.design().tubes().size(), "the tube drawn, finished");
        assertEquals(Tool.DRAW, Editor.of(BLANK).writing("open").tool(), "typing takes up no tool");
        assertEquals(new Lettering.Line("open", 8, Style.TUBE), editor.writing("open").using(Tool.DRAW).line(),
            "kept for later");
        assertEquals(new Lettering.Line("", 12, Style.TUBE), Editor.of(BLANK).line(), "none at first, 12 high");
        assertSame(editor, editor.lettersHigh(7), "a height between the steps");
        assertSame(editor, editor.lettersHigh(0), "no height");
    }

    /**
     * A font picked takes up the text tool and sets the line typed in it, at the height last asked for raised to the
     * font's smallest: Script raises 12 to 24 and Capitals brings 12 back, but a height asked for in Script is kept. A
     * click lifts a Script line clear of its descenders, and it sets as the tubes typing showed.
     */
    @Test
    void aFontPickedRaisesTheLettersToItsSmallestAndTheHeightAskedForComesBack() {
        Editor tube = Editor.of(Design.blank(4, 3)).writing("go");
        Editor script = tube.inStyle(Style.SCRIPT);
        assertEquals(Tool.TEXT, script.tool());
        assertEquals(new Lettering.Line("go", 12, Style.SCRIPT), script.line());
        assertEquals(24, script.line().height(), "raised to Script's smallest");
        assertEquals(12, script.inStyle(Style.TUBE).line().height(), "12 again in Capitals");
        assertEquals(32, script.lettersHigh(32).inStyle(Style.TUBE).line().height(), "asked for in Script, kept");
        Point at = script.letteringPlace(Point.sharp(2, 0));
        assertEquals(script.thickness().reach(), script.letteringBox(at).orElseThrow().bottom(),
            "lifted clear of the g's descender, the next tube's reach off the foot");
        Editor set = script.lettered(at);
        assertEquals(script.typingTubes(at).stream().map(Tube::points).toList(), set.design().tubes().stream()
            .map(Tube::points).toList(), "set as typing showed it");
        assertFalse(set.design().tubes().isEmpty());
    }

    /**
     * Where text typed goes is worked out afresh from the click, the text and its look: lifted by as little as keeps
     * what is typed on the grid as Script's taller letters and descenders, larger letters or another line come, and
     * back where clicked once they go.
     */
    @Test
    void textTypedKeepsOnTheGridAsItsFontSizeAndLinesChange() {
        Point click = Point.sharp(2, 14);
        Editor capitals = Editor.of(Design.blank(4, 3)).writing("jog");
        int reach = capitals.thickness().reach();
        assertEquals(click, capitals.letteringPlace(click), "Capitals at 12 fit where clicked");
        Editor script = capitals.inStyle(Style.SCRIPT);
        Point lifted = script.letteringPlace(click);
        assertEquals(reach, script.letteringBox(lifted).orElseThrow().bottom(),
            "Script lifted clear of its descenders");
        assertEquals(Fit.SET, script.letteringFit(lifted));
        assertEquals(click, script.inStyle(Style.TUBE).letteringPlace(click), "back where clicked in Capitals");
        Editor larger = capitals.lettersHigh(20);
        assertEquals(Point.sharp(2, 20 + reach), larger.letteringPlace(click), "larger letters lifted");
        Editor lines = capitals.writing("jog\nwax");
        Point twoLines = lines.letteringPlace(click);
        assertEquals(reach, lines.letteringBox(twoLines).orElseThrow().bottom(), "a second line lifts both");
        assertEquals(Fit.SET, lines.letteringFit(twoLines));
    }

    /**
     * A new line not yet typed on takes room where there is room for it, so its caret shows on the grid, and none where
     * there isn't: Enter after a line on a sign one block high leaves it where it was, rather than lifting it onto the
     * grid's top edge, and a second Enter where only one fits leaves it lifted for the first. A blank line before the
     * text takes none, so the caret's line shows and its first letter doesn't move it. Lines that fit only without the
     * next tube's reach in from the edges keep onto the grid.
     */
    @Test
    void aNewLineNotYetTypedOnTakesRoomOnlyWhereThereIsSome() {
        Editor open = Editor.of(Design.blank(2, 1)).writing("OPEN");
        Point click = Point.sharp(4, 16);
        assertEquals(Point.sharp(4, 15), open.letteringPlace(click), "a pixel under the top");
        assertEquals(Point.sharp(4, 15), open.writing("OPEN\n").letteringPlace(click), "Enter leaves it there");
        Editor two = Editor.of(Design.blank(4, 2)).writing("HI\nYO");
        assertEquals(Point.sharp(4, 29), two.letteringPlace(click), "both lines lifted onto the grid");
        assertEquals(Point.sharp(4, 29), two.writing("HI\nYO\n").letteringPlace(click), "no room for a third");
        assertEquals(Point.sharp(4, 29), two.writing("HI\n").letteringPlace(Point.sharp(4, 14)),
            "lifted for the second line's caret");
        assertEquals(Point.sharp(4, 29), two.writing("HI\n\n").letteringPlace(Point.sharp(4, 14)),
            "a second Enter leaves it lifted");
        Editor blankFirst = Editor.of(Design.blank(2, 1)).writing("\n");
        assertEquals(Point.sharp(4, 29), blankFirst.letteringPlace(Point.sharp(4, 8)),
            "the second line's capitals on the grid, the blank first line above it");
        assertEquals(Point.sharp(4, 29), blankFirst.writing("\nH").letteringPlace(Point.sharp(4, 8)),
            "its first letter leaves it there");
        Editor between = Editor.of(Design.blank(4, 2)).writing("\nHI\n");
        assertEquals(Point.sharp(4, 45), between.letteringPlace(Point.sharp(4, 14)),
            "HI and the line after it on the grid, the blank line before above it");
        Editor tall = Editor.of(Design.blank(2, 3)).lettersHigh(20).writing("A\nB");
        assertEquals(Point.sharp(2, 47), tall.letteringPlace(Point.sharp(2, 20)),
            "47 pixels of lines in 48, lifted onto the grid alone");
        assertEquals(Point.sharp(2, 48), tall.letteringPlace(Point.sharp(2, 48)), "and kept there at its top");
    }

    /**
     * The caret's line shows on the grid where there's room for it: on a blank line before the text, the text is
     * moved down for it, and with nothing typed the place follows the caret, so its first letter leaves it put. Moving
     * the caret within or after what is typed leaves the text where it is.
     */
    @Test
    void theCaretsLineShowsOnTheGridAndMovingItLeavesTypedTextPut() {
        Editor blank = Editor.of(Design.blank(2, 1)).writing("\n");
        Point click = Point.sharp(4, 8);
        assertEquals(Point.sharp(4, 13), blank.letteringPlace(click, 0), "the caret's first line on the grid");
        assertEquals(Point.sharp(4, 13), blank.writing("A\n").letteringPlace(click, 0), "its first letter leaves it");
        assertEquals(Point.sharp(4, 29), blank.letteringPlace(click, 1), "the caret's second line on the grid");
        Editor hi = Editor.of(Design.blank(4, 2)).writing("HI\n");
        assertEquals(Point.sharp(4, 29), hi.letteringPlace(Point.sharp(4, 14), 0),
            "the caret moved up from the new line leaves HI lifted");
        Editor around = Editor.of(Design.blank(4, 2)).writing("\nHI\n");
        assertEquals(Point.sharp(4, 45), around.letteringPlace(Point.sharp(4, 14), 1), "HI and the new line after");
        assertEquals(Point.sharp(4, 29), around.letteringPlace(Point.sharp(4, 14), 0),
            "the caret on the blank line above: shown, the new line after giving way");
        assertEquals(Point.sharp(4, 29), Editor.of(Design.blank(2, 1)).writing("\n-").letteringPlace(click, 0),
            "no room for the caret's blank line above: the dash's line's capitals kept, not the dash alone");
        Editor yo = Editor.of(Design.blank(4, 2)).writing("\nYO");
        Point top = Point.sharp(4, 32);
        assertEquals(Point.sharp(4, 31), yo.writing("HI\nYO").letteringPlace(top, 0), "a pixel under the top");
        assertEquals(Point.sharp(4, 31), yo.letteringPlace(top, 0), "HI deleted, the caret where it stood: still");
        assertEquals(Point.sharp(4, 32), yo.letteringPlace(top, 1), "the caret on YO: the blank line above takes none");
    }

    /**
     * What is typed is kept on the grid where its capitals can't be: Script's gy has no capitals and fits a sign two
     * blocks high by its loops alone, and dashes 20 pixels high fit one block high; ten of them are too wide, not too
     * tall.
     */
    @Test
    void whatIsTypedKeepsOnTheGridWhereItsCapitalsCant() {
        Editor gy = Editor.of(Design.blank(4, 2)).writing("gy").inStyle(Style.SCRIPT);
        Point loops = gy.letteringPlace(Point.sharp(2, 0));
        assertEquals(gy.thickness().reach(), gy.letteringBox(loops).orElseThrow().bottom(),
            "its loops the next tube's reach off the foot");
        assertEquals(Fit.SET, gy.letteringFit(loops));
        Editor exactly = Editor.of(Design.blank(4, 2)).lettersHigh(32).writing("a").inStyle(Style.SCRIPT);
        assertEquals(32, exactly.letteringPlace(Point.sharp(2, 0)).y(),
            "32 pixels of capitals in 32 still kept on the grid with what is typed");
        Editor dashes = Editor.of(Design.blank(3, 1)).lettersHigh(20).writing("--");
        assertEquals(Fit.SET, dashes.letteringFit(dashes.letteringPlace(Point.sharp(2, 8))));
        assertEquals(Editor.OffGrid.SIDE, dashes.writing("----------").letteringOffGrid());
        Editor bracket = Editor.of(Design.blank(2, 1)).lettersHigh(96).writing("(").inStyle(Style.SCRIPT);
        assertEquals(Editor.OffGrid.LETTERS, bracket.letteringOffGrid(), "too tall, wherever it is placed");
        assertEquals(0, bracket.letteringPlace(Point.sharp(2, 8)).y(),
            "a 96 pixel bracket on one block hangs no higher than the grid's top would take its corner");
    }

    /**
     * Which way text doesn't fit the grid: a line alone too tall for it, the lines together too tall, or a line too
     * wide, running off its side.
     */
    @Test
    void textOffTheGridIsTooTallInALineOrInItsLinesOrTooWide() {
        Editor oneBlock = Editor.of(Design.blank(2, 1));
        assertEquals(Editor.OffGrid.LETTERS, oneBlock.lettersHigh(20).writing("A").letteringOffGrid());
        assertEquals(Editor.OffGrid.LETTERS, oneBlock.lettersHigh(20).writing("A\nB").letteringOffGrid(),
            "fewer lines wouldn't do");
        assertEquals(Editor.OffGrid.LINES, oneBlock.writing("A\nB\nC").letteringOffGrid());
        assertEquals(Editor.OffGrid.SIDE, oneBlock.writing("OPEN BAR SIGN").letteringOffGrid());
        assertEquals(Editor.OffGrid.SIDE, oneBlock.writing("OPEN BAR SIGN\n").letteringOffGrid(),
            "a new line not yet typed on");
    }

    /**
     * Before anything is typed, the board tells letters too tall for it where even the shortest are: Capitals 20 px
     * high on a sign one block high, not 16; Script at 40 there, its n 17 px, not at its smallest, 24, where an n
     * sets though a capital doesn't.
     */
    @Test
    void lettersTooTallForTheGridAreToldBeforeAnythingIsTyped() {
        Editor oneBlock = Editor.of(Design.blank(2, 1));
        assertTrue(oneBlock.lettersHigh(20).lettersTooTall());
        assertFalse(oneBlock.lettersHigh(16).lettersTooTall());
        Editor script = oneBlock.inStyle(Style.SCRIPT);
        assertTrue(script.lettersHigh(40).lettersTooTall());
        assertFalse(script.lettersTooTall());
        Editor n = script.writing("n");
        assertEquals(Fit.SET, n.letteringFit(n.letteringPlace(Point.sharp(2, 8))), "its n sets");
        Editor capital = script.writing("H");
        assertEquals(Fit.OFF_GRID, capital.letteringFit(capital.letteringPlace(Point.sharp(2, 8))), "its H doesn't");
    }

    /**
     * Letters too tall for the grid are fitted to the largest height their style's shortest letter fits at, exactly
     * where the hint tells they are too tall: Capitals at 40 px on one block to 16; Script at 40 on one block, where
     * even its n is too tall, to 32. Letters that fit are kept, and so are Script's wherever its n fits: at 48 on two
     * blocks, and at 32 and its smallest on one, its capitals refused as they are typed.
     */
    @Test
    void lettersTooTallAreFittedToTheLargestHeightTheirShortestLetterFitsAt() {
        Editor oneBlock = Editor.of(Design.blank(2, 1));
        assertEquals(16, oneBlock.lettersHigh(40).lettersFitted().line().height());
        assertEquals(16, oneBlock.lettersHigh(16).lettersFitted().line().height(), "fits already");
        Editor scriptOnOne = oneBlock.inStyle(Style.SCRIPT);
        assertEquals(32, scriptOnOne.lettersHigh(40).lettersFitted().line().height(), "its n fits at 32");
        Editor scriptAt32 = scriptOnOne.lettersHigh(32);
        assertSame(scriptAt32, scriptAt32.lettersFitted(), "its n fits, so no hint");
        assertSame(scriptOnOne, scriptOnOne.lettersFitted(), "nothing smaller than 24 in Script");
        Editor scriptOnTwo = Editor.of(Design.blank(2, 2)).inStyle(Style.SCRIPT).lettersHigh(48);
        assertSame(scriptOnTwo, scriptOnTwo.lettersFitted(), "its n fits at 48 on two blocks");
        for (Editor each : List.of(oneBlock.lettersHigh(40), scriptOnOne.lettersHigh(40), scriptAt32, scriptOnTwo)) {
            assertEquals(each.lettersTooTall(), each.lettersFitted() != each, "fitted exactly where the hint tells");
            assertFalse(each.lettersFitted().lettersTooTall(), "no hint once fitted");
        }
    }

    /**
     * Script's letters without descenders sit low on a sign two blocks high, where a line with one is taller than the
     * grid and hangs from its top; a bracket reaching above the capitals is kept on the grid.
     */
    @Test
    void scriptKeepsWhatIsTypedOnTheGridAboveAndBelow() {
        Editor ho = Editor.of(Design.blank(4, 2)).writing("Ho").inStyle(Style.SCRIPT);
        int reach = ho.thickness().reach();
        Point low = ho.letteringPlace(Point.sharp(2, 0));
        assertEquals(24 + reach, low.y(), "Ho has no descenders: its capitals the next tube's reach off the foot");
        assertEquals(Fit.SET, ho.letteringFit(low));
        Editor hog = ho.writing("Hog");
        assertEquals(Editor.OffGrid.LETTERS, hog.letteringOffGrid(), "24 px capitals and a g's descender in 32");
        assertEquals(32, hog.letteringPlace(Point.sharp(2, 0)).y(), "hangs from the grid's top");
        Editor bracket = Editor.of(Design.blank(5, 3)).writing("(h)").inStyle(Style.SCRIPT);
        Point top = bracket.letteringPlace(Point.sharp(2, 48));
        Lettering.Bounds box = bracket.letteringBox(top).orElseThrow();
        assertTrue(box.top() > top.y(), "the bracket reaches above the capitals");
        assertEquals(48 - reach, box.top(), "kept the next tube's reach under the grid's top");
        assertEquals(Fit.SET, bracket.letteringFit(top));
    }

    @Test
    void aLineIsSetWhereClickedInTheNextLookSelectedAndUndoneAtOnce() {
        Editor from = Editor.of(BLANK).colored(BLUE).thickened(Thickness.BOLD).writing("Hi").lettersHigh(12);
        Editor editor = from.lettered(Point.sharp(4, 24));
        assertEquals(3 + 1, editor.design().tubes().size(), "the H's three tubes and the I");
        assertEquals(List.of(Point.sharp(15, 12), Point.sharp(15, 24)), editor.design().tubes().get(3).points(),
            "the I eleven past the H's left, up from its foot twelve below the top left at 4,24");
        assertTrue(editor.design().tubes().stream().allMatch(tube -> tube.color() == BLUE
            && tube.thickness() == Thickness.BOLD));
        assertEquals(3, editor.selected());
        assertEquals(BLANK, editor.undone().design(), "the whole line undone at once");
    }

    @Test
    void aLineClickedAtAnEdgeIsSetHalfATubeInAndOneTooLargeLeavesTheEditorAsItWas() {
        Editor low = Editor.of(BLANK).writing("HI").thickened(Thickness.BOLD);
        assertEquals(Point.sharp(1, 13), low.letteringPlace(Point.sharp(0, 8)), "lifted off the foot, in off the left");
        Point held = low.letteringPlace(Point.sharp(0, 8));
        assertEquals(List.of(Point.sharp(1, 1), Point.sharp(1, 13)), low.lettered(held).design().tubes().get(0)
            .points(), "set there: the H's left stroke a pixel in, up from its foot a pixel up");
        assertSame(low, low.lettered(Point.sharp(0, 8)), "set where asked, it would reach off the grid");
        Editor writing = Editor.of(BLANK).writing("OPEN BAR");
        assertSame(writing, writing.lettered(Point.sharp(0, 24)), "wider than the grid");
        Editor blank = Editor.of(BLANK).writing("  ");
        assertSame(blank, blank.lettered(Point.sharp(0, 24)), "nothing typed but spaces");
    }

    /**
     * Text typed over lines is set as one change, each line its height and a third below the one above, a blank line
     * between taking its room; one line that doesn't fit refuses the whole text, saying why. While typed, the board
     * shows it steady; refused, the design as it is, the text's tubes left to be drawn unlit.
     */
    @Test
    void linesTypedAreSetTogetherAndShownSteadyOrRefusedUnlit() {
        Editor typing = Editor.of(BLANK).animated(Effect.BLINK).lettersHigh(8).writing("I\n\nI");
        Editor set = typing.lettered(Point.sharp(4, 30));
        assertEquals(List.of(List.of(Point.sharp(4, 22), Point.sharp(4, 30)), List.of(Point.sharp(4, 0),
            Point.sharp(4, 8))), set.design().tubes().stream().map(Tube::points).toList(), "an I a line, 11 apart");
        assertTrue(set.design().tubes().stream().allMatch(tube -> tube.effect() == Effect.BLINK), "in the effect");
        assertEquals(BLANK, set.undone().design(), "one change");
        assertEquals(Fit.SET, typing.letteringFit(Point.sharp(4, 30)));
        Design shown = typing.typingShown(Point.sharp(4, 30));
        assertEquals(2, shown.tubes().size());
        assertTrue(shown.tubes().stream().allMatch(tube -> tube.effect() == Effect.STEADY
            && tube.color() == typing.color()), "shown steady, in the next tube's color");
        Point low = Point.sharp(4, 20);
        assertEquals(Fit.OFF_GRID, typing.letteringFit(low), "the last line under the grid");
        assertSame(typing, typing.lettered(low));
        assertEquals(BLANK, typing.typingShown(low), "nothing set shown");
        List<Tube> unlit = typing.colored(RED).typingTubes(low);
        assertEquals(List.of(List.of(Point.sharp(4, 12), Point.sharp(4, 20))), unlit.stream().map(Tube::points)
            .toList(), "the first line's I, the last's below the grid left out");
        assertTrue(unlit.stream().allMatch(tube -> tube.color() == RED), "in the next tube's look");
        assertEquals(Fit.EMPTY, Editor.of(BLANK).writing(" \n ").letteringFit(Point.sharp(4, 30)));
    }

    /**
     * A line set with the text tool, a tube a letter, has all its tubes selected, still selected once Edit is taken up,
     * so the word can be carried or recolored whole.
     */
    @Test
    void aLineSetIsSelectedWhole() {
        Editor lettered = Editor.of(BLANK).writing("HI").lettered(Point.sharp(4, 28));
        int tubes = lettered.design().tubes().size();
        assertTrue(tubes >= 2, tubes + " tubes");
        Editor editing = lettered.using(Tool.EDIT);
        assertEquals(IntStream.range(0, tubes).boxed().toList(), editing.chosen());
        Editor moved = editing.carried(editing.selected(), 0, -4, editing);
        assertEquals(lettered.design().tubes().get(0).points().get(0).y() - 4,
            moved.design().tubes().get(0).points().get(0).y(), "the first letter carried with the last");
    }

    /** A line whose glass would press into a tube already there is not set, and says so; set clear of it, it is. */
    @Test
    void aLineWhoseGlassWouldPressIntoATubeIsNotSet() {
        Editor writing = Editor.of(BLANK).writing("I");
        Point at = writing.letteringPlace(Point.sharp(8, 28));
        List<Point> stroke = writing.lettered(at).design().tubes().get(0).points();
        Point top = stroke.get(0);
        Point bottom = stroke.get(stroke.size() - 1);
        Design beside = BLANK.withTube(Tube.open(BLUE, List.of(Point.sharp(top.x() + 1, top.y()),
            Point.sharp(bottom.x() + 1, bottom.y()))));
        Editor clashing = Editor.of(beside).writing("I");
        assertEquals(Fit.CLASHES, clashing.letteringFit(at));
        assertEquals(clashing, clashing.lettered(at), "not set");
        assertEquals(Fit.SET, clashing.letteringFit(clashing.letteringPlace(Point.sharp(20, 28))), "set clear of it");
    }
}
