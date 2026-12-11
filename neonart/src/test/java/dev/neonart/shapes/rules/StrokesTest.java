package dev.neonart.shapes.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.shapes.rules.Strokes.Key;
import dev.neonart.shapes.rules.Strokes.Stroke;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tubes written as text: strokes read open or closed, their key points sharp or smooth; text that is neither refused;
 * made into tubes in a look by placing each key point, a stroke placed onto too few points left out; a place on a grid
 * scaled between two edges from the nearer one.
 */
class StrokesTest {
    private static final int PINK = 0xFF2D95;

    @Test
    void strokesAreReadOpenOrClosedTheirPointsSharpOrSmooth() {
        assertEquals(List.of(new Stroke(List.of(new Key(0, 0, true), new Key(4, 0, false), new Key(4, 6, true)), true),
            new Stroke(List.of(new Key(1, 1, true), new Key(2, -2, true)), false)),
            Strokes.parsed("c 0,0 4,0~ 4,6 / o 1,1 2,-2"));
        assertEquals(4, Strokes.right(Strokes.parsed("c 0,0 4,0~ 4,6 / o 1,1 2,-2")));
        assertEquals(6, Strokes.top(Strokes.parsed("c 0,0 4,0~ 4,6 / o 1,1 2,-2")));
    }

    @Test
    void aPlaceIsScaledFromTheNearerEdgeATieGoingToItAndOnPastEitherEnd() {
        assertEquals(List.of(10, 11, 13, 15, 16), List.of(0, 1, 4, 7, 8).stream()
            .map(at -> Strokes.scaled(at, 8, 10, 16)).toList(), "symmetric about the middle, 6 across");
        assertEquals(List.of(8, 24), List.of(Strokes.scaled(-2, 12, 10, 22), Strokes.scaled(14, 12, 10, 22)),
            "two steps past either end");
        assertEquals(5, Strokes.scaled(0, 0, 5, 5), "a grid of no steps");
    }

    @Test
    void textNeitherOpenNorClosedOrNotXyIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> Strokes.parsed("x 0,0 1,1"));
        assertThrows(IllegalArgumentException.class, () -> Strokes.parsed("o 0,0 1"));
    }

    @Test
    void strokesAreMadeIntoTubesInTheLookAStrokeOnTooFewPointsLeftOut() {
        List<Stroke> strokes = Strokes.parsed("o 0,0 2,0~ 4,0 / c 0,0 1,0 1,1");
        List<Tube> doubled = Strokes.placed(strokes, key -> new Point(key.x() * 2, key.y() * 2, key.sharp()), PINK,
            Thickness.BOLD);
        assertEquals(List.of(new Tube(List.of(Point.sharp(0, 0), Point.smooth(4, 0), Point.sharp(8, 0)), false, PINK,
            Thickness.BOLD, Effect.STEADY, Timing.NONE), new Tube(List.of(Point.sharp(0, 0), Point.sharp(2, 0),
            Point.sharp(2, 2)), true, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE)), doubled);
        List<Tube> flattened = Strokes.placed(strokes, key -> Point.sharp(key.x(), 0), PINK, Thickness.BOLD);
        assertEquals(1, flattened.size(), "the loop flattened onto a line, too few points for one");
    }
}
