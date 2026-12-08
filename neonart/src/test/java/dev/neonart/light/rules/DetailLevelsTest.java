package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.examples.rules.ExampleDesigns;
import dev.neonart.light.rules.LightFit.Segment;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A design's lights at 8, 4, 2 and 1: each coarser level its finer one's nearest pairs merged, shared afresh. */
class DetailLevelsTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final int GREEN = 0x2DFF6A;
    private static final int WHITE = 0xFFE6C4;

    /** Each light of n is one of the two of 2n at its place, or the two merged between their farthest ends. */
    @Test
    void eachLevelMergesThePairsOfTheOneBefore() {
        List<Design> designs = new ArrayList<>(ExampleDesigns.ALL);
        designs.add(stripes(12));
        for (Design design : designs) {
            DetailLevels levels = DetailLevels.of(design);
            for (int stretches = 4; stretches >= 1; stretches /= 2) {
                assertMergedPairs(levels, stretches);
            }
            assertNotNull(levels.fitted(1, 0), "a sign with tubes keeps a light at its least");
        }
    }

    /** Four lights, two by two at either end: each kept whole at 8 and 4, the near ones paired at 2, one at 1. */
    @Test
    void lightsArePairedNearestFirstAndOnlyAsTheyMustBe() {
        Design design = Design.blank(4, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(10, 4))),
            Tube.open(BLUE, List.of(Point.sharp(2, 12), Point.sharp(12, 12))),
            Tube.open(GREEN, List.of(Point.sharp(50, 4), Point.sharp(62, 4))),
            Tube.open(WHITE, List.of(Point.sharp(52, 12), Point.sharp(62, 12)))));
        DetailLevels levels = DetailLevels.of(design);
        assertEquals(4, lit(levels, 8));
        assertEquals(4, lit(levels, 4), "four lights in four stretches, none merged");
        assertEquals(2, lit(levels, 2));
        for (int stretch = 0; stretch < 2; stretch++) {
            Segment pair = levels.fitted(2, stretch);
            double left = Math.min(pair.x1(), pair.x2());
            double right = Math.max(pair.x1(), pair.x2());
            assertTrue(right <= 12 || left >= 50, pair + " pairs two lights of one end");
        }
        Segment last = levels.fitted(1, 0);
        assertEquals(2, Math.min(last.x1(), last.x2()), 1e-4, "the last light spans the sign");
        assertEquals(62, Math.max(last.x1(), last.x2()), 1e-4);
    }

    /** Two lights crossing one cell share its game light; merged into one, it takes the cell's light whole. */
    @Test
    void eachLevelSharesItsCellsAfresh() {
        Design design = Design.blank(1, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 6), Point.sharp(14, 6))),
            Tube.open(BLUE, List.of(Point.sharp(2, 10), Point.sharp(14, 10)))));
        DetailLevels levels = DetailLevels.of(design);
        List<Segment> most = lights(levels, 8);
        assertEquals(2, most.size());
        assertEquals(0.5F, most.get(0).share(), 1e-4, "two lights, a cell's light between them");
        assertEquals(0.5F, most.get(1).share(), 1e-4);
        assertEquals(1, levels.fitted(1, 0).share(), 1e-4, "one light, the cell's light whole");
    }

    /**
     * A level whose merged lights leave a lit cell to the game light stands in for the sign's every cell, each light
     * by length among them all, so its shares add up to one; a level covering every lit cell keeps its cells' shares: a
     * board of eight rows of tubes, two a block row, cut to one light a row, then two, then one.
     */
    @Test
    void aLevelLeavingALitCellUncoveredStandsInForTheSignsBox() {
        List<Tube> rows = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            rows.add(Tube.open(PINK, List.of(Point.sharp(4, 4 + 8 * row), Point.sharp(92, 4 + 8 * row))));
        }
        DetailLevels levels = DetailLevels.of(Design.blank(6, 4).withTubes(rows));
        assertFalse(levels.boxed(8), "every tube's own light");
        assertFalse(levels.boxed(4), "one light through each block row");
        assertTrue(levels.boxed(2), "two lights crossing half the rows");
        assertTrue(levels.boxed(1));
        assertEquals(1, lights(levels, 2).stream().mapToDouble(Segment::share).sum(), 1e-4, "sharing the box's light");
        assertEquals(4, lights(levels, 4).stream().mapToDouble(Segment::share).sum(), 1e-4, "each its row's light");
    }

    /**
     * Each merged pair puts its longer part first, so splitting it leaves its key on the light that looks as it did:
     * two short tubes paired first and two long ones after, the long pair comes first at 2.
     */
    @Test
    void theLongerPartOfAPairComesFirst() {
        Design design = Design.blank(6, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(40, 4))),
            Tube.open(BLUE, List.of(Point.sharp(2, 12), Point.sharp(40, 12))),
            Tube.open(GREEN, List.of(Point.sharp(80, 6), Point.sharp(84, 6))),
            Tube.open(WHITE, List.of(Point.sharp(80, 8), Point.sharp(84, 8)))));
        List<Design> designs = new ArrayList<>(ExampleDesigns.ALL);
        designs.add(stripes(12));
        designs.add(design);
        for (Design each : designs) {
            DetailLevels levels = DetailLevels.of(each);
            for (int stretches = 4; stretches >= 1; stretches /= 2) {
                assertLongerFirst(levels, stretches);
            }
        }
        assertEquals(PINK, DetailLevels.of(design).fitted(2, 0).color(), "the long pair first");
    }

    /** A merged light keeps the color and effect of its longer part. */
    @Test
    void aMergedLightKeepsItsLongerPartsColor() {
        Design design = Design.blank(1, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 6), Point.sharp(14, 6))),
            Tube.open(BLUE, List.of(Point.sharp(2, 10), Point.sharp(6, 10)))));
        assertEquals(PINK, DetailLevels.of(design).fitted(1, 0).color());
    }

    /** A sign without tubes casts nothing at any detail. */
    @Test
    void aBlankSignCastsNothing() {
        DetailLevels levels = DetailLevels.of(Design.blank(2, 1));
        for (int stretches = 8; stretches >= 1; stretches /= 2) {
            for (int stretch = 0; stretch < stretches; stretch++) {
                assertNull(levels.fitted(stretches, stretch));
            }
        }
    }

    // So many parallel tubes of alternating colors across a 6 x 4 sign, more than it keeps lights for.
    private static Design stripes(int count) {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < count; tube++) {
            int y = 4 + tube * 5;
            tubes.add(Tube.open(tube % 2 == 0 ? PINK : BLUE, List.of(Point.sharp(4, y), Point.sharp(92, y))));
        }
        return Design.blank(6, 4).withTubes(tubes);
    }

    // Each light of so many is merged from the two of twice as many at its place, or is the one of them there is.
    private static void assertMergedPairs(DetailLevels levels, int stretches) {
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment merged = levels.fitted(stretches, stretch);
            Segment first = levels.fitted(2 * stretches, 2 * stretch);
            Segment second = levels.fitted(2 * stretches, 2 * stretch + 1);
            assertEquals(first == null && second == null, merged == null, stretches + " stretches");
            assertTrue(merged == null || endsAmong(merged, first, second), merged + " from " + first + " and "
                + second);
        }
    }

    // Each light of so many merged from two lights has its longer part first.
    private static void assertLongerFirst(DetailLevels levels, int stretches) {
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment first = levels.fitted(2 * stretches, 2 * stretch);
            Segment second = levels.fitted(2 * stretches, 2 * stretch + 1);
            assertTrue(first != null || second == null, "a light before an empty stretch");
            assertTrue(first == null || second == null || first.length() >= second.length(), first + " before "
                + second);
        }
    }

    // The lights of so many stretches, in order, the empty ones left out.
    private static List<Segment> lights(DetailLevels levels, int stretches) {
        List<Segment> lights = new ArrayList<>();
        for (int stretch = 0; stretch < stretches; stretch++) {
            Segment light = levels.fitted(stretches, stretch);
            if (light != null) {
                lights.add(light);
            }
        }
        return lights;
    }

    // How many stretches of so many cast a light.
    private static int lit(DetailLevels levels, int stretches) {
        return lights(levels, stretches).size();
    }

    // Whether a light's ends are among the ends of the two it was merged from.
    private static boolean endsAmong(Segment merged, Segment first, Segment second) {
        List<float[]> ends = new ArrayList<>();
        for (Segment part : Stream.of(first, second).filter(Objects::nonNull).toList()) {
            ends.add(new float[] {part.x1(), part.y1()});
            ends.add(new float[] {part.x2(), part.y2()});
        }
        return ends.stream().anyMatch(end -> end[0] == merged.x1() && end[1] == merged.y1())
            && ends.stream().anyMatch(end -> end[0] == merged.x2() && end[1] == merged.y2());
    }
}
