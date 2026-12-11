package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Editor.Offset;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.effects.rules.Effects;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Style;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes.Box;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Each of the designer's actions, what it does to the design and the editor, and that it is undone and redone. */
class EditorTest {
    private static final int BLUE = 0x2E6BFF;
    private static final int RED = 0xFF3A1A;
    private static final Design BLANK = Design.blank(2, 2);

    private static Editor drawn(Editor editor, int... xy) {
        Editor next = editor;
        for (int i = 0; i < xy.length; i += 2) {
            next = next.laid(Point.sharp(xy[i], xy[i + 1]));
        }
        return next;
    }

    @Test
    void pointsLaidAndFinishedAreAnOpenTubeSelected() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4, 16, 24).finished();
        Tube tube = editor.design().tubes().get(0);
        assertEquals(List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.sharp(16, 24)), tube.points());
        assertFalse(tube.closed());
        assertEquals(Palette.FIRST, tube.color());
        assertEquals(Thickness.REGULAR, tube.thickness());
        assertEquals(0, editor.selected());
        assertFalse(editor.isDrawing());
        assertEquals(BLANK, editor.undone().design());
        assertEquals(editor.design(), editor.undone().redone().design());
    }

    @Test
    void aClickOnTheFirstPointClosesALoopOfThree() {
        Editor two = drawn(Editor.of(BLANK), 4, 4, 28, 4);
        assertEquals(2, two.laid(Point.sharp(4, 4)).drawing().size(), "two points close no loop");
        Editor loop = drawn(two, 16, 24).laid(Point.sharp(4, 4));
        assertTrue(loop.design().tubes().get(0).closed());
        assertEquals(3, loop.design().tubes().get(0).points().size());
        assertFalse(loop.isDrawing());
    }

    @Test
    void aPointOnTheLastIsNotLaidAgain() {
        assertEquals(1, drawn(Editor.of(BLANK), 4, 4, 4, 4).drawing().size());
    }

    /** A tube dropped, or finished with one point, leaves the design as it was and nothing to undo. */
    @Test
    void aTubeDroppedLeavesNothingToUndo() {
        Editor dropped = drawn(Editor.of(BLANK), 4, 4, 28, 4).dropped();
        assertEquals(BLANK, dropped.design());
        assertFalse(dropped.history().canUndo());
        assertEquals(BLANK, drawn(Editor.of(BLANK), 4, 4).finished().design());
    }

    @Test
    void aPlaceSnapsToEveryFourthPixelOrEveryOneFinely() {
        assertEquals(Point.sharp(4, 8), Editor.snapped(BLANK, 5.1, 6.9, false));
        assertEquals(Point.sharp(5, 7), Editor.snapped(BLANK, 5.1, 6.9, true));
        assertEquals(Point.sharp(32, 0), Editor.snapped(BLANK, 40, -3, false), "held to the grid");
    }

    /**
     * A tube finished while drawing, and a look picked for the next, taking up Edit shows the finished tube's own look,
     * the one it is selected with, so the palette and the hex field never show another.
     */
    @Test
    void takingUpEditShowsTheSelectedTubesOwnLook() {
        Editor pen = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished().colored(BLUE).thickened(Thickness.BOLD);
        Editor editing = pen.using(Tool.EDIT);
        assertEquals(0, editing.selected());
        assertEquals(Palette.FIRST, editing.color());
        assertEquals(Thickness.REGULAR, editing.thickness());
        assertEquals(pen.design(), editing.design(), "taking up a tool changes nothing in the design");
        assertEquals(BLUE, pen.using(Tool.DRAW).color(), "drawing on, the pen keeps its look");
    }

    /**
     * Editing, a color picked colors the selected tube and the next; drawing, the next alone, the tube just finished
     * keeping its own, and while a tube is drawn, that tube alone.
     */
    @Test
    void aColorPickedColorsTheSelectedTubeAndTheNext() {
        Editor drawnOne = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished();
        Editor pen = drawnOne.colored(BLUE);
        assertEquals(Palette.FIRST, pen.design().tubes().get(0).color(), "drawing: the finished tube kept");
        assertEquals(BLUE, pen.color());
        assertEquals(Thickness.REGULAR, drawnOne.thickened(Thickness.BOLD).design().tubes().get(0).thickness());
        Editor blue = drawnOne.using(Tool.EDIT).colored(BLUE).using(Tool.DRAW);
        assertEquals(BLUE, blue.design().tubes().get(0).color());
        assertEquals(BLUE, blue.color());
        assertEquals(Palette.FIRST, blue.undone().design().tubes().get(0).color());
        Editor drawing = drawn(blue, 4, 20);
        assertEquals(Editor.NONE, drawing.selected(), "a new tube begun leaves the last one unselected");
        Editor red = drawing.colored(RED);
        assertEquals(blue.design(), red.design(), "the first tube kept blue");
        Editor second = drawn(red, 28, 20).finished().using(Tool.EDIT);
        assertEquals(RED, second.design().tubes().get(1).color());
        assertEquals(Thickness.BOLD, second.thickened(Thickness.BOLD).design().tubes().get(1).thickness());
    }

    /**
     * An effect picked is the next tube's, drawn, shaped or lettered; drawing, the tube just finished keeps its own;
     * editing, the selected tube takes it too, undone in one step; taking up Edit shows the selected tube's own.
     */
    @Test
    void anEffectPickedIsTheNextTubesAndEditingTheSelectedTubesToo() {
        Editor pen = drawn(Editor.of(BLANK).animated(Effect.BLINK), 4, 4, 28, 4).finished();
        assertEquals(Effect.STEADY, Editor.of(BLANK).effect(), "steady to begin with");
        assertEquals(Effect.BLINK, pen.design().tubes().get(0).effect(), "drawn");
        Editor holding = pen.holding(Shape.RECTANGLE);
        assertEquals(Effect.BLINK, holding.shaped(new Box(0, 32, 16, 16), holding).design().tubes().get(1).effect(),
            "shaped");
        Editor lettered = pen.writing("A").lettered(Point.sharp(4, 28));
        assertTrue(lettered.design().tubes().size() > 1 && lettered.design().tubes().stream()
            .allMatch(tube -> tube.effect() == Effect.BLINK), "lettered");
        assertEquals(Effect.BLINK, pen.animated(Effect.PULSE).design().tubes().get(0).effect(), "drawing: kept");
        Editor chasing = pen.using(Tool.EDIT).animated(Effect.CHASE);
        assertEquals(Effect.CHASE, chasing.design().tubes().get(0).effect(), "editing: the selected tube's too");
        assertEquals(Effect.CHASE, chasing.effect());
        assertEquals(Effect.BLINK, chasing.undone().design().tubes().get(0).effect(), "undone in one step");
        Editor steady = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished().animated(Effect.CHASE).using(Tool.EDIT);
        assertEquals(Effect.STEADY, steady.effect(), "taking up Edit shows the selected tube's own");
    }

    /**
     * A delay or speed picked is the next tube's, drawn, shaped or lettered, as an effect is; editing, every selected
     * tube takes it, each keeping its other half of its timing, undone in one step; taking up Edit or selecting a tube
     * shows its own; text shown while typed is untimed, as it is steady.
     */
    @Test
    void aDelayOrSpeedPickedIsTheNextTubesAndEditingEverySelectedTubes() {
        Editor timed = Editor.of(BLANK).animated(Effect.BLINK).delayed(3).sped(Speed.FAST);
        assertEquals(Timing.NONE, Editor.of(BLANK).timing(), "none to begin with");
        Editor pen = drawn(timed, 4, 4, 28, 4).finished();
        assertEquals(new Timing(3, Speed.FAST), pen.design().tubes().get(0).timing(), "drawn");
        Editor holding = pen.holding(Shape.RECTANGLE);
        assertEquals(new Timing(3, Speed.FAST), holding.shaped(new Box(0, 32, 16, 16), holding).design().tubes()
            .get(1).timing(), "shaped");
        Editor lettered = pen.writing("A").lettered(Point.sharp(4, 28));
        assertTrue(lettered.design().tubes().stream().allMatch(tube -> tube.timing().equals(new Timing(3, Speed.FAST))),
            "lettered");
        assertTrue(pen.writing("A").typingShown(Point.sharp(4, 28)).tubes().stream().skip(1)
            .allMatch(tube -> tube.timing().equals(Timing.NONE)), "shown untimed while typed");
        Editor bars = threeBars().choosing(0).choosing(2).sped(Speed.SLOW);
        Editor staggered = bars.delayed(6);
        assertEquals(List.of(new Timing(6, Speed.SLOW), Timing.NONE, new Timing(6, Speed.SLOW)),
            staggered.design().tubes().stream().map(Tube::timing).toList(), "both selected, the middle bar not");
        Editor apart = staggered.selecting(0).delayed(0).selecting(2);
        assertEquals(new Timing(6, Speed.SLOW), apart.timing(), "selecting a tube shows its own");
        assertEquals(new Timing(0, Speed.SLOW), apart.design().tubes().get(0).timing(), "its speed kept");
        assertEquals(bars.design(), staggered.undone().design(), "undone in one step");
        assertEquals(new Timing(3, Speed.FAST), pen.delayed(9).design().tubes().get(0).timing(), "drawing: kept");
        assertEquals(Timing.NONE, drawn(Editor.of(BLANK), 4, 4, 28, 4).finished().delayed(3).using(Tool.EDIT)
            .timing(), "taking up Edit shows the selected tube's own");
    }

    /**
     * A delay shows where the next tube's effect has a cycle, and while editing where any selected tube's has: a
     * blinking bar chosen with a steady one, the steady one selected last, still takes it.
     */
    @Test
    void aDelayShowsWhereAnySelectedTubesEffectHasACycle() {
        assertFalse(Editor.of(BLANK).shows(Effects::takesDelay), "the next tube steady");
        assertTrue(Editor.of(BLANK).animated(Effect.PULSE).shows(Effects::takesDelay), "the next tube pulsing");
        Editor bars = threeBars().selecting(0).animated(Effect.BLINK).selecting(Editor.NONE);
        Editor mixed = bars.choosing(0).choosing(1);
        assertEquals(Effect.STEADY, mixed.effect(), "the steady bar selected last");
        assertTrue(mixed.shows(Effects::takesDelay), "the blinking bar among them");
        assertFalse(bars.choosing(1).choosing(2).shows(Effects::takesDelay), "only steady bars");
    }

    /** A drag's moves after its first change amend it, so the whole drag is undone at once. */
    @Test
    void aDraggedPointIsUndoneAtOnce() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4, 16, 24).finished().using(Tool.EDIT);
        Editor dragged = editor.moved(0, 2, Point.sharp(16, 20), editor);
        dragged = dragged.moved(0, 2, Point.sharp(20, 16), editor);
        assertEquals(Point.sharp(20, 16), dragged.design().tubes().get(0).points().get(2));
        assertEquals(editor.design(), dragged.undone().design());
    }

    /** A drag whose first move snaps where the point was changes nothing until it moves: then it is a change alone. */
    @Test
    void aDragFirstSnappingInPlaceIsUndoneAloneAfterIt() {
        Editor two = drawn(drawn(Editor.of(BLANK), 4, 4, 28, 4).finished(), 4, 20, 28, 20).finished()
            .using(Tool.EDIT);
        Editor dragged = two.moved(1, 1, Point.sharp(28, 20), two);
        dragged = dragged.moved(1, 1, Point.sharp(24, 28), two);
        assertEquals(two.design(), dragged.undone().design(), "the second tube still drawn");
    }

    /** A drag back to where it began leaves nothing of it to undo. */
    @Test
    void aDragBackToWhereItBeganLeavesNothingToUndo() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished().using(Tool.EDIT);
        Editor dragged = editor.moved(0, 1, Point.sharp(20, 12), editor).moved(0, 1, Point.sharp(28, 4), editor);
        assertEquals(editor.history(), dragged.history());
    }

    @Test
    void aPointMovedOntoItsNeighborMergesUnlessTooFewAreLeft() {
        Editor three = drawn(Editor.of(BLANK), 4, 4, 28, 4, 16, 24).finished();
        assertEquals(2, three.moved(0, 2, Point.sharp(28, 4), three).design().tubes().get(0).points().size());
        Editor two = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished();
        assertSame(two, two.moved(0, 1, Point.sharp(4, 4), two), "a tube of one point is no tube");
    }

    @Test
    void aPointIsSwitchedBetweenSharpAndSmooth() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4, 16, 24).finished();
        Editor smooth = editor.toggled(0, 1);
        assertFalse(smooth.design().tubes().get(0).points().get(1).sharp());
        assertTrue(smooth.undone().design().tubes().get(0).points().get(1).sharp());
    }

    @Test
    void theSelectedTubeIsDeleted() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished();
        Editor deleted = editor.deleted();
        assertTrue(deleted.design().tubes().isEmpty());
        assertEquals(Editor.NONE, deleted.selected());
        assertSame(deleted, deleted.deleted(), "nothing selected, nothing deleted");
        assertEquals(editor.design(), deleted.undone().design());
    }

    /**
     * Undoing a tube's deleting keeps the same tube selected, though the one put back shifts it along; undoing a
     * tube's recoloring keeps it selected where it is.
     */
    @Test
    void theSelectionFollowsItsTubeThroughUndo() {
        Editor three = drawn(drawn(drawn(Editor.of(BLANK), 4, 4, 28, 4).finished(), 4, 12, 28, 12).finished(), 4, 20,
            28, 20).finished();
        Editor last = three.selecting(1).deleted().selecting(1);
        Tube selected = last.design().tubes().get(1);
        Editor undone = last.undone();
        assertEquals(selected, undone.design().tubes().get(undone.selected()), "the third tube, now at 2");
        Editor recolored = three.using(Tool.EDIT).selecting(1).colored(RED).undone();
        assertEquals(1, recolored.selected());
        assertEquals(Palette.FIRST, recolored.color(), "editing, the look of the tube as it is back again");
        assertEquals(RED, recolored.redone().color(), "and as it is redone");
    }

    /**
     * A tube kept in a color off the palette, as a sign saved before it was, is selected in that color, which a swatch
     * picked changes; let go, the pen is pink again, and a color off the palette is never the next tube's.
     */
    @Test
    void aTubeKeptInAnOlderColorHoldsItOnlyWhileSelected() {
        Editor older = Editor.of(BLANK.withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 4), Point.sharp(28, 4)))))
            .using(Tool.EDIT);
        Editor held = older.selecting(0);
        assertEquals(0xFF2D95, held.color(), "selected in its own color");
        assertEquals(0xFF2D95, held.thickened(Thickness.BOLD).design().tubes().get(0).color(), "kept when restyled");
        assertEquals(Palette.FIRST, held.selecting(Editor.NONE).color(), "let go, the pen pink");
        assertEquals(Palette.FIRST, held.using(Tool.DRAW).color(), "and drawing");
        assertEquals(Palette.FIRST, held.holding(Shape.CIRCLE).color(), "and placing a shape");
        assertEquals(Palette.FIRST, older.colored(0xFF2D95).color(), "nor taken with none selected");
        assertEquals(RED, held.colored(RED).design().tubes().get(0).color(), "a swatch picked recolors it");
        assertEquals(0xFF2D95, held.colored(RED).undone().color(), "and undone, it is held in its own again");
    }

    /** A design opened whole, as from the library, takes the place of the one in the designer, undone as one change. */
    @Test
    void aDesignTakenWholeIsUndoneAsOneChange() {
        Design opened = Design.blank(3, 2).withBacking(Backing.BOARD).withSwitching(Switching.OFF_WHILE_POWERED)
            .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 4), Point.sharp(40, 28))));
        Editor before = Editor.of(Design.blank(2, 1)).colored(BLUE);
        Editor after = before.replaced(opened);
        assertEquals(opened, after.design());
        assertEquals(BLUE, after.color(), "the tube style in hand kept");
        assertEquals(Design.blank(2, 1), after.undone().design());
        assertEquals(opened, after.undone().redone().design());
    }

    @Test
    void theBackingTheSwitchingTheSizeAndClearingAreEachUndone() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished();
        assertEquals(Backing.BOARD, editor.backed(Backing.BOARD).design().backing());
        assertEquals(editor.design(), editor.backed(Backing.BOARD).undone().design());
        Editor cleared = editor.backed(Backing.BOARD).cleared();
        assertTrue(cleared.design().tubes().isEmpty());
        assertEquals(Backing.BOARD, cleared.design().backing(), "clearing keeps the backing");
        Editor switched = editor.switched(Switching.ON_WHILE_POWERED);
        assertEquals(Switching.ON_WHILE_POWERED, switched.design().switching());
        assertEquals(editor.design(), switched.undone().design());
        assertEquals(Switching.ON_WHILE_POWERED, switched.cleared().design().switching(), "clearing keeps it");
        assertEquals(1, cleared.undone().design().tubes().size());
        assertEquals(4, editor.resized(4, 3).design().width());
        assertSame(editor, editor.resized(9, 1), "past the limits");
        assertEquals(editor.design(), editor.resized(4, 3).undone().design());
    }

    @Test
    void anotherToolFinishesTheTubeBeingDrawn() {
        Editor editing = drawn(Editor.of(BLANK), 4, 4, 28, 4).using(Tool.EDIT);
        assertEquals(1, editing.design().tubes().size());
        assertEquals(Tool.EDIT, editing.tool());
        assertFalse(editing.isDrawing());
    }

    @Test
    void noTubeIsBegunPastTheMostADesignHolds() {
        Editor editor = Editor.of(BLANK);
        for (int i = 0; i < Limits.MAX_TUBES; i++) {
            editor = drawn(editor, 0, i % 32, 4, i % 32).finished();
        }
        assertEquals(Limits.MAX_TUBES, editor.design().tubes().size());
        assertFalse(editor.laid(Point.sharp(8, 8)).isDrawing());
    }

    @Test
    void holdingAShapeTakesUpTheShapeToolFinishingATubeDrawnAndKeepsTheShapeInHand() {
        Editor editor = drawn(Editor.of(BLANK), 4, 4, 28, 4).holding(Shape.HEART);
        assertEquals(Tool.SHAPE, editor.tool());
        assertEquals(Shape.HEART, editor.shape());
        assertFalse(editor.isDrawing());
        assertEquals(1, editor.design().tubes().size(), "the tube drawn, finished");
        assertEquals(Shape.HEART, editor.using(Tool.DRAW).using(Tool.SHAPE).shape(), "kept for the next time");
    }

    @Test
    void theTubeBeingDrawnShowsReachingWhereTheNextClickWouldLayAPoint() {
        Editor one = Editor.of(BLANK).laid(Point.sharp(4, 4));
        assertEquals(BLANK, one.shown(), "one point shows no tube");
        assertEquals(List.of(Point.sharp(4, 4), Point.sharp(12, 4)), one.shownReaching(Point.sharp(12, 4)).tubes()
            .get(0).points(), "reaching the mouse");
        Editor three = one.laid(Point.sharp(12, 4)).laid(Point.sharp(12, 12));
        Tube loop = three.shownReaching(Point.sharp(4, 4)).tubes().get(0);
        assertTrue(loop.closed(), "closed where the click would close it");
        assertEquals(3, loop.points().size());
        assertEquals(three.shown(), three.shownReaching(Point.sharp(12, 12)), "as it is where a click lays nothing");
        assertEquals(BLANK, Editor.of(BLANK).shownReaching(Point.sharp(4, 4)), "nothing drawn yet, nothing shown");
    }

    @Test
    void aShapeDraggedFillsItsBoxInTheNextLookSelectedAndIsUndoneAtOnce() {
        Editor from = drawn(Editor.of(BLANK), 4, 4, 28, 4).finished().colored(BLUE).thickened(Thickness.BOLD)
            .holding(Shape.RECTANGLE);
        Editor editor = from.shaped(new Box(0, 32, 8, 24), from).shaped(new Box(0, 32, 16, 16), from);
        Tube rectangle = editor.design().tubes().get(1);
        assertEquals(List.of(Point.sharp(1, 16), Point.sharp(16, 16), Point.sharp(16, 31), Point.sharp(1, 31)),
            rectangle.points(), "the box held a bold tube's reach in from the grid's left and top");
        assertTrue(rectangle.closed());
        assertEquals(BLUE, rectangle.color());
        assertEquals(Thickness.BOLD, rectangle.thickness());
        assertEquals(1, editor.selected());
        assertEquals(2, editor.design().tubes().size(), "the drag's last box only");
        assertEquals(from.design(), editor.undone().design(), "the whole drag undone at once");
    }

    @Test
    void aBoxTooSmallForTheShapeLeavesTheDesignAsTheDragFoundIt() {
        Editor from = Editor.of(BLANK).holding(Shape.RECTANGLE);
        Editor shrunk = from.shaped(new Box(0, 32, 16, 16), from).shaped(new Box(4, 8, 4, 8), from);
        assertSame(from, shrunk);
        Editor grown = shrunk.shaped(new Box(0, 32, 16, 16), from);
        assertEquals(BLANK, grown.undone().design(), "grown again, still one change");
        assertFalse(grown.undone().history().canUndo());
    }

    @Test
    void aShapeTheLimitsHaveNoRoomForLeavesTheLastBoxThatHad() {
        Editor from = Editor.of(BLANK);
        for (int tube = 0; tube < Limits.MAX_TUBES - 2; tube++) {
            from = drawn(from, 0, 0, 4, 4).finished();
        }
        from = from.holding(Shape.SMILEY);
        Editor low = from.shaped(new Box(0, 2, 32, 0), from);
        assertEquals(Limits.MAX_TUBES, low.design().tubes().size(), "too low for the eyes: the face and smile");
        assertSame(low, low.shaped(new Box(0, 32, 32, 0), from), "all four strokes, two past the limit");
        assertSame(from, from.shaped(new Box(0, 32, 32, 0), from), "no room from the drag's start");
    }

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
     * A point that would press the tube being drawn into another's glass further than a crossing would is not laid,
     * and the editor says why; one crossing the other tube is laid.
     */
    @Test
    void aPointRunningTheTubeAlongAnotherIsNotLaidButOneCrossingItIs() {
        Editor one = drawn(Editor.of(BLANK), 4, 16, 28, 16).finished();
        Editor beside = drawn(one, 4, 17);
        Point along = Point.sharp(28, 17);
        assertTrue(beside.refusesReaching(along), "a pixel from the other tube all along it");
        assertEquals(beside, beside.laid(along), "not laid");
        Editor crossing = drawn(one, 16, 4);
        assertFalse(crossing.refusesReaching(Point.sharp(16, 28)), "crossing it squarely");
        assertEquals(2, crossing.laid(Point.sharp(16, 28)).drawing().size(), "laid");
        assertFalse(one.refusesReaching(along), "nothing refused while nothing is drawn");
    }

    /**
     * A point dragged so its tube would press into another stops where it last pressed into none, and says it was
     * refused for pressing; a point dragged so its tube would be left too few points is refused, but not for that.
     */
    @Test
    void aPointDraggedSoItsTubePressesIntoAnotherStopsWhereItLastDidNot() {
        Editor two = drawn(drawn(Editor.of(BLANK), 4, 16, 28, 16).finished(), 4, 24, 28, 24).finished();
        Editor editing = two.using(Tool.EDIT).selecting(1);
        Editor first = editing.moved(1, 0, Point.sharp(4, 17), editing);
        assertEquals(Point.sharp(4, 17), first.design().tubes().get(1).points().get(0), "a slant clear of the other");
        assertFalse(editing.refusesMoving(1, 0, Point.sharp(4, 17), editing), "that move not refused");
        Editor second = first.moved(1, 1, Point.sharp(28, 17), editing);
        assertEquals(first.design(), second.design(), "the drag stopped short of running along it");
        assertTrue(first.refusesMoving(1, 1, Point.sharp(28, 17), editing), "refused for pressing into the other");
        assertFalse(first.refusesMoving(1, 1, Point.sharp(4, 17), editing), "onto its neighbor: too few points");
    }

    /**
     * A tube carried whole moves every point as far as the drag went, held within the grid, and is undone at once; a
     * carry back to where it began leaves nothing of it to undo.
     */
    @Test
    void aTubeCarriedMovesWholeWithinTheGridAndIsUndoneAtOnce() {
        Editor one = drawn(Editor.of(BLANK), 4, 4, 12, 4, 8, 10).finished().using(Tool.EDIT);
        Editor first = one.carried(0, 4, 2, one);
        assertEquals(List.of(Point.sharp(8, 6), Point.sharp(16, 6), Point.sharp(12, 12)),
            first.design().tubes().get(0).points());
        assertEquals(0, first.selected());
        Editor far = first.carried(0, 40, -9, one);
        assertEquals(List.of(Point.sharp(24, 0), Point.sharp(32, 0), Point.sharp(28, 6)),
            far.design().tubes().get(0).points(), "stopped at the grid's right and bottom edges, its shape kept");
        assertEquals(one.design(), far.undone().design(), "the whole carry undone at once");
        Editor back = far.carried(0, 0, 0, one);
        assertEquals(one.design(), back.design());
        assertEquals(one.undone().design(), back.undone().design(), "nothing of the carry left to undo");
        assertSame(first, first.carried(0, 4, 2, one), "a step that goes nowhere is no change");
    }

    /** A tube carried until it would run along another stops where it last fitted, refused for pressing. */
    @Test
    void aTubeCarriedAlongAnotherStopsWhereItLastFitted() {
        Editor two = drawn(drawn(Editor.of(BLANK), 4, 16, 28, 16).finished(), 4, 24, 28, 24).finished()
            .using(Tool.EDIT);
        Editor near = two.carried(1, 0, -4, two);
        assertEquals(20, near.design().tubes().get(1).points().get(0).y(), "still clear of the other");
        assertSame(near, near.carried(1, 0, -7, two), "a pixel from the other: not made");
        assertTrue(near.refusesCarrying(1, 0, -7, two), "refused for pressing");
        assertFalse(near.refusesCarrying(1, 0, -2, two), "a carry clear of it not refused");
    }

    // Three bars across a 2×2 grid, at 8, 16 and 24 pixels up, in Edit, none selected.
    /**
     * The tubes selected copy as a design of the sign's size holding only them, in the design's order, each whole, with
     * no backing; none selected, nothing.
     */
    @Test
    void theTubesSelectedCopyAsADesignOfTheirOwn() {
        Editor bars = threeBars().backed(Backing.BOARD);
        assertEquals(Optional.empty(), bars.copied(), "none selected");
        Design two = bars.choosing(2).choosing(0).copied().orElseThrow();
        assertEquals(List.of(bars.design().tubes().get(0), bars.design().tubes().get(2)), two.tubes());
        assertEquals(List.of(2, 2, Backing.NONE), List.of(two.width(), two.height(), two.backing()));
    }

    /**
     * A clip pastes moved across and up, after the design's own tubes, every one of them selected, Edit in hand, one
     * change; laid on its original, it presses into it and doesn't paste, though tubes of a clip pressing into each
     * other count for nothing; moved past the grid's edge, it doesn't either.
     */
    @Test
    void aClipPastesWhereItIsClearOfTheTubesThere() {
        Editor bars = threeBars();
        Design lowest = bars.choosing(0).copied().orElseThrow();
        assertEquals(Fit.CLASHES, bars.pasteFit(lowest, 0, 0), "on its original");
        assertSame(bars, bars.pasted(lowest, 0, 0));
        assertEquals(Fit.OFF_GRID, bars.pasteFit(lowest, 0, 28), "past the top");
        assertEquals(Fit.SET, bars.pasteFit(lowest, 0, 24), "at the top, clear of the bar under it");
        Editor pasted = bars.using(Tool.DRAW).pasted(lowest, 0, 24);
        assertEquals(4, pasted.design().tubes().size());
        assertEquals(List.of(Point.sharp(4, 32), Point.sharp(28, 32)), pasted.design().tubes().get(3).points());
        assertEquals(List.of(List.of(3), Tool.EDIT), List.of(pasted.chosen(), pasted.tool()));
        assertEquals(bars.design(), pasted.undone().design(), "one change");
        Design pressing = Design.blank(2, 2).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(4, 4),
            Point.sharp(28, 4))), Tube.open(BLUE, List.of(Point.sharp(4, 5), Point.sharp(28, 5)))));
        Editor blank = Editor.of(BLANK);
        assertEquals(Fit.SET, blank.pasteFit(pressing, 0, 0), "its own tubes pressing into each other");
        assertEquals(List.of(0, 1), blank.pasted(pressing, 0, 0).chosen());
    }

    /**
     * A clip from a larger sign is held onto the grid nearest where it was copied, as a carry stops at the grid's edge,
     * and one wider than the grid has no room; nor one taking the design past its tubes or points.
     */
    @Test
    void aClipIsHeldOntoTheGridAndRefusedWithoutRoom() {
        Editor blank = Editor.of(BLANK);
        Design farRight = Design.blank(4, 1).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(50, 4),
            Point.sharp(60, 12)))));
        assertEquals(Fit.SET, blank.pasteRoom(farRight));
        assertEquals(new Offset(-28, 0), blank.heldIn(farRight, 0, 0));
        assertEquals(Fit.OFF_GRID, blank.pasteFit(farRight, 0, 0), "where it was, off this grid");
        assertEquals(Fit.SET, blank.pasteFit(farRight, -28, 0));
        Design wide = Design.blank(3, 1).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(2, 4),
            Point.sharp(44, 4)))));
        assertEquals(Fit.OFF_GRID, blank.pasteRoom(wide), "wider than the grid");
        List<Tube> dots = IntStream.range(0, Limits.MAX_TUBES - 1).mapToObj(i -> Tube.open(RED,
            List.of(Point.sharp(i % 32, i / 32), Point.sharp(i % 32, i / 32 + 1)))).toList();
        Editor full = Editor.of(BLANK.withTubes(dots));
        Design two = Design.blank(2, 2).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(4, 30),
            Point.sharp(8, 30))), Tube.open(RED, List.of(Point.sharp(20, 30), Point.sharp(24, 30)))));
        assertEquals(Fit.PAST_LIMITS, full.pasteRoom(two), "one tube too many");
        assertEquals(Fit.SET, full.pasteRoom(two.withTubes(two.tubes().subList(0, 1))), "the last one");
    }

    /**
     * While a clip floats, the board shows it pasted steady and untimed where it pastes, as typed text shows, and the
     * design as it is where it doesn't.
     */
    @Test
    void aFloatingClipShowsSteadyWhereItPastesAndNotWhereItDoesnt() {
        Editor bars = threeBars().choosing(0).animated(Effect.BLINK).delayed(6);
        Design lowest = bars.copied().orElseThrow();
        Design shown = bars.pasteShown(lowest, 0, 24);
        assertEquals(List.of(Effect.STEADY, Timing.NONE), List.of(shown.tubes().get(3).effect(),
            shown.tubes().get(3).timing()));
        assertEquals(Effect.BLINK, bars.pasted(lowest, 0, 24).design().tubes().get(3).effect(), "pasted as it is");
        assertEquals(bars.design(), bars.pasteShown(lowest, 0, 0), "on its original");
    }

    private static Editor threeBars() {
        return drawn(drawn(drawn(Editor.of(BLANK), 4, 8, 28, 8).finished(), 4, 16, 28, 16).finished(), 4, 24, 28, 24)
            .finished().using(Tool.EDIT).selecting(Editor.NONE);
    }

    /**
     * Tubes chosen one by one, as Ctrl clicks choose them, join those selected, the last chosen the one selected with
     * its look the next tube's; chosen again, one leaves them, the last left selected; Ctrl+A selects them all.
     */
    @Test
    void tubesChosenJoinAndLeaveThoseSelected() {
        Editor bars = threeBars();
        Editor two = bars.choosing(0).choosing(2);
        assertEquals(List.of(0, 2), two.chosen());
        assertEquals(2, two.selected());
        assertEquals(List.of(0), two.also());
        Editor one = two.choosing(2);
        assertEquals(List.of(0), one.chosen(), "chosen again, it leaves");
        assertEquals(0, one.selected());
        assertEquals(List.of(), one.choosing(0).chosen(), "the last one leaving leaves none");
        assertEquals(List.of(0, 1, 2), bars.choosingAll().chosen());
        assertEquals(2, bars.choosingAll().selected(), "the last the one selected");
        assertEquals(List.of(1), two.selecting(1).chosen(), "a plain selection selects one alone");
        assertEquals(List.of(0, 2), two.focusing(0).chosen(), "focused, the others stay");
        assertEquals(0, two.focusing(0).selected());
    }

    /**
     * A color, a thickness or an effect picked restyles every tube selected, Delete takes them all, and one undo
     * brings each back; a thickness that would press any of them into more tubes restyles none.
     */
    @Test
    void aLookOrDeleteActsOnEveryTubeSelected() {
        Editor two = threeBars().choosing(0).choosing(2);
        Editor blue = two.colored(BLUE);
        assertEquals(List.of(BLUE, Palette.FIRST, BLUE), blue.design().tubes().stream().map(Tube::color).toList());
        assertEquals(two.design(), blue.undone().design(), "one undo");
        assertEquals(List.of(0, 2), blue.chosen(), "still both selected");
        Editor blinking = two.animated(Effect.BLINK);
        assertEquals(List.of(Effect.BLINK, Effect.STEADY, Effect.BLINK),
            blinking.design().tubes().stream().map(Tube::effect).toList());
        Editor bold = two.thickened(Thickness.BOLD);
        assertEquals(List.of(Thickness.BOLD, Thickness.REGULAR, Thickness.BOLD),
            bold.design().tubes().stream().map(Tube::thickness).toList());
        Editor deleted = two.deleted();
        assertEquals(1, deleted.design().tubes().size());
        assertEquals(16, deleted.design().tubes().get(0).points().get(0).y(), "the middle bar left");
        assertEquals(List.of(), deleted.chosen());
        assertEquals(two.design(), deleted.undone().design());
        Editor thin = Editor.of(BLANK).thickened(Thickness.THIN);
        Editor close = drawn(drawn(thin, 4, 8, 28, 8).finished(), 4, 9, 28, 9).finished().using(Tool.EDIT)
            .selecting(0).choosing(1);
        assertSame(close, close.thickened(Thickness.REGULAR), "a pixel apart, regular would press: neither restyled");
    }

    /**
     * A tube carried with others selected carries them all, held within the grid by them all, and keeps them selected;
     * one carried that isn't among them carries alone.
     */
    @Test
    void aTubeCarriedAmongSeveralCarriesThemAll() {
        Editor two = threeBars().choosing(0).choosing(1);
        Editor up = two.carried(0, 0, 4, two);
        assertEquals(List.of(12, 20, 24), up.design().tubes().stream().map(t -> t.points().get(0).y()).toList());
        assertEquals(List.of(0, 1), up.chosen());
        assertEquals(0, up.selected());
        Editor down = two.carried(1, 0, -20, two);
        assertEquals(List.of(0, 8, 24), down.design().tubes().stream().map(t -> t.points().get(0).y()).toList(),
            "held at the bottom by the lower bar");
        Editor alone = two.carried(2, 0, 4, two);
        assertEquals(List.of(8, 16, 28), alone.design().tubes().stream().map(t -> t.points().get(0).y()).toList());
        assertEquals(List.of(2), alone.chosen(), "selected alone");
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

    /**
     * Tubes boxed in by a drag on the grid's empty space are those whose curves pass through the box, in place of those
     * selected as it began, or with them when it adds; a box round nothing selects none.
     */
    @Test
    void tubesBoxedInAreThoseTheBoxCrosses() {
        Editor bars = threeBars().selecting(2);
        assertEquals(List.of(0, 1), bars.boxing(10, 4, 12, 18, bars, false).chosen());
        assertEquals(List.of(0, 1, 2), bars.boxing(12, 18, 10, 4, bars, true).chosen(), "either way round, added");
        assertEquals(List.of(), bars.boxing(10, 10, 12, 14, bars, false).chosen(), "between the bars");
        assertEquals(List.of(2), bars.boxing(10, 10, 12, 14, bars, true).chosen());
    }

    /** A shape's box whose glass would press into a tube already there is refused for that, one clear of it not. */
    @Test
    void aShapePressingIntoATubeIsRefusedForPressing() {
        Editor holding = drawn(Editor.of(BLANK), 4, 16, 28, 16).finished().holding(Shape.RECTANGLE);
        assertTrue(holding.refusesShaping(new Box(4, 17, 28, 28), holding), "its top a pixel under the tube");
        assertSame(holding, holding.shaped(new Box(4, 17, 28, 28), holding), "and not placed");
        assertFalse(holding.refusesShaping(new Box(4, 22, 28, 28), holding), "its top clear of the tube");
    }

    /** A design that already presses tubes together, as one saved before, can still be edited so as to press less. */
    @Test
    void aDesignAlreadyPressingTubesTogetherCanStillBeEditedToPressLess() {
        Design pressed = BLANK.withTubes(List.of(Tube.open(BLUE, List.of(Point.sharp(4, 16), Point.sharp(28, 16))),
            Tube.open(RED, List.of(Point.sharp(4, 17), Point.sharp(28, 17)))));
        Editor editing = Editor.of(pressed).using(Tool.EDIT).selecting(1);
        Editor eased = editing.moved(1, 1, Point.sharp(28, 22), editing);
        assertEquals(Point.sharp(28, 22), eased.design().tubes().get(1).points().get(1), "moved apart");
        assertFalse(editing.toggled(1, 0).design().tubes().get(1).points().get(0).sharp(), "switched as before");
        assertEquals(Thickness.THIN, editing.thickened(Thickness.THIN).design().tubes().get(1).thickness(), "thinned");
    }

    /** A tube is not made bolder where that would press it into the tube beside it, but as bold as leaves room. */
    @Test
    void aTubeIsNotMadeSoBoldItPressesIntoTheTubeBesideIt() {
        Design near = BLANK.withTubes(List.of(diagonal(BLUE, 4), diagonal(RED, 6)));
        Editor editing = Editor.of(near).using(Tool.EDIT).selecting(0);
        assertEquals(near, editing.thickened(Thickness.BOLD).design(), "bold, it would press into the other");
        assertEquals(Thickness.REGULAR, editing.thickened(Thickness.REGULAR).design().tubes().get(0).thickness());
    }

    // A thin tube slanting down to the right from a pixel along the top.
    private static Tube diagonal(int color, int x) {
        return Tube.open(color, List.of(Point.sharp(x, 4), Point.sharp(x + 20, 24))).withThickness(Thickness.THIN);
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

    /** A shape placed over one just like it is not, as their glass would fill the same room; inside it, it is. */
    @Test
    void aShapePlacedOverOneJustLikeItIsNotPlacedButBesideItIs() {
        Editor holding = Editor.of(BLANK).holding(Shape.RECTANGLE);
        Box box = new Box(4, 4, 28, 28);
        Editor once = holding.shaped(box, holding);
        assertEquals(1, once.design().tubes().size(), "placed on a blank design");
        assertEquals(once.design(), once.shaped(box, once).design(), "not placed over itself");
        assertEquals(2, once.shaped(new Box(10, 10, 22, 22), once).design().tubes().size(), "placed inside it");
    }
}
