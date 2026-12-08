package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.ExampleDesigns;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A design's tubes as a few segment lights: along them, by color, merged where they run together, longest first. */
class LightFitTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final int GREEN = 0x2DFF6A;
    private static final int WHITE = 0xFFE6C4;

    /**
     * Tubes along a sign's border, and one across a corner, are kept half a pixel inside it, so no light stands in for
     * a block beyond the sign; one along the edge between its rows is left on it, standing in for both.
     */
    @Test
    void lightsAreKeptHalfAPixelInsideTheBorderButNotOffInnerEdges() {
        Design design = Design.blank(1, 2).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(0, 0), Point.sharp(16, 0))),
            Tube.open(BLUE, List.of(Point.sharp(16, 4), Point.sharp(16, 28))),
            Tube.open(GREEN, List.of(Point.sharp(0, 24), Point.sharp(8, 32))),
            Tube.open(WHITE, List.of(Point.sharp(2, 16), Point.sharp(14, 16)))));
        for (Segment light : LightFit.fit(design)) {
            for (float x : new float[] {light.x1(), light.x2()}) {
                assertTrue(x >= 0.5F && x <= 15.5F, light + " within half a pixel of the sides");
            }
            for (float y : new float[] {light.y1(), light.y2()}) {
                assertTrue(y >= 0.5F && y <= 31.5F, light + " within half a pixel of the top or bottom");
            }
        }
        Segment middle = LightFit.fit(design).stream().filter(light -> light.color() == WHITE).findFirst()
            .orElseThrow();
        assertEquals(16, middle.y1(), 0, "the edge between the rows kept");
        assertEquals(16, middle.y2(), 0);
    }

    @Test
    void aStraightTubeIsOneLight() {
        List<Segment> lights = LightFit.fit(Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
            Point.sharp(28, 8)))));
        assertEquals(1, lights.size());
        Segment light = lights.get(0);
        assertEquals(PINK, light.color());
        assertEquals(0, light.rank());
        assertEquals(4, Math.min(light.x1(), light.x2()), 1e-4);
        assertEquals(28, Math.max(light.x1(), light.x2()), 1e-4);
        assertEquals(8, light.y1(), 1e-4);
        assertEquals(8, light.y2(), 1e-4);
    }

    /** A smooth ring a block and a half across: a few lights round it, none farther from it than half a block. */
    @Test
    void aRingIsAFewLightsCloseRoundIt() {
        Tube ring = Tube.loop(PINK, List.of(Point.smooth(36, 16), Point.smooth(24, 28), Point.smooth(12, 16),
            Point.smooth(24, 4)));
        List<Segment> lights = LightFit.fit(Design.blank(3, 2).withTube(ring));
        assertTrue(lights.size() >= 3 && lights.size() <= LightFit.MOST, lights.size() + " lights");
        float[] path = TubePath.sample(ring, 0.5);
        for (Segment light : lights) {
            for (double t = 0; t <= 1; t += 0.1) {
                double x = light.x1() + (light.x2() - light.x1()) * t;
                double y = light.y1() + (light.y2() - light.y1()) * t;
                assertTrue(toPath(x, y, path) <= Limits.PIXELS / 2.0 + 1e-3, "a light strays from the ring");
            }
        }
    }

    /** A sharp tube out to 30 px and back to 10 px: lit all the way out, though its ends lie on the way back. */
    @Test
    void aTubeDoublingBackIsLitToItsFarthestPoint() {
        List<Segment> lights = LightFit.fit(Design.blank(2, 2).withTube(Tube.open(PINK, List.of(Point.sharp(2, 20),
            Point.sharp(30, 20), Point.sharp(10, 20)))));
        double farthest = lights.stream().mapToDouble(light -> Math.max(light.x1(), light.x2())).max().orElse(0);
        double nearest = lights.stream().mapToDouble(light -> Math.min(light.x1(), light.x2())).min().orElse(99);
        assertEquals(30, farthest, 1e-4, "out to the turn");
        assertEquals(2, nearest, 1e-4, "back to its start");
    }

    /** Five short tubes on one line, 2 px apart end to end, drawn in no order: one light along all of them. */
    @Test
    void shortTubesEndToEndInAnyOrderAreOneLight() {
        int[] starts = {12, 0, 24, 6, 18};
        List<Tube> tubes = new ArrayList<>();
        for (int start : starts) {
            tubes.add(Tube.open(PINK, List.of(Point.sharp(start, 8), Point.sharp(start + 4, 8))));
        }
        List<Segment> lights = LightFit.fit(Design.blank(2, 1).withTubes(tubes));
        assertEquals(1, lights.size(), lights.toString());
        assertEquals(LightFit.INSIDE, Math.min(lights.get(0).x1(), lights.get(0).x2()), 1e-4, "held off the border");
        assertEquals(28, Math.max(lights.get(0).x1(), lights.get(0).x2()), 1e-4);
    }

    @Test
    void twoColorsNeverShareALight() {
        Design both = Design.blank(2, 2).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))),
            Tube.open(BLUE, List.of(Point.sharp(4, 10), Point.sharp(28, 10)))));
        List<Segment> lights = LightFit.fit(both);
        assertEquals(2, lights.size(), "tubes 2 px apart in two colors stay two lights");
        assertTrue(lights.stream().anyMatch(light -> light.color() == PINK && light.y1() == 8));
        assertTrue(lights.stream().anyMatch(light -> light.color() == BLUE && light.y1() == 10));
        assertTrue(lights.stream().allMatch(light -> light.rank() == 0), "each the first of its color");
    }

    /** Two tubes of one color side by side, 2 px apart, running the same way: one light between them. */
    @Test
    void closeTubesOfOneColorRunningTheSameWayAreOneLight() {
        Design pair = Design.blank(2, 2).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))),
            Tube.open(PINK, List.of(Point.sharp(28, 10), Point.sharp(6, 10)))));
        List<Segment> lights = LightFit.fit(pair);
        assertEquals(1, lights.size());
        Segment light = lights.get(0);
        assertEquals(4, Math.min(light.x1(), light.x2()), 1e-3);
        assertEquals(28, Math.max(light.x1(), light.x2()), 1e-3);
        assertEquals(9, (light.y1() + light.y2()) / 2, 1e-3);
    }

    @Test
    void aSignCastsNoMoreThanItsMostAndTheLongestFirst() {
        List<Tube> bars = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            bars.add(Tube.open(i % 2 == 0 ? PINK : BLUE, List.of(Point.sharp(2, 2 + 5 * i),
                Point.sharp(10 + 7 * i, 2 + 5 * i))));
        }
        Design many = Design.blank(6, 4).withTubes(bars);
        List<Segment> lights = LightFit.fit(many);
        assertEquals(LightFit.MOST, lights.size());
        for (int i = 1; i < lights.size(); i++) {
            assertTrue(lights.get(i - 1).length() >= lights.get(i).length(), "the longest first");
        }
        assertEquals(10 + 7 * 11 - 2, lights.get(0).length(), 1e-3, "the longest bar first");
        Design oneBlock = Design.blank(1, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(1, 1), Point.sharp(15, 1))),
            Tube.open(PINK, List.of(Point.sharp(1, 6), Point.sharp(15, 6))),
            Tube.open(PINK, List.of(Point.sharp(1, 11), Point.sharp(15, 11))),
            Tube.open(BLUE, List.of(Point.sharp(1, 15), Point.sharp(15, 15))),
            Tube.open(BLUE, List.of(Point.sharp(1, 1), Point.sharp(1, 15)))));
        assertEquals(LightFit.MOST_ONE_BLOCK, LightFit.fit(oneBlock).size());
    }

    /** Each light knows its rank among its own color's, longest first, whatever the other colors cast. */
    @Test
    void eachLightIsRankedAmongItsColor() {
        for (Design design : ExampleDesigns.ALL) {
            List<Segment> lights = LightFit.fit(design);
            assertTrue(!lights.isEmpty() && lights.size() <= LightFit.mostFor(design), design + " casts " + lights);
            for (Segment light : lights) {
                long before = lights.stream().takeWhile(other -> other != light)
                    .filter(other -> other.color() == light.color()).count();
                assertEquals(before, light.rank());
            }
        }
    }

    // How far a point lies from a closed sampled path, in pixels.
    private static double toPath(double x, double y, float[] path) {
        double nearest = Double.MAX_VALUE;
        int samples = path.length / 2;
        for (int i = 0; i < samples; i++) {
            int j = (i + 1) % samples;
            double ax = path[2 * i];
            double ay = path[2 * i + 1];
            double dx = path[2 * j] - ax;
            double dy = path[2 * j + 1] - ay;
            double t = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
            nearest = Math.min(nearest, Math.hypot(x - ax - t * dx, y - ay - t * dy));
        }
        return nearest;
    }
}
