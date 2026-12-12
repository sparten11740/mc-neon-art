package dev.neonart.designer.rules;

import static dev.neonart.designer.rules.GesturesFixtures.REACH;
import static dev.neonart.designer.rules.GesturesFixtures.points;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Button;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.lettering.rules.Lettering.Fit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The designer's clipboard keys on its editor (docs/backlog/25-copy-paste-duplicate.md): by the letter the layout
 * types, copy and cut writing the tubes selected, pasted and duplicated tubes floating with the mouse until a click,
 * Enter or Done pastes them, dropped by Escape, undo or a right click, and a pasted line typed while text is.
 */
class GesturesClipTest {
    /** A clipboard in a test: what it holds, whether it takes what is written, and how often it was written. */
    private static final class Held implements Clipboard {
        private Optional<Design> held = Optional.empty();
        private boolean takes = true;
        private int writes;

        @Override
        public Optional<Design> tubes() {
            return held;
        }

        @Override
        public boolean write(Design tubes) {
            writes++;
            held = takes ? Optional.of(tubes) : held;
            return takes;
        }
    }

    // Two bars on a sign two blocks across, the lower one selected in Edit, the gestures on a clipboard.
    private static Gestures twoBars(Clipboard clipboard) {
        Design bars = Design.blank(2, 1).withTubes(List.of(Tube.open(0xFF2D95, List.of(Point.sharp(4, 4),
            Point.sharp(12, 4))), Tube.open(0xFF2D95, List.of(Point.sharp(4, 12), Point.sharp(12, 12)))));
        Gestures gestures = new Gestures(Editor.of(bars).using(Tool.EDIT).selecting(0), clipboard);
        return gestures;
    }

    @Test
    void clipboardKeysGoByTheLetterTheLayoutTypes() {
        assertEquals(Optional.of(Key.COPY), Gestures.keyOf("c", "c", true, false));
        assertEquals(Optional.of(Key.CUT), Gestures.keyOf("x", "x", true, false));
        assertEquals(Optional.of(Key.PASTE), Gestures.keyOf("v", "v", true, false));
        assertEquals(Optional.of(Key.DUPLICATE), Gestures.keyOf("d", "d", true, false));
        assertEquals(Optional.of(Key.PASTE), Gestures.keyOf("period", "v", true, false), "Dvorak V, at US period");
        assertEquals(Optional.empty(), Gestures.keyOf("c", "c", false, false), "no shortcut modifier");
    }

    /**
     * Copy writes the tubes selected to the clipboard and changes nothing; cut writes them and takes them away, one
     * undo step; where the clipboard takes nothing, cut leaves them. With nothing selected, or another tool in hand,
     * the clipboard is left alone. Each says what it came to, once.
     */
    @Test
    void copyAndCutWriteTheTubesSelected() {
        Held clipboard = new Held();
        Gestures gestures = twoBars(clipboard);
        Design before = gestures.editor().design();
        assertTrue(gestures.key(Key.COPY));
        assertEquals(List.of(before.tubes().get(0)), clipboard.held.orElseThrow().tubes());
        assertEquals(before, gestures.editor().design());
        assertEquals(Optional.of(new Gestures.Clipping(Gestures.Clip.COPIED, 1, Fit.SET)), gestures.clipped());
        assertEquals(Optional.empty(), gestures.clipped(), "said once");
        clipboard.takes = false;
        gestures.key(Key.CUT);
        assertEquals(before, gestures.editor().design(), "the clipboard took nothing: the tube stays");
        assertEquals(Gestures.Clip.NOT_WRITTEN, gestures.clipped().orElseThrow().clip());
        clipboard.takes = true;
        gestures.key(Key.CUT);
        assertEquals(List.of(before.tubes().get(1)), gestures.editor().design().tubes());
        assertEquals(Gestures.Clip.CUT, gestures.clipped().orElseThrow().clip());
        gestures.key(Key.UNDO);
        assertEquals(before, gestures.editor().design(), "one undo step");
        int writes = clipboard.writes;
        gestures.set(gestures.editor().selecting(Editor.NONE));
        gestures.key(Key.COPY);
        gestures.set(gestures.editor().using(Tool.DRAW).selecting(0));
        gestures.key(Key.COPY);
        assertEquals(writes, clipboard.writes, "nothing selected in Edit: left alone");
    }

