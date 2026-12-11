package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Button;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.designer.rules.Gestures.TypingKey;
import dev.neonart.designer.rules.Hits.PointHit;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Style;
import dev.neonart.shapes.rules.Shape;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The designer's mouse and keys on its editor: points laid snapped, finely with Shift, and a tube finished by a right
 * click; a point dragged and undone at once, known while dragged, merging into its neighbor ending the drag; a double
 * click, and only one, switching a point; a click selecting the tube nearest or none; a shape's box dragged from a
 * snapped corner, Shift snapping both corners to every pixel and keeping the shape's proportions, and undone at once;
 * a line set with its top left where clicked, snapped; and the keys, Escape taken only while drawing.
 */
class GesturesTest {
    private static final double REACH = 1.5;

    private static Gestures drawn(double... xy) {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)));
        for (int i = 0; i < xy.length; i += 2) {
            gestures.press(xy[i], xy[i + 1], Button.LEFT, false, REACH, 0);
        }
        gestures.press(0, 0, Button.RIGHT, false, REACH, 0);
        return gestures;
    }

    private static Gestures editing(Gestures gestures) {
        gestures.set(gestures.editor().using(Tool.EDIT));
        return gestures;
    }

    private static List<Point> points(Gestures gestures) {
        return points(gestures, 0);
    }

    private static List<Point> points(Gestures gestures, int tube) {
        return gestures.editor().design().tubes().get(tube).points();
    }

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

    @Test
    void pointsAreLaidSnappedAndARightClickFinishesTheTube() {
        Gestures gestures = drawn(4.4, 3.8, 13.9, 6.1, 26, 10);
        assertEquals(List.of(Point.sharp(4, 4), Point.sharp(12, 8), Point.sharp(28, 12)), points(gestures));
        assertFalse(gestures.editor().isDrawing());
    }

    @Test
    void shiftSnapsToEveryPixel() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)));
        gestures.press(5.4, 6.6, Button.LEFT, true, REACH, 0);
        assertEquals(List.of(Point.sharp(5, 7)), gestures.editor().drawing());
    }

    @Test
    void aDraggedPointIsUndoneAtOnce() {
        Gestures gestures = editing(drawn(4, 4, 28, 4, 16, 12));
        Design before = gestures.editor().design();
        gestures.press(16.5, 11.5, Button.LEFT, false, REACH, 1000);
        assertTrue(gestures.isDragging());
        gestures.drag(16.2, 11.9, false);
        gestures.drag(20, 8, false);
        gestures.drag(24, 12, false);
        gestures.release();
        assertEquals(Point.sharp(24, 12), points(gestures).get(2));
        assertTrue(gestures.key(Key.UNDO));
        assertEquals(before, gestures.editor().design());
    }

    @Test
    void aPointDraggedOntoItsNeighborMergesAndTheDragEnds() {
        Gestures gestures = editing(drawn(4, 4, 16, 4, 28, 4));
        gestures.press(16, 4, Button.LEFT, false, REACH, 1000);
        gestures.drag(28, 4, false);
        assertEquals(2, points(gestures).size());
        assertFalse(gestures.isDragging());
        gestures.drag(4, 12, false);
        assertEquals(List.of(Point.sharp(4, 4), Point.sharp(28, 4)), points(gestures), "moved no further");
    }

    @Test
    void theDraggedPointIsKnownUntilItIsLetGoOrMerges() {
        Gestures gestures = editing(drawn(4, 4, 16, 4, 28, 4));
        assertEquals(Optional.empty(), gestures.draggedPoint());
        gestures.press(16, 4, Button.LEFT, false, REACH, 1000);
        assertEquals(Optional.of(new PointHit(0, 1)), gestures.draggedPoint());
        gestures.drag(16, 8, false);
        assertEquals(Optional.of(new PointHit(0, 1)), gestures.draggedPoint(), "still while it moves");
        gestures.release();
        assertEquals(Optional.empty(), gestures.draggedPoint(), "none once let go");
        gestures.press(16, 8, Button.LEFT, false, REACH, 5000);
        gestures.drag(28, 4, false);
        assertEquals(Optional.empty(), gestures.draggedPoint(), "none once merged");
    }

    @Test
    void aDoubleClickOnAPointSwitchesItButSlowerClicksDoNot() {
        Gestures gestures = editing(drawn(4, 4, 28, 4, 16, 12));
        gestures.press(16, 12, Button.LEFT, false, REACH, 1000);
        gestures.release();
        gestures.press(16, 12, Button.LEFT, false, REACH, 1000 + Gestures.DOUBLE_CLICK);
        assertFalse(points(gestures).get(2).sharp(), "switched to smooth");
        gestures.press(16, 12, Button.LEFT, false, REACH, 1100 + Gestures.DOUBLE_CLICK);
        assertFalse(points(gestures).get(2).sharp(), "a third click starts again, not another double");
        gestures.press(16, 12, Button.LEFT, false, REACH, 2000);
        assertFalse(points(gestures).get(2).sharp(), "too slow");
    }

    @Test
    void aClickSelectsTheTubeNearestOrNone() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 4), Point.sharp(28, 4))),
            Tube.open(0x2D6BFF, List.of(Point.sharp(4, 12), Point.sharp(28, 12)))))).using(Tool.EDIT));
        gestures.press(16, 11, Button.LEFT, false, REACH, 0);
        assertEquals(1, gestures.editor().selected());
        assertTrue(gestures.draggedPoint().isEmpty(), "a tube, not a point");
        gestures.release();
        gestures.press(16, 8, Button.LEFT, false, REACH, 0);
        assertEquals(Editor.NONE, gestures.editor().selected());
        assertTrue(gestures.boxingTubes().isPresent(), "a box begun round tubes, not a carry");
        gestures.release();
        assertFalse(gestures.isDragging());
    }

    @Test
    void escapeIsTakenOnlyWhileATubeIsDrawnAndDeleteTakesTheSelectedTubeWhileEditing() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)));
        gestures.press(4, 4, Button.LEFT, false, REACH, 0);
        assertTrue(gestures.key(Key.ESCAPE), "the tube dropped");
        assertFalse(gestures.editor().isDrawing());
        assertFalse(gestures.key(Key.ESCAPE), "nothing to drop: the screen closes");
        Gestures one = drawn(4, 4, 28, 4);
        one.key(Key.DELETE);
        assertEquals(1, one.editor().design().tubes().size(), "drawing, the unshown selection is kept");
        editing(one);
        assertTrue(one.key(Key.DELETE));
        assertTrue(one.editor().design().tubes().isEmpty());
        assertTrue(one.key(Key.UNDO));
        assertEquals(1, one.editor().design().tubes().size());
        assertTrue(one.key(Key.REDO));
        assertTrue(one.editor().design().tubes().isEmpty());
    }

    /**
     * Keys by layout: a letter counts by what the layout types on the key, falling back to the US letter at its place
     * where that is no Latin letter, and undo and redo want the shortcut modifier.
     */
    @Test
    void undoAndRedoGoByTheLetterTheLayoutTypes() {
        assertEquals(Optional.of(Key.UNDO), Gestures.keyOf("z", "z", true, false), "US Z");
        assertEquals(Optional.of(Key.REDO), Gestures.keyOf("z", "z", true, true), "US Shift+Z");
        assertEquals(Optional.of(Key.REDO), Gestures.keyOf("y", "y", true, false), "US Y");
        assertEquals(Optional.of(Key.UNDO), Gestures.keyOf("y", "z", true, false), "German Z, at US Y");
        assertEquals(Optional.of(Key.REDO), Gestures.keyOf("z", "y", true, false), "German Y, at US Z");
        assertEquals(Optional.of(Key.UNDO), Gestures.keyOf("", "Z", true, false), "French Z, at US W");
        assertEquals(Optional.of(Key.UNDO), Gestures.keyOf("z", "я", true, false), "Russian, at US Z");
        assertEquals(Optional.of(Key.UNDO), Gestures.keyOf("z", null, true, false), "a key with no name");
        assertEquals(Optional.empty(), Gestures.keyOf("z", "z", false, false), "no shortcut modifier");
        assertEquals(Optional.empty(), Gestures.keyOf("", "q", true, false));
    }

    /** Enter, Escape, Delete and Backspace go by name, with or without a modifier. */
    @Test
    void namedKeysGoByName() {
        assertEquals(Optional.of(Key.FINISH), Gestures.keyOf("enter", null, false, false));
        assertEquals(Optional.of(Key.ESCAPE), Gestures.keyOf("escape", null, false, false));
        assertEquals(Optional.of(Key.DELETE), Gestures.keyOf("delete", null, true, false));
        assertEquals(Optional.of(Key.DELETE), Gestures.keyOf("backspace", null, false, true));
    }

    /**
     * A point dragged on until its tube would run along another stops, and the gestures say it stopped for pressing,
     * until the button is let go.
     */
    @Test
    void aDragStoppedForPressingIntoATubeSaysSoUntilItEnds() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 2).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 16), Point.sharp(28, 16))),
            Tube.open(0x2D6BFF, List.of(Point.sharp(4, 24), Point.sharp(28, 24)))))).using(Tool.EDIT));
        gestures.press(4, 24, Button.LEFT, false, REACH, 0);
        gestures.drag(4, 17, true);
        assertFalse(gestures.pressing(), "a slant clear of the other");
        gestures.release();
        gestures.press(28, 24, Button.LEFT, false, REACH, 1_000);
        gestures.drag(28, 20, true);
        assertFalse(gestures.pressing(), "still clear");
        gestures.drag(28, 17, true);
        assertTrue(gestures.pressing(), "stopped short of running along it");
        assertEquals(Point.sharp(28, 20), points(gestures, 1).get(1), "where it last pressed into none");
        gestures.release();
        assertFalse(gestures.pressing(), "nothing said once the drag ends");
    }

    /**
     * A press on a tube's glass, away from its points, selects it, and a drag carries it whole, snapped, bracketed only
     * once it has moved; Escape takes the carry back, and a carry let go is undone at once.
     */
    @Test
    void aTubePressedOnItsGlassIsCarriedWhole() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 2).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 16), Point.sharp(28, 16)))))).using(Tool.EDIT));
        gestures.press(16.4, 15.8, Button.LEFT, false, REACH, 0);
        assertEquals(0, gestures.editor().selected());
        assertTrue(gestures.isDragging());
        assertFalse(gestures.isCarrying(), "a press alone moves nothing");
        gestures.drag(20.6, 8.2, false);
        assertTrue(gestures.isCarrying());
        assertEquals(List.of(Point.sharp(8, 8), Point.sharp(32, 8)), points(gestures));
        assertTrue(gestures.key(Key.ESCAPE), "Escape taken by the carry");
        assertEquals(List.of(Point.sharp(4, 16), Point.sharp(28, 16)), points(gestures), "back where it began");
        gestures.press(16, 16, Button.LEFT, false, REACH, 1_000);
        gestures.drag(16, 12, false);
        gestures.drag(16, 4, false);
        gestures.release();
        assertFalse(gestures.isDragging());
        assertEquals(4, points(gestures).get(0).y());
        assertEquals(16, gestures.editor().undone().design().tubes().get(0).points().get(0).y(), "undone at once");
    }

    /**
     * The arrows move the tube selected in Edit a snap, or a pixel with Shift, up as the design counts, each undone
     * alone, and stop at the grid's edge; with none selected they are not taken, so they move the focus.
     */
    @Test
    void theArrowsNudgeTheSelectedTube() {
        assertEquals(Optional.of(Key.LEFT), Gestures.keyOf("left", null, false, false));
        assertEquals(Optional.of(Key.DOWN), Gestures.keyOf("down", null, false, true));
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 2).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 16), Point.sharp(28, 16)))))).using(Tool.EDIT));
        assertFalse(gestures.key(Key.UP), "nothing selected: the arrow moves the focus");
        gestures.press(16, 16, Button.LEFT, false, REACH, 0);
        gestures.release();
        assertTrue(gestures.key(Key.UP));
        assertEquals(List.of(Point.sharp(4, 20), Point.sharp(28, 20)), points(gestures), "a snap up");
        assertTrue(gestures.key(Key.RIGHT, true));
        assertEquals(List.of(Point.sharp(5, 20), Point.sharp(29, 20)), points(gestures), "a pixel right");
        gestures.key(Key.UNDO);
        assertEquals(List.of(Point.sharp(4, 20), Point.sharp(28, 20)), points(gestures), "each nudge undone alone");
        for (int i = 0; i < 3; i++) {
            gestures.key(Key.RIGHT);
        }
        assertEquals(List.of(Point.sharp(8, 20), Point.sharp(32, 20)), points(gestures), "held at the grid's edge");
    }

    // Three bars across a 2×2 grid, at 8, 16 and 24 pixels up, in Edit, none selected.
    private static Gestures threeBars() {
        return new Gestures(Editor.of(Design.blank(2, 2).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8))),
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 16), Point.sharp(28, 16))),
            Tube.open(0xFF2D95, List.of(Point.sharp(4, 24), Point.sharp(28, 24)))))).using(Tool.EDIT));
    }

    /**
     * A press with the shortcut modifier puts the tube under it among those selected, or takes it out, and starts no
     * drag; Ctrl+A selects every tube in Edit, and is not taken with another tool.
     */
    @Test
    void aShortcutPressChoosesTubesAndCtrlASelectsAll() {
        Gestures gestures = threeBars();
        gestures.press(16, 8, Button.LEFT, false, true, REACH, 0);
        assertFalse(gestures.isDragging(), "no drag");
        gestures.release();
        gestures.press(28, 24, Button.LEFT, false, true, REACH, 1_000);
        gestures.release();
        assertEquals(List.of(0, 2), gestures.editor().chosen(), "a point's tube chosen too");
        gestures.press(16, 8, Button.LEFT, false, true, REACH, 2_000);
        gestures.release();
        assertEquals(List.of(2), gestures.editor().chosen(), "chosen again, it leaves");
        assertEquals(Optional.of(Key.ALL), Gestures.keyOf("a", "a", true, false));
        assertTrue(gestures.key(Key.ALL));
        assertEquals(List.of(0, 1, 2), gestures.editor().chosen());
        gestures.set(gestures.editor().using(Tool.DRAW));
        assertFalse(gestures.key(Key.ALL), "not taken while drawing");
    }

    /**
     * A drag from the grid's empty space boxes in the tubes it crosses, drawing its box, in place of those selected,
     * or with them when the press held the shortcut modifier; Escape takes it back.
     */
    @Test
    void aDragFromEmptySpaceBoxesTubesIn() {
        Gestures gestures = threeBars();
        gestures.press(16, 24, Button.LEFT, false, REACH, 0);
        gestures.release();
        gestures.press(10, 4, Button.LEFT, false, REACH, 1_000);
        assertEquals(List.of(), gestures.editor().chosen(), "a press on nothing selects nothing");
        gestures.drag(12, 18, false);
        assertEquals(List.of(0, 1), gestures.editor().chosen());
        assertEquals(List.of(10.0, 4.0, 12.0, 18.0), Arrays.stream(gestures.boxingTubes().orElseThrow()).boxed()
            .toList(), "its box drawn from the press to the mouse");
        gestures.release();
        assertTrue(gestures.boxingTubes().isEmpty());
        gestures.press(10, 20, Button.LEFT, false, true, REACH, 2_000);
        gestures.drag(12, 28, false);
        assertEquals(List.of(0, 1, 2), gestures.editor().chosen(), "added");
        gestures.key(Key.ESCAPE);
        assertEquals(List.of(0, 1), gestures.editor().chosen(), "Escape takes the box back");
    }

    /**
     * A drag from a tube among several selected carries them all, and a press on one let go where it was pressed
     * selects it alone.
     */
    @Test
    void aDragFromOneOfSeveralCarriesThemAllAndAClickSelectsItAlone() {
        Gestures gestures = threeBars();
        gestures.key(Key.ALL);
        gestures.press(16, 16, Button.LEFT, false, REACH, 0);
        gestures.drag(20, 16, false);
        gestures.release();
        assertEquals(List.of(8, 8, 8), gestures.editor().design().tubes().stream().map(t -> t.points().get(0).x())
            .toList(), "all three carried");
        assertEquals(List.of(0, 1, 2), gestures.editor().chosen(), "still all selected");
        gestures.press(20, 8, Button.LEFT, false, REACH, 1_000);
        gestures.release();
        assertEquals(List.of(0), gestures.editor().chosen(), "a plain click on one selects it alone");
    }

    /**
     * Whether a press among several selected narrows them goes by the mouse, not by what changed: a click on a point
     * that jitters under half a snap still selects its tube alone, and a drag that moves nothing, held at the grid's
     * edge, keeps them all; Escape during a box takes back the selection it began with.
     */
    @Test
    void narrowingGoesByTheMouseAndEscapeKeepsTheSelection() {
        Gestures gestures = threeBars();
        gestures.key(Key.ALL);
        gestures.press(4, 8, Button.LEFT, false, REACH, 0);
        gestures.drag(4.6, 8.4, false);
        gestures.release();
        assertEquals(List.of(0), gestures.editor().chosen(), "a jittered click on a point narrows");
        Gestures edge = new Gestures(Editor.of(Design.blank(2, 2).withTubes(List.of(
            Tube.open(0xFF2D95, List.of(Point.sharp(0, 8), Point.sharp(28, 8))),
            Tube.open(0xFF2D95, List.of(Point.sharp(0, 16), Point.sharp(28, 16)))))).using(Tool.EDIT));
        edge.key(Key.ALL);
        edge.press(16, 8, Button.LEFT, false, REACH, 0);
        edge.drag(8, 8, false);
        edge.release();
        assertEquals(0, edge.editor().design().tubes().get(0).points().get(0).x(), "held at the left edge");
        assertEquals(List.of(0, 1), edge.editor().chosen(), "a drag that moved nothing keeps them all");
        gestures.key(Key.ALL);
        gestures.press(10, 4, Button.LEFT, false, REACH, 1_000);
        gestures.drag(12, 10, false);
        gestures.key(Key.ESCAPE);
        assertEquals(List.of(0, 1, 2), gestures.editor().chosen(), "Escape takes the box back to the selection before");
    }

    @Test
    void aShapesBoxIsDraggedFromASnappedCornerAndUndoneAtOnce() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).holding(Shape.RECTANGLE));
        gestures.press(1.2, 14.6, Button.LEFT, false, REACH, 0);
        assertTrue(gestures.isDragging());
        assertTrue(gestures.editor().design().tubes().isEmpty(), "a press alone places nothing");
        gestures.drag(9, 7, false);
        gestures.drag(13.1, 2.9, false);
        assertEquals(List.of(Point.sharp(1, 4), Point.sharp(12, 4), Point.sharp(12, 15), Point.sharp(1, 15)),
            points(gestures), "held a pixel in from the grid's left and top, so no tube is cut");
        gestures.release();
        assertFalse(gestures.isDragging());
        gestures.drag(32, 0, false);
        assertEquals(12, points(gestures).get(1).x(), "a drag after the release moves nothing");
        assertTrue(gestures.editor().undone().design().tubes().isEmpty(), "the whole drag undone at once");
    }

    @Test
    void aPlainClickPlacesTheShapeABlockAcrossCenteredWhereClickedAndAKeyPlacesNothing() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).holding(Shape.CIRCLE));
        gestures.press(16.4, 7.6, Button.LEFT, false, REACH, 0);
        gestures.drag(16.9, 8.2, false);
        gestures.release();
        List<Point> circle = points(gestures);
        assertEquals(9, circle.stream().mapToInt(Point::x).min().orElseThrow(), "round, centered on 16");
        assertEquals(23, circle.stream().mapToInt(Point::x).max().orElseThrow());
        assertEquals(1, circle.stream().mapToInt(Point::y).min().orElseThrow(), "a pixel in from the foot");
        assertEquals(15, circle.stream().mapToInt(Point::y).max().orElseThrow(), "and the top");
        assertTrue(gestures.editor().undone().design().tubes().isEmpty(), "undone at once");
        gestures.press(4, 8, Button.LEFT, false, REACH, 0);
        gestures.key(Gestures.Key.UNDO);
        gestures.release();
        assertTrue(gestures.editor().design().tubes().isEmpty(), "a key while pressed ends it, placing nothing");
    }

    /** A shape's press ends with nothing placed by a button's edit, by Escape, or by a drag off the grid. */
    @Test
    void aShapesPressEndedOtherwiseThanByAPlainReleasePlacesNothing() {
        Editor holding = Editor.of(Design.blank(2, 1)).holding(Shape.CIRCLE);
        Gestures gestures = new Gestures(holding);
        gestures.press(16, 8, Button.LEFT, false, REACH, 0);
        Editor changed = holding.colored(0x2E6BFF);
        gestures.set(changed);
        assertEquals(changed, gestures.editor(), "a button's edit kept as it is, no shape over it");
        gestures.release();
        assertTrue(gestures.editor().design().tubes().isEmpty(), "and the release after places nothing");
        gestures.press(16, 8, Button.LEFT, false, REACH, 0);
        assertTrue(gestures.key(Key.ESCAPE), "Escape taken by the press");
        gestures.release();
        assertTrue(gestures.editor().design().tubes().isEmpty(), "Escape places nothing");
        gestures.press(16, 8, Button.LEFT, false, REACH, 0);
        gestures.drag(28, 2, false);
        assertFalse(gestures.editor().design().tubes().isEmpty(), "a drag shows the shape");
        assertTrue(gestures.key(Key.ESCAPE));
        assertTrue(gestures.editor().design().tubes().isEmpty(), "Escape takes the drag back");
        gestures.press(-0.3, 8, Button.LEFT, false, REACH, 0);
        gestures.drag(-5, 8, false);
        gestures.release();
        assertTrue(gestures.editor().design().tubes().isEmpty(), "dragged off the grid from its edge, no click");
        assertFalse(gestures.key(Key.ESCAPE), "with nothing pressed, Escape is the screen's");
    }

    @Test
    void shiftSnapsBothCornersToEveryPixelKeepingTheShapesProportionsAndARightPressPlacesNothing() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).holding(Shape.HEART));
        gestures.press(1.2, 14.8, Button.LEFT, true, REACH, 0);
        gestures.drag(11.6, 13, true);
        List<Point> heart = points(gestures);
        assertEquals(1, heart.stream().mapToInt(Point::x).min().orElseThrow(), "from the pixel pressed, not snapped");
        assertEquals(12, heart.stream().mapToInt(Point::x).max().orElseThrow(), "as wide as the drag across");
        assertEquals(4, heart.stream().mapToInt(Point::y).min().orElseThrow(), "and as tall, down from 15");
        gestures.release();
        gestures.press(4, 4, Button.RIGHT, false, REACH, 0);
        gestures.drag(20, 0, false);
        assertFalse(gestures.isDragging());
        assertEquals(1, gestures.editor().design().tubes().size());
    }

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
     * away.
     */
    @Test
    void anEscapeRefusedCountsNoMoreOnceAButtonChangesTheText() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(3, 1)).lettersHigh(20));
        gestures.press(4, 8, Button.LEFT, false, REACH, 0);
        gestures.release();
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
