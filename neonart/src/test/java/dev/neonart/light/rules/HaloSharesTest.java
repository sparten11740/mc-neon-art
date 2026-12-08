package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Each quad of a sign's glow stands in for the nearest light of its color within a block, or for none. */
class HaloSharesTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;

    @Test
    void aBarsGlowStandsInForItsLight() {
        Design bar = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));
        int[] lightOf = HaloShares.of(TubeMesh.of(bar).layer(Layer.GLOW), LightFit.fit(bar),
            TubeMesh.of(bar).effects());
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
        int[] lightOf = HaloShares.of(glow, lights, TubeMesh.of(both).effects());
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
        int[] lightOf = HaloShares.of(glow, lights, mesh.effects());
        for (int quad = 0; quad < lightOf.length; quad++) {
            Effect effect = mesh.effects().get(glow.tubes()[quad]);
            assertEquals(effect, lights.get(lightOf[quad]).stretch().effect(), "quad " + quad);
        }
        Design blinking = both.withTubes(both.tubes().stream().map(tube -> tube.withEffect(Effect.BLINK)).toList());
        assertEquals(1, LightFit.fit(blinking).size(), "one light for both, alike as blinking is");
    }

    /** Two pink bars two blocks apart, only one lit: the other bar's glow stands in for none, so it stays whole. */
    @Test
    void aPieceFarFromEveryLightOfItsColorStandsInForNone() {
        Design two = Design.blank(2, 3).withTubes(List.of(
            Tube.open(PINK, List.of(Point.sharp(2, 4), Point.sharp(30, 4))),
            Tube.open(PINK, List.of(Point.sharp(4, 40), Point.sharp(28, 40)))));
        List<Segment> lights = LightFit.fit(two, 1);
        Quads glow = TubeMesh.of(two).layer(Layer.GLOW);
        int[] lightOf = HaloShares.of(glow, lights, TubeMesh.of(two).effects());
        for (int quad = 0; quad < lightOf.length; quad++) {
            float y = glow.corners()[12 * quad + 1] * 16;
            assertEquals(y < 20 ? 0 : HaloShares.NONE, lightOf[quad], "quad " + quad + " at " + y + " px");
        }
    }
}