    /**
     * Pasted, the tubes float from where they were copied, moving as far as the mouse does, snapped, finely with Shift,
     * and with the arrows, held on the grid; a click where they press into a tube does nothing, and one where they
     * don't pastes them, one undo step, Edit in hand, them selected. Floating is no step.
     */
    @Test
    void pastedTubesFloatWithTheMouseAndAClickDropsThem() {
        Held clipboard = new Held();
        Gestures gestures = twoBars(clipboard);
        gestures.key(Key.COPY);
        Design before = gestures.editor().design();
        gestures.pointed(8, 8, false);
        assertTrue(gestures.key(Key.PASTE));
        assertEquals(Gestures.Clip.FLOATING, gestures.clipped().orElseThrow().clip());
        Gestures.Floating floating = gestures.floating().orElseThrow();
        assertEquals(List.of(0, 0, Fit.CLASHES), List.of(floating.across(), floating.up(), floating.fit()));
        gestures.press(8.3, 8, Button.LEFT, false, REACH, 0);
        gestures.release();
        assertTrue(gestures.floating().isPresent(), "a click where it clashes does nothing");
        gestures.pointed(17.1, 9.4, false);
        assertEquals(List.of(8, 0), List.of(gestures.floating().orElseThrow().across(),
            gestures.floating().orElseThrow().up()), "snapped");
        gestures.pointed(17.1, 9.4, true);
        assertEquals(List.of(9, 1), List.of(gestures.floating().orElseThrow().across(),
            gestures.floating().orElseThrow().up()), "finely");
        gestures.pointed(31, 8, false);
        assertEquals(20, gestures.floating().orElseThrow().across(), "held on the grid");
        assertTrue(gestures.key(Key.LEFT, false));
        assertTrue(gestures.key(Key.UP, true));
        assertEquals(List.of(16, 1, Fit.SET), List.of(gestures.floating().orElseThrow().across(),
            gestures.floating().orElseThrow().up(), gestures.floating().orElseThrow().fit()));
        assertEquals(before, gestures.editor().design(), "floating is no step");
        gestures.pointed(35, 8, false);
        assertEquals(20, gestures.floating().orElseThrow().across(), "the mouse moves it from the arrow's place");
        gestures.press(35, 8, Button.LEFT, false, REACH, 0);
        gestures.release();
        assertTrue(gestures.floating().isEmpty());
        assertEquals(List.of(Point.sharp(24, 5), Point.sharp(32, 5)), points(gestures, 2));
        assertEquals(List.of(List.of(2), Tool.EDIT), List.of(gestures.editor().chosen(), gestures.editor().tool()));
        assertEquals(Gestures.Clip.PASTED, gestures.clipped().orElseThrow().clip());
        gestures.key(Key.UNDO);
        assertEquals(before, gestures.editor().design(), "one undo step");
    }

    /**
     * The mouse gone off the board, as to Done, leaves the tubes floating where they stand; back on it elsewhere, they
     * move on from there as far as it moves.
     */
    @Test
    void tubesFloatingStayWhileTheMouseIsOffTheBoard() {
        Held clipboard = new Held();
        Gestures gestures = twoBars(clipboard);
        gestures.pointed(8, 8, false);
        gestures.key(Key.DUPLICATE);
        gestures.pointed(16, 8, false);
        gestures.pointerLeft();
        assertEquals(8, gestures.floating().orElseThrow().across(), "where the mouse left it");
        gestures.pointed(2, 2, false);
        assertEquals(8, gestures.floating().orElseThrow().across(), "no jump where it comes back");
        gestures.pointed(10, 2, false);
        assertEquals(List.of(16, 0), List.of(gestures.floating().orElseThrow().across(),
            gestures.floating().orElseThrow().up()), "on from there");
    }

    /**
     * Escape, undo and a right click each drop the tubes floating, nothing pasted and nothing undone; Escape is taken,
     * so the screen doesn't close. Enter pastes them where they paste.
     */
    @Test
    void escapeUndoAndARightClickDropTheTubesFloating() {
        Held clipboard = new Held();
        Gestures gestures = twoBars(clipboard);
        gestures.key(Key.COPY);
        gestures.key(Key.ALL);
        gestures.key(Key.RIGHT);
        Editor moved = gestures.editor();
        for (Runnable dropping : List.<Runnable>of(() -> assertTrue(gestures.key(Key.ESCAPE)),
            () -> gestures.key(Key.UNDO), () -> gestures.press(8, 8, Button.RIGHT, false, REACH, 0))) {
            gestures.key(Key.PASTE);
            dropping.run();
            assertTrue(gestures.floating().isEmpty());
            assertEquals(moved, gestures.editor(), "nothing pasted or undone");
            assertEquals(Gestures.Clip.NOT_PASTED, gestures.clipped().orElseThrow().clip());
        }
        gestures.key(Key.PASTE);
        gestures.key(Key.DOWN);
        gestures.key(Key.FINISH);
        assertEquals(3, gestures.editor().design().tubes().size(), "Enter pastes");
    }

