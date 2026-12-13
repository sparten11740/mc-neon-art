package dev.neonart.designer.rules;

import static dev.neonart.designer.rules.GesturesFixtures.REACH;
import static dev.neonart.designer.rules.GesturesFixtures.points;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Button;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.designer.rules.Gestures.TypingKey;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Style;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Text typed on the board with the text tool: a click putting a caret, typing keys editing it, Escape setting it and
 * undo throwing it away; its place worked out from the click as its font and caret's line change, moved by a click
 * where it doesn't set, and waiting under another tool till Done.
 */
class GesturesTypingTest {
    /**
     * With the text tool, a click puts a caret on the board, snapped, finely with Shift; what is typed then is set by a
     * click elsewhere, as one change, which puts the caret there; a right press does nothing.
     */
    @Test
    void aClickPutsACaretOnTheBoardAndAClickElsewhereSetsWhatWasTyped() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).lettersHigh(8));
        gestures.press(5.2, 13.4, Button.RIGHT, false, REACH, 0);
        assertFalse(gestures.isTyping());
        gestures.press(5.2, 13.4, Button.LEFT, false, REACH, 0);
        assertEquals(Optional.of(Point.sharp(4, 12)), gestures.typingAt(), "snapped");
        assertTrue(gestures.type("i"));
        assertEquals(new Typing("i", 1), gestures.typing());
        assertTrue(gestures.editor().design().tubes().isEmpty(), "not set while typed");
        gestures.press(9.4, 14.6, Button.LEFT, true, REACH, 0);
        assertEquals(List.of(Point.sharp(4, 4), Point.sharp(4, 12)), points(gestures), "set from 4,12, down");
        assertEquals(Optional.of(Point.sharp(9, 15)), gestures.typingAt(), "the caret next where clicked, with Shift");
        assertEquals(Typing.NONE, gestures.typing(), "nothing typed there yet");
        gestures.type("i");
        gestures.press(20, 12, Button.LEFT, false, REACH, 0);
        assertEquals(1, gestures.editor().undone().design().tubes().size(), "the second I a change of its own");
    }

    /**
     * A click putting a caret on a grid too low for a capital at the letters' height fits the letters to it before
     * anything is typed, as the caret shows; text typed that doesn't set is moved by a click, never resized.
     */
    @Test
    void aClickPuttingACaretFitsLettersTooTallForTheGrid() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).lettersHigh(20));
        gestures.press(4, 14, Button.LEFT, false, REACH, 0);
        assertTrue(gestures.isTyping());
        assertEquals(16, gestures.editor().line().height());
        gestures.type("I");
        gestures.set(gestures.editor().lettersHigh(20));
        gestures.press(8, 14, Button.LEFT, false, REACH, 0);
        assertEquals(20, gestures.editor().line().height(), "text typed that doesn't set moved as it stands");
        assertEquals(new Typing("I", 1), gestures.typing());
    }

    /**
     * Typing keys edit what is typed and move its caret; Enter starts a new line. Escape sets it and ends typing; where
     * it doesn't fit, the first Escape keeps it and the next throws it away. Undo throws the typing away, leaving the
     * history be. Another tool sets it, or keeps it for the text tool where it doesn't fit. With no caret on the board,
     * typing takes nothing.
     */
    @Test
    void typingKeysEditEscapeSetsUndoThrowsAwayAndAnotherToolSets() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(3, 2)).lettersHigh(8));
        assertFalse(gestures.type("a"));
        assertFalse(gestures.typingKey(TypingKey.LEFT));
        gestures.press(4, 28, Button.LEFT, false, REACH, 0);
        gestures.type("ab");
        gestures.typingKey(TypingKey.LEFT);
        gestures.typingKey(TypingKey.NEW_LINE);
        assertEquals(new Typing("a\nb", 2), gestures.typing());
        gestures.typingKey(TypingKey.BACKSPACE);
        gestures.typingKey(TypingKey.END);
        assertEquals(new Typing("ab", 2), gestures.typing());
        assertTrue(gestures.key(Key.ESCAPE));
        assertFalse(gestures.isTyping());
        assertEquals(4, gestures.editor().design().tubes().size(), "A and B, two tubes each");
        assertEquals("", gestures.editor().line().text());
        assertFalse(gestures.key(Key.ESCAPE), "the next Escape the designer's own");
        gestures.press(4, 12, Button.LEFT, false, REACH, 0);
        gestures.type("open bar signs");
        assertTrue(gestures.key(Key.ESCAPE));
        assertTrue(gestures.isTyping(), "kept, as it doesn't fit");
        assertTrue(gestures.key(Key.ESCAPE));
        assertFalse(gestures.isTyping(), "thrown away");
        assertEquals(4, gestures.editor().design().tubes().size());
        gestures.press(4, 12, Button.LEFT, false, REACH, 0);
        gestures.type("c");
        assertTrue(gestures.key(Key.UNDO));
        assertFalse(gestures.isTyping());
        assertEquals(4, gestures.editor().design().tubes().size(), "the history left be");
        gestures.press(32, 12, Button.LEFT, false, REACH, 0);
        gestures.type("i");
        gestures.set(gestures.editor().using(Tool.DRAW));
        assertEquals(5, gestures.editor().design().tubes().size(), "set by another tool");
        gestures.set(gestures.editor().lettersHigh(8));
        gestures.press(4, 12, Button.LEFT, false, REACH, 0);
        gestures.type("open bar signs");
        gestures.set(gestures.editor().using(Tool.DRAW));
        assertFalse(gestures.isTyping());
        assertEquals("open bar signs", gestures.editor().line().text(), "kept, as it doesn't fit");
        gestures.set(gestures.editor().lettersHigh(8));
        assertTrue(gestures.isTyping(), "and back with the text tool");
    }

    /**
     * A font picked while typing keeps the text on the grid, its place worked out afresh from the click: lifted for
     * Script's taller letters and descenders, and back where clicked in Capitals again.
     */
    @Test
    void aFontPickedKeepsTypingOnTheGridWorkedOutFromTheClick() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(4, 3)).using(Tool.TEXT));
        gestures.press(20, 14, Button.LEFT, false, REACH, 0);
        gestures.release();
        gestures.type("jo");
        Point clicked = gestures.typingAt().orElseThrow();
        assertEquals(Point.sharp(20, 16), clicked, "where clicked, snapped, in Capitals");
        gestures.set(gestures.editor().inStyle(Style.SCRIPT));
        Point lifted = gestures.typingAt().orElseThrow();
        assertTrue(lifted.y() > clicked.y(), "lifted for Script's taller letters and the j's descender");
        assertEquals(Fit.SET, gestures.editor().letteringFit(lifted));
        gestures.set(gestures.editor().inStyle(Style.TUBE));
        assertEquals(clicked, gestures.typingAt().orElseThrow(), "back where clicked in Capitals");
    }

    /**
     * Where the text typed stands follows the caret's line where nothing is typed before it: Enter on a sign one block
     * high moves the new line onto the grid, and the up arrow brings the first back, its first letter typed there.
     */
    @Test
    void typingFollowsTheCaretsLineOntoTheGrid() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).using(Tool.TEXT));
        gestures.press(4, 8, Button.LEFT, false, REACH, 0);
        gestures.release();
        gestures.typingKey(TypingKey.NEW_LINE);
        assertEquals(Point.sharp(4, 29), gestures.typingAt().orElseThrow(), "the new line on the grid");
        gestures.typingKey(TypingKey.UP);
        assertEquals(Point.sharp(4, 13), gestures.typingAt().orElseThrow(), "the first line back on it");
        gestures.type("A");
        assertEquals(Point.sharp(4, 13), gestures.typingAt().orElseThrow(), "and its first letter there");
    }

    /**
     * A click while the text typed doesn't set moves it there, its caret where it was in it, rather than doing nothing,
     * and Escape then sets it, one refused before the click counting no more: Script's jog running off the grid's
     * side, clicked further left.
     */
    @Test
    void aClickMovesTextThatDoesntSetThere() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(4, 3)).inStyle(Style.SCRIPT));
        gestures.press(20, 14, Button.LEFT, false, REACH, 0);
        gestures.release();
        gestures.type("jog");
        Point right = gestures.typingAt().orElseThrow();
        assertEquals(Fit.OFF_GRID, gestures.editor().letteringFit(right), "runs off the grid's side");
        assertEquals(Editor.OffGrid.SIDE, gestures.editor().letteringOffGrid());
        assertTrue(gestures.key(Key.ESCAPE), "refused, kept");
        assertEquals("jog", gestures.typing().text());
        gestures.press(4, 30, Button.LEFT, false, REACH, 1000);
        gestures.release();
        assertEquals(0, gestures.editor().design().tubes().size(), "not set by the click");
        assertEquals("jog", gestures.typing().text(), "kept");
        assertEquals(3, gestures.typing().caret(), "its caret where it was");
        assertEquals(Point.sharp(4, right.y()), gestures.typingAt().orElseThrow(), "moved where clicked, lifted");
        assertEquals(Fit.SET, gestures.editor().letteringFit(gestures.typingAt().orElseThrow()));
        assertTrue(gestures.key(Key.ESCAPE));
        assertFalse(gestures.editor().design().tubes().isEmpty(), "set there by Escape");
    }

    /**
     * An Escape refused for text that doesn't set counts no more once a button changes it: letters made taller still
     * refuse the next Escape again, and once made small enough to fit, the next Escape sets them, not throwing them
     * away. The letters are made too tall once the caret is put, as putting it fits them.
     */
    @Test
    void anEscapeRefusedCountsNoMoreOnceAButtonChangesTheText() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(3, 1)).lettersHigh(8));
        gestures.press(4, 8, Button.LEFT, false, REACH, 0);
        gestures.release();
        gestures.set(gestures.editor().lettersHigh(20));
        gestures.type("A");
        assertTrue(gestures.key(Key.ESCAPE), "refused: 20 pixels in 16");
        assertEquals("A", gestures.typing().text(), "kept");
        gestures.set(gestures.editor().lettersHigh(24));
        assertTrue(gestures.key(Key.ESCAPE), "refused again: 24 pixels in 16");
        assertEquals("A", gestures.typing().text(), "kept again");
        gestures.set(gestures.editor().lettersHigh(10));
        assertTrue(gestures.key(Key.ESCAPE));
        assertFalse(gestures.editor().design().tubes().isEmpty(), "set, at 10 pixels");
        assertFalse(gestures.isTyping());
    }

    /**
     * Text typed on the board that doesn't set waits where it stands while another tool is in hand; for Done, text that
     * sets is set, as a click elsewhere would, and text that doesn't is kept until thrown away.
     */
    @Test
    void textThatWontSetWaitsUnderAnotherToolAndDoneSetsTextThatFits() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(3, 1)).using(Tool.TEXT).lettersHigh(8));
        assertTrue(gestures.placeTyping(), "nothing typed");
        gestures.press(4, 12, Button.LEFT, false, REACH, 0);
        gestures.type("open bar signs");
        gestures.set(gestures.editor().using(Tool.DRAW));
        assertEquals(gestures.editor().letteringPlace(Point.sharp(4, 12)), gestures.typedAt().orElseThrow(),
            "waiting where it stands");
        assertEquals(Optional.empty(), gestures.typingAt(), "not typed under another tool");
        assertFalse(gestures.placeTyping(), "kept for Done to ask");
        assertEquals(0, gestures.editor().design().tubes().size());
        gestures.dropTyping();
        assertEquals(Optional.empty(), gestures.typedAt(), "thrown away");
        assertEquals("", gestures.editor().line().text());
        gestures.set(gestures.editor().using(Tool.TEXT));
        gestures.press(4, 12, Button.LEFT, false, REACH, 0);
        gestures.type("hi");
        assertTrue(gestures.placeTyping(), "set");
        assertEquals(Optional.empty(), gestures.typedAt());
        assertEquals(4, gestures.editor().design().tubes().size(), "an H's three and an I");
    }
}
