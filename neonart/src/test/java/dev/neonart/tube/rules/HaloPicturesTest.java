package dev.neonart.tube.rules;

import static dev.neonart.tube.rules.TubeMeshFixtures.BLUE;
import static dev.neonart.tube.rules.TubeMeshFixtures.PINK;
import static dev.neonart.tube.rules.TubeMeshFixtures.PX;
import static dev.neonart.tube.rules.TubeMeshFixtures.corner;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.EffectSteps;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Picture;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/**
 * A design's glow as pictures for its halo over a light renderer's light: every group's, the frame's own among them,
 * and a chasing or writing tube's in steps, each step's its cells as bright as the tube is at that step, worked out as
 * asked and not weighed with the mesh, none drawn at a step it does not have.
 */
class HaloPicturesTest {
    private static final int GREEN = 0x2DFF6B;

    // Five tubes 5 pixels apart: two steady pink, one group, then chasing blue, flickering green and writing pink, each
    // the group after it, so a picture's place is not its tube's.
    private static TubeMesh fiveTubes() {
        return TubeMesh.of(Design.blank(2, 2)
            .withTube(Tube.open(PINK, List.of(Point.sharp(4, 4), Point.sharp(28, 4))))
            .withTube(Tube.open(PINK, List.of(Point.sharp(4, 9), Point.sharp(28, 9))))
            .withTube(Tube.open(BLUE, List.of(Point.sharp(4, 14), Point.sharp(28, 14))).withEffect(Effect.CHASE))
            .withTube(Tube.open(GREEN, List.of(Point.sharp(4, 19), Point.sharp(28, 19))).withEffect(Effect.FLICKER))
            .withTube(Tube.open(PINK, List.of(Point.sharp(4, 26), Point.sharp(28, 26))).withEffect(Effect.WRITE_ON)));
    }

    // Each corner of a chasing tube's cell as opaque on its step's picture as the cell at that step; one.
    private static int assertCellOnStep(Quads glow, int quad, Picture stepped, int step, float length) {
        for (int corner = 0; corner < 4; corner++) {
            float[] at = corner(glow, quad, corner);
            int i = Math.round((at[0] / PX - stepped.left()) / stepped.step());
            int j = Math.round((at[1] / PX - stepped.bottom()) / stepped.step());
            float bright = EffectSteps.brightness(Effect.CHASE, step, glow.along()[4 * quad + corner], length);
            assertEquals(Math.round((glow.colors()[4 * quad + corner] >>> 24) * bright), stepped.alphaAt(i, j), 1,
                "step " + step + ", cell " + quad);
        }
        return 1;
    }

    @Test
    void everyGroupsGlowIsAPictureTheFramesOwnAmongThem() {
        TubeMesh mesh = fiveTubes();
        HaloPictures halo = mesh.halo();
        assertEquals(List.of(0, 2, 3, 4), halo.pictures().stream().map(Picture::tube).toList());
        assertEquals(1, mesh.pictures().size(), "the frame's pass draws only the steady tube's as a picture");
        assertSame(mesh.pictures().getFirst(), halo.pictures().getFirst(), "one picture for both");
        assertEquals(List.of(0, EffectSteps.CHASE_STEPS, 0, EffectSteps.count(Effect.WRITE_ON, 24)),
            List.of(halo.steps(0), halo.steps(1), halo.steps(2), halo.steps(3)), "chase and write-on in steps");
    }

    @Test
    void eachStepIsItsTubesCellsAsBrightAsTheTubeIsThereAtThatStep() {
        TubeMesh mesh = fiveTubes();
        Quads glow = mesh.layer(Layer.GLOW);
        float length = mesh.lengths()[2];
        for (int step = 0; step < EffectSteps.CHASE_STEPS; step++) {
            Picture stepped = stepped(mesh.halo(), 1, step);
            int matched = 0;
            for (int quad = 0; quad < glow.count(); quad++) {
                matched += glow.tubes()[quad] == 2 ? assertCellOnStep(glow, quad, stepped, step, length) : 0;
            }
            assertTrue(matched > 0, "the chasing tube's cells");
        }
    }