    /**
     * Duplicate floats the tubes selected from where they stand, leaving the clipboard be. The clipboard holding no
     * tubes, or tubes wider than the grid, nothing floats, saying why. Pasting while drawing finishes the tube first.
     */
    @Test
    void duplicateFloatsTheSelectionAndPasteRefusesWhatHasNoRoom() {
        Held clipboard = new Held();
        Gestures gestures = twoBars(clipboard);
        gestures.key(Key.PASTE);
        assertEquals(Gestures.Clip.NO_CLIP, gestures.clipped().orElseThrow().clip());
        assertTrue(gestures.floating().isEmpty());
        gestures.key(Key.DUPLICATE);
        assertEquals(0, clipboard.writes);
        assertEquals(new Gestures.Floating(gestures.editor().copied().orElseThrow(), 0, 0, Fit.CLASHES),
            gestures.floating().orElseThrow());
        gestures.key(Key.ESCAPE);
        clipboard.held = Optional.of(Design.blank(3, 1).withTubes(List.of(Tube.open(0xFF2D95,
            List.of(Point.sharp(2, 4), Point.sharp(44, 4))))));
        gestures.key(Key.PASTE);
        assertEquals(new Gestures.Clipping(Gestures.Clip.NO_ROOM, 0, Fit.OFF_GRID), gestures.clipped().orElseThrow());
        clipboard.held = Optional.of(Design.blank(1, 1).withTubes(List.of(Tube.open(0xFF2D95,
            List.of(Point.sharp(2, 8), Point.sharp(6, 8))))));
        gestures.set(gestures.editor().using(Tool.DRAW));
        gestures.press(20, 8, Button.LEFT, false, REACH, 0);
        gestures.press(28, 8, Button.LEFT, false, REACH, 0);
        gestures.key(Key.PASTE);
        assertEquals(3, gestures.editor().design().tubes().size(), "the tube drawn finished");
        assertTrue(gestures.floating().isPresent());
    }

    /**
     * Done pastes the tubes floating where they paste; where they don't, it says so, and the next drops them; another
     * tool taken up drops them too.
     */
    @Test
    void doneAndAnotherToolEndTheFloat() {
        Held clipboard = new Held();
        Gestures gestures = twoBars(clipboard);
        gestures.key(Key.DUPLICATE);
        assertFalse(gestures.placeFloating(), "on its original");
        gestures.dropFloating();
        assertTrue(gestures.floating().isEmpty());
        assertTrue(gestures.placeFloating(), "nothing floating");
        gestures.key(Key.DUPLICATE);
        gestures.key(Key.RIGHT);
        gestures.key(Key.RIGHT);
        gestures.key(Key.RIGHT);
        assertTrue(gestures.placeFloating());
        assertEquals(3, gestures.editor().design().tubes().size());
        gestures.key(Key.DUPLICATE);
        gestures.set(gestures.editor().using(Tool.DRAW));
        assertTrue(gestures.floating().isEmpty());
    }

    /**
     * A line pasted while text is typed types as much of it as the line has room for, saying how many characters were
     * left out; while no text is typed it types nothing.
     */
    @Test
    void aPastedLineTypesWhatFitsTheLine() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(4, 1)).using(Tool.TEXT));
        assertEquals(0, gestures.typePasted("OPEN"), "nothing typed while no caret is on the board");
        assertEquals("", gestures.typing().text());
        gestures.press(4, 8, Button.LEFT, false, REACH, 0);
        gestures.release();
        assertEquals(0, gestures.typePasted("OPEN "));
        String long_ = "WELCOME TO THE NEON BAR, HAVE FUN TONIGHT";
        assertEquals(long_.length() - (Typing.LINE_LENGTH - 5), gestures.typePasted(long_));
        assertEquals("OPEN " + long_.substring(0, Typing.LINE_LENGTH - 5), gestures.typing().text());
        assertEquals(long_.length(), gestures.typePasted(long_), "a full line takes none of it");
    }

    /**
     * Text waiting for the text tool sets as Done places it, the design changing under tubes floating since they last
     * moved: where they now press into it, they paste nothing and float on, asked of afresh, rather than being dropped
     * as though pasted. The text is an I clashing with a copy of itself, which is then deleted, and the tubes floating
     * are that copy, pasted where the I will set.
     */
    @Test
    void aDropAsksTheDesignAfresh() {
        Gestures scratch = new Gestures(Editor.of(Design.blank(2, 1)).using(Tool.TEXT));
        scratch.press(4, 14, Button.LEFT, false, REACH, 0);
        scratch.type("I");
        List<Tube> glyph = scratch.editor().typingTubes(scratch.typingAt().orElseThrow());
        Held clipboard = new Held();
        clipboard.held = Optional.of(Design.blank(2, 1).withTubes(glyph));
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1).withTubes(glyph)).using(Tool.TEXT), clipboard);
        gestures.press(4, 14, Button.LEFT, false, REACH, 0);
        gestures.type("I");
        gestures.set(gestures.editor().using(Tool.EDIT));
        assertTrue(gestures.typedAt().isPresent(), "the I waits, pressing into its copy");
        gestures.key(Key.ALL);
        gestures.key(Key.DELETE);
        gestures.key(Key.PASTE);
        assertEquals(Fit.SET, gestures.floating().orElseThrow().fit(), "nothing there yet");
        assertTrue(gestures.placeTyping(), "the I sets now");
        assertFalse(gestures.placeFloating());
        assertEquals(Fit.CLASHES, gestures.floating().orElseThrow().fit());
        assertEquals(glyph.size(), gestures.editor().design().tubes().size(), "the I alone");
    }
}
