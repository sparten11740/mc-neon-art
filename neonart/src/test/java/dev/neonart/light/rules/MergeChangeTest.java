package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import java.util.List;
import org.junit.jupiter.api.Test;

/** How much a sign's lights merged into fewer change its wall. */
class MergeChangeTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;

    /** Lights of one color merge nearer than lights of two, whose wall changes color. */
    @Test
    void aSignOfOneColorTurnsNearerThanOneOfTwo() {
        assertTrue(DetailLevels.of(stripes(PINK, PINK)).change(1) < DetailLevels.of(stripes(PINK, BLUE)).change(1));
    }

    /**
     * How much a pink and a blue stripe merged change their wall, in blocks: 0.66 with a hue counting as brightness
     * does, not threefold, and 2.42 with the merged light in one stripe's color, not both mixed.
     */
    @Test
    void aHueCountsThreefoldOfLightsMixed() {
        assertEquals(1.15, DetailLevels.of(stripes(PINK, BLUE)).change(1), 0.15);
    }

    /** A blinking tube beside a steady one, or blinking in turn, is told from two steady ones, which merge near. */
    @Test
    void tubesOutOfStepDoNotMergeNear() {
        double steady = beside(Effect.STEADY, Timing.NONE).change(1);
        assertTrue(beside(Effect.BLINK, Timing.NONE).change(1) > 2 * steady, "blinking beside a steady one");
        double inStep = DetailLevels.of(blinking(Timing.NONE, Timing.NONE)).change(1);
        double inTurn = DetailLevels.of(blinking(Timing.NONE, new Timing(6, Speed.NORMAL))).change(1);
        assertTrue(inTurn > 2 * inStep, "blinking in turn: " + inTurn + " against " + inStep);
    }

    /** A tube flickering beside a steady one is told from two steady ones, whichever comes first in the design. */
    @Test
    void aFlickeringTubeDoesNotMergeNear() {
        Tube steady = tube(14, Effect.STEADY, Timing.NONE);
        Tube flickering = tube(20, Effect.FLICKER, Timing.NONE);
        for (List<Tube> tubes : List.of(List.of(steady, flickering), List.of(flickering, steady))) {
            assertTrue(DetailLevels.of(Design.blank(2, 2).withTubes(tubes)).change(1) > 0.5, tubes.toString());
        }
        assertTrue(beside(Effect.FLICKER, Effect.FLICKER) > 0.5, "nor beside another, which stutters at other times");
    }

    /** The finest lights change nothing, nor does a level of as many as the design has. */
    @Test
    void asManyLightsChangeNothing() {
        DetailLevels levels = DetailLevels.of(stripes(PINK, BLUE));
        assertEquals(0, levels.change(SignDetail.MOST));
        assertEquals(0, levels.change(2));
        assertTrue(levels.change(1) > 0);
    }

    // Two tubes along a sign four blocks by two, near its bottom and its top.
    private static Design stripes(int below, int above) {
        return Design.blank(4, 2).withTubes(List.of(Tube.open(below, List.of(Point.sharp(4, 4), Point.sharp(60, 4))),
            Tube.open(above, List.of(Point.sharp(4, 28), Point.sharp(60, 28)))));
    }

    // A steady tube and another close above it, on a sign two blocks square.
    private static DetailLevels beside(Effect effect, Timing timing) {
        return DetailLevels.of(Design.blank(2, 2).withTubes(List.of(tube(14, Effect.STEADY, Timing.NONE),
            tube(20, effect, timing))));
    }

    // How much a tube and another close above it, of an effect each, merged change their wall.
    private static double beside(Effect below, Effect above) {
        return DetailLevels.of(Design.blank(2, 2).withTubes(List.of(tube(14, below, Timing.NONE),
            tube(20, above, Timing.NONE)))).change(1);
    }

    // Two tubes close beside each other on a sign two blocks square, both blinking.
    private static Design blinking(Timing below, Timing above) {
        return Design.blank(2, 2).withTubes(List.of(tube(12, Effect.BLINK, below), tube(20, Effect.BLINK, above)));
    }

    private static Tube tube(int y, Effect effect, Timing timing) {
        return new Tube(List.of(Point.sharp(4, y), Point.sharp(28, y)), false, PINK, Thickness.REGULAR, effect, timing);
    }
}
