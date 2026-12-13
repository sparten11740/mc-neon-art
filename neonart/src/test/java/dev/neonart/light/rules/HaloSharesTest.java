package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Each quad of a sign's glow stands in for the nearest light of its kind within a block, or for none, at the sign's
 * finest detail; at a coarser one, for the nearest light of its kind cast, however far, where one stood in for it at
 * the finest. A light's halo is whole while the light does not show and, where its glow is a picture, keeps KEEP of
 * itself once it shows whole.
 */
class HaloSharesTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;

    @Test
    void aPicturesHaloIsWholeWhileItsLightDoesNotShowAndKeepsSomeOfItselfOnceItDoes() {
        assertTrue(HaloShares.KEEP > 0 && HaloShares.KEEP < 1, "some of the halo kept, not all: " + HaloShares.KEEP);
        for (Effect effect : List.of(Effect.STEADY, Effect.BLINK, Effect.PULSE)) {
            assertEquals(1, HaloShares.strength(0, effect), 1e-6, effect.name());
            assertEquals(HaloShares.KEEP, HaloShares.strength(1, effect), 1e-6, effect.name());
            assertEquals((1 + HaloShares.KEEP) / 2, HaloShares.strength(0.5F, effect), 1e-6, effect.name());
        }
    }

    /** Glow drawn cell by cell, chasing, flickering or writing on, keeps none: kept, it would cost a quad a cell. */
    @Test
    void aHaloDrawnCellByCellGivesWayWholeAsItsLightShows() {
        for (Effect effect : List.of(Effect.CHASE, Effect.FLICKER, Effect.WRITE_ON)) {
            assertEquals(1, HaloShares.strength(0, effect), 1e-6, effect.name());
            assertEquals(0, HaloShares.strength(1, effect), 1e-6, effect.name());
            assertEquals(HaloShares.givenWay(0.25F), HaloShares.strength(0.25F, effect), 1e-6, effect.name());
        }
    }

    @Test
    void aBarsGlowStandsInForItsLight() {
        Design bar = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));
        List<Segment> lights = LightFit.fit(bar);
        int[] lightOf = HaloShares.of(TubeMesh.of(bar).layer(Layer.GLOW), lights, lights,
            TubeMesh.of(bar).animations());
        assertTrue(lightOf.length > 0);
        assertTrue(Arrays.stream(lightOf).allMatch(light -> light == 0), Arrays.toString(lightOf));
    }

    /** Pink and blue bars 3 px apart: each quad stands in for its own color's light, never the other's nearer one. */
    @Test
    void aQuadStandsInOnlyForALightOfItsColor() {
        Design both = Design.blank(2, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(4, 6), Point.sharp(28, 6))),
            Tube.open(BLUE, List.of(Point.sharp(4, 9), Point.sharp(28, 9)))));
        List<Segment> lights = LightFit.fit(both);
        Quads glow = TubeMesh.of(both).layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, lights, TubeMesh.of(both).animations());
        for (int quad = 0; quad < lightOf.length; quad++) {
            assertTrue(lightOf[quad] != HaloShares.NONE, "quad " + quad + " stands in for a light");
            assertEquals(glow.colors()[4 * quad] & 0xFFFFFF, lights.get(lightOf[quad]).color(), "quad " + quad);
        }
    }

    /**
     * Pink bars 3 px apart, one steady and one blinking: each quad stands in only for its own effect's light, so a
     * blinking tube's halo fades with its own light; two blinking bars share one light, alike as their effect is.
     */
    @Test
    void aQuadStandsInOnlyForALightOfItsEffect() {
        Design both = Design.blank(2, 1).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(4, 6), Point.sharp(28, 6))),
            Tube.open(PINK, List.of(Point.sharp(4, 9), Point.sharp(28, 9))).withEffect(Effect.BLINK)));
        List<Segment> lights = LightFit.fit(both);
        assertEquals(2, lights.size(), "a light each, though of one color, side by side");
        TubeMesh mesh = TubeMesh.of(both);
        Quads glow = mesh.layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, lights, mesh.animations());
        for (int quad = 0; quad < lightOf.length; quad++) {
            Animation animation = mesh.animations().get(glow.tubes()[quad]);
            assertEquals(animation, lights.get(lightOf[quad]).stretch().animation(), "quad " + quad);
        }
        Design blinking = both.withTubes(both.tubes().stream().map(tube -> tube.withEffect(Effect.BLINK)).toList());
        assertEquals(1, LightFit.fit(blinking).size(), "one light for both, alike as blinking is");
    }

    /** Two blinking bars half a cycle apart: a light each, and each bar's glow stands in for its own light alone. */
    @Test
    void aQuadStandsInOnlyForALightOfItsTiming() {
        Tube low = Tube.open(PINK, List.of(Point.sharp(4, 6), Point.sharp(28, 6))).withEffect(Effect.BLINK);
        Tube high = Tube.open(PINK, List.of(Point.sharp(4, 9), Point.sharp(28, 9))).withEffect(Effect.BLINK)
            .withTiming(new Timing(Timing.STEPS / 2, Speed.NORMAL));
        Design apart = Design.blank(2, 1).withTubes(List.of(low, high));
        List<Segment> lights = LightFit.fit(apart);
        assertEquals(2, lights.size(), "a light each, though of one color and effect, side by side");
        TubeMesh mesh = TubeMesh.of(apart);
        Quads glow = mesh.layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, lights, mesh.animations());
        for (int quad = 0; quad < lightOf.length; quad++) {
            assertEquals(mesh.animations().get(glow.tubes()[quad]), lights.get(lightOf[quad]).stretch().animation(),
                "quad " + quad);
        }
    }

    /** Two pink bars two blocks apart, only one lit: the other bar's glow stands in for none, so it stays whole. */
    @Test
    void aPieceFarFromEveryLightOfItsColorStandsInForNone() {
        Design two = Design.blank(2, 3).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(30, 4))),
            Tube.open(PINK, List.of(Point.sharp(4, 40), Point.sharp(28, 40)))));
        List<Segment> lights = LightFit.fit(two, 1);
        Quads glow = TubeMesh.of(two).layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, lights, TubeMesh.of(two).animations());
        for (int quad = 0; quad < lightOf.length; quad++) {
            float y = glow.corners()[12 * quad + 1] * 16;
            assertEquals(y < 20 ? 0 : HaloShares.NONE, lightOf[quad], "quad " + quad + " at " + y + " px");
        }
    }

    /**
     * The same two pink bars, a light each at the finest detail and one between them cast: every quad of either bar
     * stands in for that one, however far, as one of its kind lies within a block of it at the finest.
     */
    @Test
    void aQuadNearItsKindAtTheFinestDetailStandsInForTheNearestOfItsKindCastHoweverFar() {
        Design two = Design.blank(2, 3).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(30, 4))),
            Tube.open(PINK, List.of(Point.sharp(4, 40), Point.sharp(28, 40)))));
        List<Segment> finest = LightFit.fit(two);
        assertEquals(2, finest.size(), "a light each at the finest");
        Quads glow = TubeMesh.of(two).layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, LightFit.fit(two, 1), finest, TubeMesh.of(two).animations());
        assertTrue(lightOf.length > 0);
        assertTrue(Arrays.stream(lightOf).allMatch(light -> light == 0), Arrays.toString(lightOf));
    }

    /**
     * A pink bar and a blue one two blocks off, a light each at the finest detail, the pink one's alone cast: the blue
     * glow stands in for none, as no light of its kind is cast, however near the pink one lies.
     */
    @Test
    void aQuadStandsInForNoneWhereNoLightOfItsKindIsCast() {
        Tube pink = Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(30, 4)));
        Design both = Design.blank(2, 3).withTubes(List.of(pink,
            Tube.open(BLUE, List.of(Point.sharp(4, 40), Point.sharp(28, 40)))));
        List<Segment> lights = LightFit.fit(Design.blank(2, 3).withTube(pink), 1);
        TubeMesh mesh = TubeMesh.of(both);
        Quads glow = mesh.layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, LightFit.fit(both), mesh.animations());
        for (int quad = 0; quad < lightOf.length; quad++) {
            assertEquals(glow.tubes()[quad] == 0 ? 0 : HaloShares.NONE, lightOf[quad], "quad " + quad);
        }
    }
}
