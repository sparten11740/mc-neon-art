package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.examples.rules.ExampleDesigns;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Each light's share of its cells' game light: whole where it lies alone, by length among the lights crossing a cell,
 * its smallest share where it lies in several; never a cell's lights adding up to more than its light. As Luminel
 * counts a light's blocks: one ending on a cell's edge does not count the cell past it, one lying along an edge counts
 * both cells, and one passing within a quarter pixel of a cell counts it.
 */
class StandInSharesTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;

    @Test
    void aLightAloneInItsCellsTakesTheirLightWhole() {
        List<Segment> lights = shared(1, 1, light(PINK, 2, 8, 14, 8));
        assertEquals(1, lights.get(0).share(), 1e-6);
    }

    @Test
    void boxedLightsShareTheSignsLightByLengthWhereverTheyLie() {
        List<Segment> lights = StandInShares.boxed(List.of(light(PINK, 2, 4, 14, 4), light(BLUE, 20, 12, 24, 12)));
        assertEquals(0.75, lights.get(0).share(), 1e-6, "12 of 16 pixels, though alone in its cell");
        assertEquals(0.25, lights.get(1).share(), 1e-6, "4 of 16");
        List<Segment> points = StandInShares.boxed(List.of(light(PINK, 4, 4, 4, 4), light(BLUE, 8, 8, 8, 8)));
        assertEquals(0.5, points.get(0).share(), 1e-6, "alike where none has a length");
    }

    @Test
    void lightsInOneCellShareItsLightByLength() {
        List<Segment> lights = shared(1, 1, light(PINK, 2, 4, 14, 4), light(BLUE, 4, 12, 8, 12));
        assertEquals(0.75, lights.get(0).share(), 1e-6, "12 of 16 pixels");
        assertEquals(0.25, lights.get(1).share(), 1e-6, "4 of 16");
    }

    @Test
    void lightsInSeparateCellsEachTakeTheirsWhole() {
        List<Segment> lights = shared(2, 1, light(PINK, 2, 8, 14, 8), light(BLUE, 18, 8, 30, 8));
        assertEquals(1, lights.get(0).share(), 1e-6);
        assertEquals(1, lights.get(1).share(), 1e-6);
    }

    @Test
    void aLightInSeveralCellsTakesItsSmallestShare() {
        List<Segment> lights = shared(3, 1, light(PINK, 2, 4, 46, 4), light(BLUE, 36, 12, 47, 12));
        assertEquals(0.8, lights.get(0).share(), 1e-6, "44 of the third cell's 55 pixels; alone in the others");
        assertEquals(0.2, lights.get(1).share(), 1e-6, "11 of 55");
    }

    @Test
    void aLightEndingOnAnEdgeDoesNotCountTheCellPastIt() {
        List<Segment> lights = shared(2, 1, light(PINK, 2, 8, 16, 8), light(BLUE, 20, 8, 30, 8));
        assertEquals(1, lights.get(0).share(), 1e-6);
        assertEquals(1, lights.get(1).share(), 1e-6, "the pink ends on the blue's cell's edge");
    }

    @Test
    void aLightAlongAnEdgeCountsInBothCells() {
        List<Segment> lights = shared(1, 2, light(PINK, 2, 16, 14, 16), light(BLUE, 4, 24, 8, 24));
        assertEquals(0.75, lights.get(0).share(), 1e-6, "along the edge, so in the blue's cell too");
        assertEquals(0.25, lights.get(1).share(), 1e-6);
    }

    @Test
    void aLightPassingWithinAQuarterPixelOfACellCountsInIt() {
        Design design = Design.blank(1, 2).withTubes(List.of(Tube.open(PINK, List.of(Point.sharp(2, 15),
            Point.sharp(14, 15))), Tube.open(BLUE, List.of(Point.sharp(4, 24), Point.sharp(8, 24)))));
        List<Segment> near = StandInShares.shared(design, List.of(new Segment(2, 15.8F, 14, 15.8F, PINK, 0, 1),
            light(BLUE, 4, 24, 8, 24)));
        assertEquals(0.75, near.get(0).share(), 1e-6, "0.2 pixels short of the upper cell: in it");
        List<Segment> far = StandInShares.shared(design, List.of(new Segment(2, 15.7F, 14, 15.7F, PINK, 0, 1),
            light(BLUE, 4, 24, 8, 24)));
        assertEquals(1, far.get(0).share(), 1e-6, "0.3 pixels short: not");
    }

    @Test
    void noCellsLightsAddUpToMoreThanItsLight() {
        for (Design design : ExampleDesigns.ALL) {
            List<Segment> lights = LightFit.fit(design);
            for (Cell cell : SignCells.lit(design)) {
                double sum = lights.stream().filter(light -> StandInShares.crosses(light, cell))
                    .mapToDouble(Segment::share).sum();
                assertTrue(sum <= 1 + 1e-6, cell + " of " + design + ": " + sum);
            }
        }
    }

    /** A design of a size with a straight tube along each light, the lights given their shares. */
    private static List<Segment> shared(int width, int height, Segment... lights) {
        Design design = Design.blank(width, height).withTubes(Arrays.stream(lights).map(light -> Tube.open(
            light.color(), List.of(Point.sharp((int) light.x1(), (int) light.y1()), Point.sharp((int) light.x2(),
                (int) light.y2())))).toList());
        return StandInShares.shared(design, List.of(lights));
    }

    private static Segment light(int color, int x1, int y1, int x2, int y2) {
        return new Segment(x1, y1, x2, y2, color, 0, 1);
    }
}