    /**
     * A mesh weighs its pictures' alpha and, for those drawn in steps, how far along its tube each point lies, 4 bytes
     * a point: none of its steps, which are worked out alike each time they are asked for.
     */
    @Test
    void aMeshWeighsItsPicturesNotTheirSteps() {
        HaloPictures halo = fiveTubes().halo();
        long points = 0;
        long along = 0;
        for (int p = 0; p < halo.pictures().size(); p++) {
            int each = halo.pictures().get(p).alpha().length;
            points += each;
            along += halo.steps(p) > 0 ? Float.BYTES * (long) each : 0;
        }
        assertEquals(points + along, halo.bytes());
        assertArrayEquals(halo.stepAlpha(1, 3), halo.stepAlpha(1, 3));
        assertEquals(points + along, halo.bytes(), "unchanged as steps are asked for");
    }

    /**
     * A picture's steps are worked out from what its key holds: equal for two signs' meshes of one design, so they may
     * share what the steps are drawn on; another for a picture of another effect or length.
     */
    @Test
    void picturesOfOneDesignHaveEqualStepsKeys() {
        HaloPictures one = fiveTubes().halo();
        HaloPictures another = fiveTubes().halo();
        assertEquals(one.stepsKey(1), another.stepsKey(1));
        assertEquals(one.stepsKey(1).hashCode(), another.stepsKey(1).hashCode());
        assertNotEquals(one.stepsKey(1), one.stepsKey(3), "chase and write-on");
        HaloPictures bothWays = TubeMesh.of(Design.blank(2, 1)
            .withTube(Tube.open(BLUE, List.of(Point.sharp(4, 8), Point.sharp(28, 8))).withEffect(Effect.CHASE))
            .withTube(Tube.open(BLUE, List.of(Point.sharp(28, 8), Point.sharp(4, 8))).withEffect(Effect.CHASE))).halo();
        assertArrayEquals(bothWays.stepsKey(0).alpha(), bothWays.stepsKey(1).alpha(), "one glow");
        assertEquals(bothWays.stepsKey(0).length(), bothWays.stepsKey(1).length());
        assertNotEquals(bothWays.stepsKey(0), bothWays.stepsKey(1), "a tube and its copy run the other way");
    }

    @Test
    void aPictureIsDrawnWholeAtItsStepOrAtNone() {
        HaloPictures halo = fiveTubes().halo();
        assertEquals(OptionalInt.of(-1), halo.drawnAt(0, -1), "the steady pair's, whole");
        assertEquals(OptionalInt.of(-1), halo.drawnAt(2, 7), "the flickering tube's, whole, whatever its step");
        assertEquals(OptionalInt.of(5), halo.drawnAt(1, 5), "the chasing tube's at its step");
        assertEquals(OptionalInt.empty(), halo.drawnAt(1, -1), "at no step");
        assertEquals(OptionalInt.empty(), halo.drawnAt(1, EffectSteps.CHASE_STEPS),
            "past its steps, as an older mesh's step may be");
    }

    // A picture at a step: its grid with its alpha at that step.
    private static Picture stepped(HaloPictures halo, int p, int step) {
        Picture whole = halo.pictures().get(p);
        return new Picture(whole.tube(), whole.color(), whole.left(), whole.bottom(), whole.step(), whole.across(),
            whole.up(), halo.stepAlpha(p, step), whole.at());
    }

    @Test
    void writeOnsLastStepIsItsWholeGlow() {
        TubeMesh mesh = fiveTubes();
        Picture whole = mesh.halo().pictures().get(3);
        assertArrayEquals(whole.alpha(), mesh.halo().stepAlpha(3, mesh.halo().steps(3) - 1));
        int lit = 0;
        for (byte alpha : mesh.halo().stepAlpha(3, 0)) {
            lit += alpha != 0 ? 1 : 0;
        }
        assertTrue(lit < whole.alpha().length / 8, "only its start glows as it begins: " + lit);
    }
}
