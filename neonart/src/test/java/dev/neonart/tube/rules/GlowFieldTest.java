package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.tube.rules.GlowField.Grid;
import dev.neonart.tube.rules.GlowField.Nearest;
import org.junit.jupiter.api.Test;

/** The light a tube casts, summed over the whole of it: its look's glow along it, adding up where parts come near. */
class GlowFieldTest {
    private static final float GLASS = 0.75F;

    /**
     * Across the middle of a long straight tube, its light is its look's glow at every distance from its glass, but for
     * the glow's last step to nothing at its reach, which it fades out to instead.
     */
    @Test
    void aLongStraightTubesLightIsItsLooksGlow() {
        Grid grid = new Grid(-0.25F, GLASS - 12, 0.25F, 3, 97, new float[3 * 97]);
        GlowField.WHOLE.add(new float[] {-40, 0, 40, 0}, false, GLASS, grid);
        float tail = TubeLook.glow(TubeLook.GLOW - 1e-4F);
        for (float beyond = 0.25F; beyond < TubeLook.GLOW; beyond += 0.25F) {
            assertEquals(TubeLook.glow(beyond) - tail, grid.at(0, GLASS + beyond), 2e-3F, beyond + " px beyond");
            assertEquals(TubeLook.glow(beyond) - tail, grid.at(0, -GLASS - beyond), 2e-3F, beyond + " px below");
        }
        assertEquals(0, grid.at(0, GLASS + TubeLook.GLOW + 0.5F), 1e-6F, "none past its reach");
    }

    /**
     * Between two long straight parts of a tube 8 pixels apart, a thin loop, their light adds up, twice either's
     * halfway, and meets with no crease: across the middle it curves as gently as either's light does, where taking
     * the nearer part's alone would turn sharply there, as a dark line.
     */
    @Test
    void twoPartsLightAddsUpAndMeetsWithNoCrease() {
        Grid grid = new Grid(-0.25F, 0, 0.25F, 3, 33, new float[3 * 33]);
        GlowField.WHOLE.add(new float[] {-40, 0, 40, 0, 40, 8, -40, 8}, true, GLASS, grid);
        float tail = TubeLook.glow(TubeLook.GLOW - 1e-4F);
        float either = TubeLook.glow(4 - GLASS) - tail;
        assertEquals(2 * either, grid.at(0, 4), 4e-3F, "both parts' light halfway");
        float h = 0.5F;
        float bend = grid.at(0, 4 - h) + grid.at(0, 4 + h) - 2 * grid.at(0, 4);
        float nearer = 2 * (TubeLook.glow(4 - GLASS - h) - TubeLook.glow(4 - GLASS));
        assertTrue(bend < nearer / 4, "bends by " + bend + " across the middle, the nearer part's alone " + nearer);
    }

    /** Each point notes how far along the tube its nearest part lies, as a share of the tube's length. */
    @Test
    void eachPointNotesHowFarAlongItsNearestPartLies() {
        Grid grid = new Grid(-8, 2, 4, 5, 1, new float[5]);
        Nearest nearest = Nearest.of(grid);
        GlowField.WHOLE.add(new float[] {-10, 0, 10, 0}, false, GLASS, grid, new float[] {0, 1}, nearest);
        assertEquals(0.1F, nearest.share()[0], 0.01F);
        assertEquals(0.5F, nearest.share()[2], 0.01F);
        assertEquals(0.9F, nearest.share()[4], 0.01F);
        assertEquals(4, nearest.distance()[2], 0.05F, "the nearest part 2 px off, squared");
    }

    /** A glow is as opaque as its light up to the knee, then eases off, ever more opaque but never past its cap. */
    @Test
    void aGlowsOpacityEasesOffTowardItsCap() {
        assertEquals(0, GlowField.opacity(0));
        assertEquals(0.3F, GlowField.opacity(0.3F));
        assertEquals(0.45F, GlowField.opacity(0.45F), 1e-6F);
        float last = 0;
        for (float light = 0.01F; light < 4; light += 0.01F) {
            float opacity = GlowField.opacity(light);
            assertTrue(opacity > last && opacity < 0.9F, light + " gives " + opacity);
            last = opacity;
        }
        assertEquals(0.9F, GlowField.opacity(10), 1e-3F);
    }

    /** A grid gives the light between its points from the four round it, none off it. */
    @Test
    void aGridGivesTheLightBetweenItsPoints() {
        Grid grid = new Grid(1, 2, 2, 2, 2, new float[] {0, 1, 2, 3});
        assertEquals(1.5F, grid.at(2, 3), 1e-6F);
        assertEquals(0.5F, grid.at(2, 2), 1e-6F);
        assertEquals(0, grid.at(0, 0));
        Grid around = Grid.around(new float[] {0.3F, 0.3F, 1.7F, 1.2F}, 1, 1);
        assertEquals(-1, around.left());
        assertEquals(5, around.across(), "from -1 to 3");
        assertEquals(5, around.up());
    }
}
