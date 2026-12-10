package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.designer.rules.Chrome.Fill;
import dev.neonart.designer.rules.Chrome.State;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * The chrome's fills: a control in ink without its corners round its face, lit along its top edge while idle or under
 * the mouse; a selected one in the pool, its light rim and its lit foot inside the ink, its glow of two bands drawn
 * apart; a toggle that is on lit only along its foot; a disabled one flat; the keyboard's focus a spark ring outside;
 * a field sunk in ink; a chosen picture's square rings; a point's handle, solid or a window; a selection's brackets;
 * refusals dashed two on, two off from every corner.
 */
class ChromeTest {
    // The color the last fill over a unit gives it, or none where nothing fills it.
    private static OptionalInt at(List<Fill> fills, int x, int y) {
        OptionalInt argb = OptionalInt.empty();
        for (Fill fill : fills) {
            if (x >= fill.x0() && x < fill.x1() && y >= fill.y0() && y < fill.y1()) {
                argb = OptionalInt.of(fill.argb());
            }
        }
        return argb;
    }

    @Test
    void anIdleButtonIsInkWithoutItsCornersRoundItsFaceLitAlongItsTop() {
        List<Fill> button = Chrome.button(10, 20, 40, 20, State.IDLE, false);
        assertEquals(OptionalInt.empty(), at(button, 10, 20), "the top left corner left out");
        assertEquals(OptionalInt.empty(), at(button, 49, 39), "the bottom right corner left out");
        assertEquals(OptionalInt.of(Chrome.INK), at(button, 11, 20), "the top edge in ink");
        assertEquals(OptionalInt.of(Chrome.INK), at(button, 10, 21), "the left edge in ink");
        assertEquals(OptionalInt.of(Chrome.RULE), at(button, 30, 21), "the lit top edge");
        assertEquals(OptionalInt.of(Chrome.RAISED), at(button, 30, 30), "the face");
        assertEquals(OptionalInt.empty(), at(button, 9, 30), "nothing outside it");
    }

    @Test
    void underTheMouseOnlyTheFaceAndItsTopEdgeLightenAStep() {
        List<Fill> button = Chrome.button(10, 20, 40, 20, State.HOVER, false);
        assertEquals(OptionalInt.of(Chrome.HOVER), at(button, 30, 30));
        assertEquals(OptionalInt.of(Chrome.RULE_LIT), at(button, 30, 21));
        assertEquals(OptionalInt.of(Chrome.INK), at(button, 30, 20));
    }

