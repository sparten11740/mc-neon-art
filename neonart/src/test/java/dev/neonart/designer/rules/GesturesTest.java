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
import dev.neonart.designer.rules.Hits.PointHit;
import dev.neonart.shapes.rules.Shape;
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
        assertFalse(gestures.isDragging(), "nothing to carry");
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
        assertEquals(Optional.empty(), Gestures.keyOf("", "x", true, false));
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
        Editor changed = holding.colored(0x2D6BFF);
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

    @Test
    void aLineIsSetWithItsTopLeftWhereClickedSnappedAndARightPressSetsNothing() {
        Gestures gestures = new Gestures(Editor.of(Design.blank(2, 1)).writing("I").lettersHigh(8));
        gestures.press(5.2, 13.4, Button.RIGHT, false, REACH, 0);
        assertTrue(gestures.editor().design().tubes().isEmpty());
        gestures.press(5.2, 13.4, Button.LEFT, false, REACH, 0);
        assertEquals(List.of(Point.sharp(4, 4), Point.sharp(4, 12)), points(gestures), "from 4,12, snapped, down");
        gestures.press(9.4, 14.6, Button.LEFT, true, REACH, 0);
        assertEquals(List.of(Point.sharp(9, 7), Point.sharp(9, 15)),
            gestures.editor().design().tubes().get(1).points(), "with Shift, from the pixel clicked");
    }
}
