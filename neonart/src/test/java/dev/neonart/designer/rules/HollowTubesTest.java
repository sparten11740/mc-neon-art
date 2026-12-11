package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tubes drawn unlit on the board, as text typed that won't set: dashed along both edges. */
class HollowTubesTest {
    private static final Grid GRID = new Grid(100, 50, 4, 32, 16);

    /**
     * A level tube 10 pixels long and 2 thick, at 4 units a pixel: dashes 2 units on and 2 off along both its edges,
     * 4 units above and below its middle, the ink edge under each dash first, and nothing between the edges.
     */
    @Test
    void aLevelTubeIsDashedAlongBothEdgesItsThicknessApartOverInk() {
        Tube tube = new Tube(List.of(Point.sharp(2, 8), Point.sharp(12, 8)), false, 0xFF3A1A, Thickness.BOLD,
            Effect.STEADY, Timing.NONE);
        List<Chrome.Fill> fills = HollowTubes.of(GRID, List.of(tube));
        List<Chrome.Fill> dashes = fills.stream().filter(fill -> fill.argb() == Chrome.REFUSED).toList();
        List<Chrome.Fill> ink = fills.stream().filter(fill -> fill.argb() == Chrome.INK).toList();
        int middle = GRID.screenY(8);
        assertEquals(List.of(middle - 4, middle + 4), dashes.stream().map(Chrome.Fill::y0).distinct().sorted().toList(),
            "both edges, half the thickness either side, and nothing between");
        List<Integer> top = dashes.stream().filter(fill -> fill.y0() == middle - 4).map(Chrome.Fill::x0).sorted()
            .toList();
        int left = GRID.screenX(2);
        assertEquals(List.of(left, left + 1, left + 4, left + 5, left + 8, left + 9), top.subList(0, 6),
            "2 units lit, 2 dark, from the tube's start");
        assertEquals(40 / 2 * 2, dashes.size(), "half of each edge's 40 units lit");
        assertEquals(dashes.size(), ink.size(), "an ink edge under each dash");
        assertTrue(fills.indexOf(ink.get(ink.size() - 1)) < fills.indexOf(dashes.get(0)), "the ink drawn first");
    }

    /** A bent tube's dashes run on round its bend, and a thin one's edges lie a pixel's units apart. */
    @Test
    void theDashesRunOnRoundABendAndAThinTubesEdgesLieClose() {
        Tube bent = new Tube(List.of(Point.sharp(2, 2), Point.sharp(2, 12), Point.sharp(12, 12)), false, 0xFF3A1A,
            Thickness.THIN, Effect.STEADY, Timing.NONE);
        List<Chrome.Fill> dashes = HollowTubes.of(GRID, List.of(bent)).stream()
            .filter(fill -> fill.argb() == Chrome.REFUSED).toList();
        int x = GRID.screenX(2);
        assertEquals(List.of(x - 2, x + 2), dashes.stream().filter(fill -> fill.y0() > GRID.screenY(11))
            .map(Chrome.Fill::x0).distinct().sorted().toList(), "the upright's edges, a pixel apart");
        assertTrue(dashes.stream().anyMatch(fill -> fill.y0() == GRID.screenY(12) - 2 && fill.x0() > GRID.screenX(3)),
            "dashes along the level part too");
    }
}
