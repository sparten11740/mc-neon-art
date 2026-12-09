package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Hits.PointHit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A click lands on the nearest point or tube within its reach, the one drawn over the other where two are as near. */
class HitsTest {
    private static final Tube BAR = Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8)));
    private static final Tube RING = Tube.loop(0x2D6BFF, List.of(Point.smooth(16, 4), Point.smooth(24, 12),
        Point.smooth(16, 20), Point.smooth(8, 12)));

    @Test
    void aClickNearAPointHitsIt() {
        Design design = Design.blank(2, 2).withTube(BAR);
        assertEquals(Optional.of(new PointHit(0, 1)), Hits.point(design, 27, 9, 2));
        assertEquals(Optional.empty(), Hits.point(design, 16, 8, 2), "the middle of the bar is no point");
        assertEquals(Optional.empty(), Hits.point(design, 31, 8, 2), "out of reach");
    }

    @Test
    void aClickNearATubesCurveHitsIt() {
        Design design = Design.blank(2, 2).withTubes(List.of(BAR, RING));
        assertEquals(0, Hits.tube(design, 16, 9, 2), "beside the bar's middle");
        assertEquals(1, Hits.tube(design, 16, 20.5, 2), "on the ring's bottom");
        assertEquals(-1, Hits.tube(design, 16, 14, 2), "inside the ring, near neither");
    }

    @Test
    void aClickSelectsTheTubeOfAPointNearItOrElseTheNearestCurve() {
        Tube crossing = Tube.open(0x2D6BFF, List.of(Point.sharp(16, 4), Point.sharp(16, 20)));
        Design design = Design.blank(2, 2).withTubes(List.of(BAR, crossing));
        assertEquals(0, Hits.selected(design, 5, 8.5, 2), "the bar's end point");
        assertEquals(1, Hits.selected(design, 16, 8.5, 2), "no point near: the nearest curve, the crossing tube's");
        assertEquals(-1, Hits.selected(design, 28, 28, 2), "near neither");
    }

    /** A closed tube is hit along its last piece too, from its last point back to its first. */
    @Test
    void aLoopIsHitAlongItsClosingPiece() {
        Tube triangle = Tube.loop(0xFF2D95, List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.sharp(16, 28)));
        assertTrue(Hits.toCurve(triangle, 10, 16) < 0.5, "on the piece from the last point back to the first");
    }

    @Test
    void theTubeDrawnOverTheOtherIsHitWhereBothAreAsNear() {
        Tube under = Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8)));
        Tube over = Tube.open(0x2D6BFF, List.of(Point.sharp(4, 8), Point.sharp(28, 8)));
        Design design = Design.blank(2, 2).withTubes(List.of(under, over));
        assertEquals(1, Hits.tube(design, 16, 8, 2));
        assertEquals(Optional.of(new PointHit(1, 0)), Hits.point(design, 4, 8, 2));
    }
}