    @Test
    void aSelectedButtonIsLitInsideItsInkAlongItsFootByTwoItsGlowDrawnApart() {
        List<Fill> button = Chrome.button(10, 20, 40, 20, State.SELECTED, false);
        assertEquals(OptionalInt.empty(), at(button, 30, 19), "no glow of its own, so none lies over a neighbor");
        List<Fill> glow = Chrome.glow(10, 20, 40, 20);
        assertEquals(OptionalInt.of(Chrome.POOL), at(glow, 30, 19), "the glow's pool a unit out");
        assertEquals(OptionalInt.of(Chrome.POOL_DIM), at(glow, 30, 18), "its dimmer band a unit further");
        assertEquals(OptionalInt.empty(), at(glow, 8, 18), "the glow's corners left out");
        assertEquals(OptionalInt.empty(), at(glow, 30, 30), "nothing over the control");
        assertEquals(OptionalInt.of(Chrome.INK), at(button, 30, 20), "the ink kept");
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(button, 30, 21), "the rim along the top");
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(button, 11, 30), "and down the sides");
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(button, 30, 37), "the foot's bar");
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(button, 30, 38), "two high");
        assertEquals(OptionalInt.of(Chrome.INK), at(button, 30, 39), "inside the ink");
        assertEquals(OptionalInt.of(Chrome.POOL), at(button, 30, 30), "the face in the pool");
        assertEquals(Chrome.SPARK, Chrome.label(State.SELECTED));
    }

    @Test
    void aToggleThatIsOnKeepsItsFaceLitOnlyAlongItsFoot() {
        List<Fill> on = Chrome.button(10, 20, 40, 20, State.IDLE, true, false);
        assertEquals(OptionalInt.of(Chrome.RAISED), at(on, 30, 30), "the raised face kept");
        assertEquals(OptionalInt.of(Chrome.RULE), at(on, 30, 21), "and its lit top edge");
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(on, 30, 37), "the foot's bar");
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(on, 30, 38));
        assertEquals(OptionalInt.of(Chrome.RAISED), at(on, 11, 30), "no rim");
        assertEquals(OptionalInt.empty(), at(on, 30, 19), "no glow");
        assertEquals(OptionalInt.of(Chrome.HOVER), at(Chrome.button(10, 20, 40, 20, State.HOVER, true, false), 30, 30));
        assertFalse(Chrome.button(10, 20, 40, 20, State.DISABLED, true, false).stream()
            .anyMatch(fill -> fill.argb() == Chrome.LIGHT), "a disabled toggle unlit");
    }

    @Test
    void aDisabledButtonIsFlatAndItsLabelDim() {
        List<Fill> button = Chrome.button(10, 20, 40, 20, State.DISABLED, false);
        assertEquals(OptionalInt.of(Chrome.PANEL), at(button, 30, 21), "no lit edge");
        assertEquals(OptionalInt.of(Chrome.PANEL), at(button, 30, 30));
        assertEquals(Chrome.DISABLED, Chrome.label(State.DISABLED));
        assertEquals(List.of(Chrome.ACCENT, Chrome.ACCENT, Chrome.SPARK, Chrome.DISABLED),
            List.of(State.IDLE, State.HOVER, State.SELECTED, State.DISABLED).stream()
                .map(state -> Chrome.label(state, true)).toList(), "the primary's words pink till chosen or disabled");
        assertEquals(State.DISABLED, Chrome.state(false, true, true), "disabled over chosen and hovered");
        assertEquals(State.SELECTED, Chrome.state(true, true, true), "chosen over hovered");
        assertEquals(State.HOVER, Chrome.state(true, false, true));
        assertEquals(State.IDLE, Chrome.state(true, false, false));
    }

    @Test
    void theKeyboardsFocusIsASparkRingOutsideTheInk() {
        List<Fill> button = Chrome.button(10, 20, 40, 20, State.IDLE, true);
        assertEquals(OptionalInt.of(Chrome.SPARK), at(button, 30, 19));
        assertEquals(OptionalInt.of(Chrome.SPARK), at(button, 50, 30));
        assertEquals(OptionalInt.of(Chrome.INK), at(button, 30, 20));
        assertFalse(Chrome.button(10, 20, 40, 20, State.IDLE, false).stream()
            .anyMatch(fill -> fill.argb() == Chrome.SPARK), "no ring without the focus");
    }

    @Test
    void aFieldIsSunkInInkItsBorderMutedOrSparkAndLitWhileItsToolIs() {
        List<Fill> field = Chrome.field(0, 0, 60, 16, false, false);
        assertEquals(OptionalInt.of(Chrome.MUTED), at(field, 30, 0));
        assertEquals(OptionalInt.of(Chrome.INK), at(field, 30, 8));
        assertEquals(OptionalInt.empty(), at(field, 0, 0), "its corners left out");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(Chrome.field(0, 0, 60, 16, true, false), 30, 0));
        List<Fill> lit = Chrome.field(0, 0, 60, 16, false, true);
        assertEquals(OptionalInt.of(Chrome.LIGHT), at(lit, 30, 13), "the foot's bar");
        assertEquals(OptionalInt.empty(), at(lit, 30, -1), "its glow drawn apart");
    }

    @Test
    void aChosenPicturesRingsAreSquareTheFirstInnermost() {
        List<Fill> rings = Chrome.rings(10, 10, 26, 26, Chrome.INK, Chrome.SPARK, Chrome.INK);
        assertEquals(OptionalInt.of(Chrome.INK), at(rings, 10, 10), "the inner ring's corner kept");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(rings, 9, 9));
        assertEquals(OptionalInt.of(Chrome.INK), at(rings, 8, 8));
        assertEquals(OptionalInt.empty(), at(rings, 12, 12), "the picture left showing");
    }

    @Test
    void aCornersHandleIsASolidSquareAndASmoothPointsARoundedWindowOntoTheTube() {
        List<Fill> corner = Chrome.handle(20, 20, Chrome.SPARK, true);
        List<Fill> smooth = Chrome.handle(20, 20, Chrome.SPARK, false);
        assertEquals(OptionalInt.of(Chrome.SPARK), at(corner, 20, 20), "a corner's solid");
        assertEquals(OptionalInt.of(Chrome.INK), at(corner, 17, 17), "its ink edge square");
        assertEquals(OptionalInt.empty(), at(smooth, 19, 19), "a smooth point's core left showing the tube");
        assertEquals(OptionalInt.empty(), at(smooth, 20, 20));
        assertEquals(OptionalInt.of(Chrome.SPARK), at(smooth, 18, 20), "its ring");
        assertEquals(OptionalInt.empty(), at(smooth, 17, 17), "its ink edge's corners cut");
        assertEquals(OptionalInt.empty(), at(smooth, 22, 22));
        for (List<Fill> handle : List.of(corner, smooth)) {
            assertEquals(OptionalInt.of(Chrome.INK), at(handle, 17, 20), "the ink edge");
            assertEquals(OptionalInt.of(Chrome.INK), at(handle, 20, 22));
            assertEquals(OptionalInt.empty(), at(handle, 23, 20), "one size on every point");
        }
    }

    @Test
    void aSelectionsBracketsAreSparkLsInInkAtTheBoxsCornersLeavingItShowing() {
        List<Fill> brackets = Chrome.brackets(10, 10, 30, 20);
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 8, 8), "the top left corner");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 10, 8), "its arm along the top");
        assertEquals(OptionalInt.of(Chrome.INK), at(brackets, 11, 8), "capped in ink");
        assertEquals(OptionalInt.empty(), at(brackets, 12, 8), "cut down to the corner");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 8, 10), "its arm down the side");
        assertEquals(OptionalInt.of(Chrome.INK), at(brackets, 8, 11));
        assertEquals(OptionalInt.of(Chrome.INK), at(brackets, 9, 9), "in ink on the inside");
        assertEquals(OptionalInt.of(Chrome.INK), at(brackets, 7, 7), "and on the outside");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 31, 21), "the bottom right corner");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 29, 21));
        assertEquals(OptionalInt.of(Chrome.INK), at(brackets, 28, 21));
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 31, 8), "the top right one");
        assertEquals(OptionalInt.of(Chrome.SPARK), at(brackets, 8, 21), "the bottom left one");
        assertTrue(brackets.stream().noneMatch(fill -> fill.x0() < 30 && fill.x1() > 10 && fill.y0() < 20
            && fill.y1() > 10), "the box left showing");
    }

    @Test
    void aRefusalIsDashedTwoOnTwoOff() {
        List<Fill> dashed = Chrome.dashed(0, 0, 20, 12, Chrome.REFUSED);
        assertEquals(OptionalInt.of(Chrome.REFUSED), at(dashed, 0, 0));
        assertEquals(OptionalInt.of(Chrome.REFUSED), at(dashed, 1, 0));
        assertEquals(OptionalInt.empty(), at(dashed, 2, 0));
        assertEquals(OptionalInt.empty(), at(dashed, 3, 0));
        assertEquals(OptionalInt.of(Chrome.REFUSED), at(dashed, 4, 11), "along the foot too");
        assertEquals(OptionalInt.of(Chrome.REFUSED), at(dashed, 19, 4), "and down the sides");
        assertTrue(dashed.stream().allMatch(fill -> fill.x1() <= 20 && fill.y1() <= 12), "within the box");
    }

    @Test
    void aRefusalsDashesStartAtEveryCornerAndMirrorAboutEachSidesMiddle() {
        for (int side : new int[] {5, 8, 9, 12, 20, 37}) {
            List<Fill> dashed = Chrome.dashed(0, 0, side, side + 3, Chrome.REFUSED);
            int bottom = side + 2;
            assertTrue(at(dashed, side - 1, 0).isPresent() && at(dashed, side - 1, bottom).isPresent()
                && at(dashed, 0, bottom).isPresent(), "every corner lit, " + side + " across");
            for (int i = 0; i < side; i++) {
                assertEquals(at(dashed, i, 0), at(dashed, side - 1 - i, 0), "the top mirrored, " + side + " across");
                assertEquals(at(dashed, 0, i), at(dashed, 0, bottom - i), "the side mirrored, " + side + " across");
            }
        }
        List<Fill> dashed = Chrome.dashed(0, 0, 12, 12, Chrome.REFUSED);
        assertEquals(OptionalInt.of(Chrome.REFUSED), at(dashed, 4, 0), "two on, two off from the corner");
        assertEquals(OptionalInt.of(Chrome.REFUSED), at(dashed, 7, 0), "what is left over in the middle");
    }

    @Test
    void aLabelsCapitalsAndTheirShadowSitInTheMiddleOfItsBox() {
        int capitalsAndShadow = 8;
        for (int height = 10; height <= 30; height++) {
            int top = Chrome.textTop(100, height, 9) - 100;
            int bottom = height - top - capitalsAndShadow;
            assertTrue(top == bottom || top == bottom + 1, height + " high: " + top + " above, " + bottom + " below");
        }
    }

    /**
     * A dashed line is lit at both its ends and dashed between, along its longer way, a diagonal as well, each dash
     * over ink, which is all laid first.
     */
    @Test
    void aDashedLineIsLitAtBothEndsAndDashedBetweenOverInk() {
        int red = 0xFFFF0000;
        List<Fill> line = Chrome.dashedLine(10, 20, 40, 5, red);
        List<Fill> lit = line.stream().filter(fill -> fill.argb() == red).toList();
        assertTrue(lit.stream().anyMatch(fill -> fill.x0() == 9 && fill.y0() == 19), "lit at its start");
        assertTrue(lit.stream().anyMatch(fill -> fill.x1() == 41 && fill.y1() == 6), "lit at its end");
        assertTrue(lit.size() > 10 && lit.size() < 31, "dashed between: " + lit.size() + " of 31 steps lit");
        assertEquals(line.subList(lit.size(), line.size()), lit, "each dash over ink laid before");
        assertEquals(2, Chrome.dashedLine(3, 3, 3, 3, red).size(), "a line of no length is a dot over ink");
    }

    /** A refused click's mark is dashed in the refusal's color between ink rings, so it shows on any tube. */
    @Test
    void aRefusedMarkIsDashedBetweenInkRings() {
        List<Fill> mark = Chrome.refusedMark(0, 0, 9, 9);
        assertTrue(mark.stream().anyMatch(fill -> fill.argb() == Chrome.REFUSED), "dashed");
        assertTrue(mark.stream().anyMatch(fill -> fill.argb() == Chrome.INK && fill.x0() == -1), "ink outside");
        assertTrue(mark.stream().anyMatch(fill -> fill.argb() == Chrome.INK && fill.x0() == 1 && fill.y0() == 1),
            "ink inside");
    }
}
