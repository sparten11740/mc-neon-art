package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.LightFit.Stretch;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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

    /**
     * Two blinking bars of one color side by side share a light only while their timing is alike too: set apart half a
     * cycle, or one run twice as fast, they light apart; a steady pair's timing, which steady shows nothing of, splits
     * nothing.
     */
    @Test
    void tubesTimedApartNeverShareALight() {
        Tube low = Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))).withEffect(Effect.BLINK);
        Tube high = Tube.open(PINK, List.of(Point.sharp(28, 10), Point.sharp(6, 10))).withEffect(Effect.BLINK);
        Timing half = new Timing(Timing.STEPS / 2, Speed.NORMAL);
        assertEquals(1, lightsOf(low, high), "alike");
        assertEquals(1, lightsOf(low.withTiming(half), high.withTiming(half)), "both set back alike");
        assertEquals(2, lightsOf(low, high.withTiming(half)), "half a cycle apart");
        assertEquals(2, lightsOf(low, high.withTiming(Timing.NONE.withSpeed(Speed.FAST))), "one twice as fast");
        assertEquals(1, lightsOf(low.withEffect(Effect.STEADY), high.withEffect(Effect.STEADY).withTiming(half)),
            "steady, its timing showing nothing");
    }

    // How many lights two tubes on a 2×2 board cast.
    private static int lightsOf(Tube one, Tube other) {
        return LightFit.fit(Design.blank(2, 2).withTubes(List.of(one, other))).size();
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

    /**
     * Nine pink bars longer than a blue one fill the sign's eight lights, yet the blue bar keeps one of them, the
     * shortest pink bars giving way; the lights still run longest first. A green dot, shorter than a quarter block,
     * keeps none.
     */
    @Test
    void eachColorKeepsALightBesideLongerTubesOfAnother() {
        List<Tube> tubes = new ArrayList<>();
        int[] lengths = {20, 19, 18, 17, 16, 15, 14, 13, 12};
        for (int bar = 0; bar < lengths.length; bar++) {
            int left = bar < 5 ? 2 : 30;
            int y = 2 + 6 * (bar % 5);
            tubes.add(Tube.open(PINK, List.of(Point.sharp(left, y), Point.sharp(left + lengths[bar], y))));
        }
        tubes.add(Tube.open(BLUE, List.of(Point.sharp(58, 10), Point.sharp(58, 16))));
        tubes.add(Tube.open(GREEN, List.of(Point.sharp(58, 24), Point.sharp(60, 24))));
        List<Segment> lights = LightFit.fit(Design.blank(4, 2).withTubes(tubes));
        assertEquals(LightFit.MOST, lights.size());
        assertEquals(1, lights.stream().filter(light -> light.color() == BLUE).count(), "the blue bar lit");
        assertEquals(0, lights.stream().filter(light -> light.color() == GREEN).count(), "the green dot unlit");
        assertEquals(14, lights.stream().filter(light -> light.color() == PINK).mapToDouble(Segment::length).min()
            .orElseThrow(), 1e-3, "the two shortest pink bars give way");
        for (int i = 1; i < lights.size(); i++) {
            assertTrue(lights.get(i - 1).length() >= lights.get(i).length(), "the longest first");
        }
        assertEquals(BLUE, lights.get(lights.size() - 1).cast(), "a light casts its own color");
    }

    /**
     * A pink word of ten bars among small marks of six other colors, every mark shorter than every bar: colors keep a
     * light of their own for half the sign's lights, pink and the three marks of the longest pieces, so the word keeps
     * five of the eight, not two.
     */
    @Test
    void colorsKeepLightsOfTheirOwnForHalfTheLights() {
        List<Tube> tubes = new ArrayList<>();
        for (int bar = 0; bar < 10; bar++) {
            int left = bar < 5 ? 2 : 28;
            int y = 3 + 6 * (bar % 5);
            tubes.add(Tube.open(PINK, List.of(Point.sharp(left, y), Point.sharp(left + 20, y))));
        }
        int[] colors = {BLUE, GREEN, WHITE, 0xFF8C1A, 0xFFE14D, 0x9B4DFF};
        for (int mark = 0; mark < colors.length; mark++) {
            int x = 54 + 4 * (mark / 2);
            int top = mark % 2 == 0 ? 2 : 17;
            tubes.add(Tube.open(colors[mark], List.of(Point.sharp(x, top), Point.sharp(x, top + 9 - mark))));
        }
        List<Segment> lights = LightFit.fit(Design.blank(4, 2).withTubes(tubes));
        assertEquals(LightFit.MOST, lights.size());
        assertEquals(5, lights.stream().filter(light -> light.color() == PINK).count(), "the word's lights");
        assertEquals(Set.of(BLUE, GREEN, WHITE), lights.stream().map(Segment::color).filter(color -> color != PINK)
            .collect(Collectors.toSet()), "the marks of the longest pieces");
    }

    /**
     * An L of write-on tube is two lights, each knowing the stretch of the tube it lies along, so the first is lit as
     * the tube writes on and the second only once it reaches it; a steady light knows its stretch as steady. Two close
     * flickering tubes of one color are two lights, as each flickers its own way; two blinking ones are one.
     */
    @Test
    void eachLightKnowsTheStretchOfItsTubeAndItsEffect() {
        Design ell = Design.blank(2, 2).withTube(Tube.open(PINK, List.of(Point.sharp(4, 28), Point.sharp(4, 4),
            Point.sharp(28, 4))).withEffect(Effect.WRITE_ON));
        List<Segment> lights = LightFit.fit(ell);
        assertEquals(2, lights.size());
        Stretch down = lights.stream().filter(light -> light.x1() == light.x2()).findFirst().orElseThrow().stretch();
        Stretch across = lights.stream().filter(light -> light.y1() == light.y2()).findFirst().orElseThrow()
            .stretch();
        assertEquals(new Stretch(Animation.of(Effect.WRITE_ON), 0, 0, 0.5F, 48), down);
        assertEquals(new Stretch(Animation.of(Effect.WRITE_ON), 0, 0.5F, 1, 48), across);
        double quarter = Effects.WRITING / 4.0;
        assertTrue(down.brightness(quarter, 0) > 0.4 && across.brightness(quarter, 0) == 0, "written down to here");
        assertEquals(1, across.brightness(Effects.WRITING, 0), 1e-6, "held lit once written");
        assertEquals(Stretch.STEADY.animation(), LightFit.fit(Templates.SHOP_FRAME).get(0).stretch().animation());
        Design two = Design.blank(2, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(4, 6), Point.sharp(28, 6))).withEffect(Effect.FLICKER),
            Tube.open(PINK, List.of(Point.sharp(4, 9), Point.sharp(28, 9))).withEffect(Effect.FLICKER)));
        assertEquals(List.of(0, 1), LightFit.fit(two).stream().map(light -> light.stretch().tube()).sorted().toList(),
            "a light for each flickering tube");
        assertEquals(List.of(0, 1), LightFit.fit(two).stream().map(Segment::rank).toList(), "ranked among its effect");
        Design blinking = two.withTubes(two.tubes().stream().map(tube -> tube.withEffect(Effect.BLINK)).toList());
        assertEquals(1, LightFit.fit(blinking).size(), "one for both blinking tubes");
    }

    /** Each light knows its rank among its own color's of its effect, longest first, whatever the others cast. */
    @Test
    void eachLightIsRankedAmongItsColor() {
        for (Design design : Templates.ALL) {
            List<Segment> lights = LightFit.fit(design);
            assertTrue(!lights.isEmpty() && lights.size() <= LightFit.mostFor(design), design + " casts " + lights);
            for (Segment light : lights) {
                long before = lights.stream().takeWhile(other -> other != light).filter(other -> other.color()
                    == light.color() && other.stretch().animation().equals(light.stretch().animation())).count();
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
