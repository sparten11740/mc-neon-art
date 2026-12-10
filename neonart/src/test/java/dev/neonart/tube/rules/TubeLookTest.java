package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * A tube's glass reads as round. Unlit it is deeper and denser toward its rims and shines where it faces the light; lit
 * it glows from inside, nearly opaque, white down its middle and in its color at its rims; between, it mixes.
 */
class TubeLookTest {
    private static final int PINK = 0xFF2D95;

    private static double luma(int argb) {
        return 0.2126 * (argb >> 16 & 0xFF) + 0.7152 * (argb >> 8 & 0xFF) + 0.0722 * (argb & 0xFF);
    }

    @Test
    void theGlassIsDenserAndDeeperAtItsRimsThanWhereItFacesOut() {
        int front = TubeLook.glass(PINK, 0, 0, 1);
        int rim = TubeLook.glass(PINK, 0, -1, 0);
        assertTrue(front >>> 24 >= TubeLook.GLASS_ALPHA && front >>> 24 <= TubeLook.GLASS_ALPHA + 8,
            "as see-through as glass is where it faces out: " + (front >>> 24));
        assertTrue(rim >>> 24 > (front >>> 24) + 0x30, "denser seen edge-on: " + (rim >>> 24));
        assertTrue(luma(rim) < luma(front) * 0.7, "deeper at the rim: " + luma(rim) + " against " + luma(front));
    }

    @Test
    void itShinesWhereItFacesUpAndLeftAndNotWhereItFacesDownAndRight() {
        int upLeft = TubeLook.glass(PINK, -0.2244F, 0.3927F, 0.8919F);
        int downRight = TubeLook.glass(PINK, 0.2244F, -0.3927F, 0.8919F);
        assertTrue((upLeft >> 8 & 0xFF) > 200 && (upLeft & 0xFF) > 200, "nearly white where it shines");
        assertTrue(luma(upLeft) > luma(downRight) + 80, "the light's side brighter than the other");
    }

    /**
     * Lit, the glass is as opaque from its front to its rims (240 of 255), its front 70% of the way to white (a little
     * more for the faint shine on it), and its rims its own color, not darkened.
     */
    @Test
    void litGlassGlowsFromInsideWhiteDownItsMiddleAndItsColorAtItsRims() {
        int front = TubeLook.lit(PINK, 0, 0, 1);
        int rim = TubeLook.lit(PINK, 0, -1, 0);
        assertEquals(0xF0, front >>> 24, "the front as opaque as lit glass is");
        assertEquals(0xF0, rim >>> 24, "the rim as opaque as the front");
        for (int shift = 0; shift <= 16; shift += 8) {
            int own = PINK >> shift & 0xFF;
            int toward = Math.round(own + (255 - own) * 0.7F);
            assertEquals(toward, front >> shift & 0xFF, 4, "the front's channel " + shift + " 70% toward white");
            assertEquals(own, rim >> shift & 0xFF, "the rim's channel " + shift);
        }
        assertTrue(luma(front) > luma(TubeLook.glass(PINK, 0, 0, 1)) + 40, "lit whiter in front than unlit");
    }

    /** Lit, its shine is faint: well under the unlit shine, where both face the light. */
    @Test
    void litGlassShinesFaintly() {
        float[] light = {-0.2244F, 0.3927F, 0.8919F};
        int lit = TubeLook.lit(PINK, light[0], light[1], light[2]);
        int unlit = TubeLook.glass(PINK, light[0], light[1], light[2]);
        int front = TubeLook.lit(PINK, 0, 0, 1);
        assertTrue(luma(lit) - luma(front) < 0.3 * (255 - luma(front)), "a faint shine on lit glass");
        assertTrue(luma(unlit) > luma(lit), "unlit glass shines brighter");
    }

    /** Between unlit and lit, glass mixes them as bright as it is, each channel and its alpha. */
    @Test
    void glassMixesFromUnlitToLitAsItBrightens() {
        int unlit = TubeLook.glass(PINK, 0, 0.5F, 0.866F);
        int lit = TubeLook.lit(PINK, 0, 0.5F, 0.866F);
        assertEquals(unlit, TubeLook.glass(PINK, 0, 0.5F, 0.866F, 0), "unlit at none");
        assertEquals(lit, TubeLook.glass(PINK, 0, 0.5F, 0.866F, 1), "lit at full");
        assertEquals(0x80406080, TubeLook.mixed(0x00204000, 0xFF6080FF, 0.5F), "halfway, alpha too");
        assertEquals(0xFF6080FF, TubeLook.mixed(0x00204000, 0xFF6080FF, 2), "held at lit past full");
    }

    /**
     * A lit tube's glow is whole under its glass and fades beyond it: its tight halo falling off fast within a tube's
     * width, its wide one still there a quarter block out, easing to nothing at its reach with no step even where the
     * halos of ten tubes add up; its tight halo alone, the designer's canvas's, fading out sooner.
     */
    @Test
    void theGlowFadesFromATightHaloThroughAWideFaintOneToNothing() {
        float before = TubeLook.glow(0);
        assertEquals(before, TubeLook.glow(-0.5F), "whole under the glass");
        for (float beyond = 0.25F; beyond < TubeLook.GLOW; beyond += 0.25F) {
            assertTrue(TubeLook.glow(beyond) < before, "fading at " + beyond);
            before = TubeLook.glow(beyond);
        }
        assertTrue(TubeLook.glow(1.5F) < TubeLook.glow(0) / 2, "the tight halo falling off fast");
        assertTrue(TubeLook.glow(4) > 0.1F, "the wide halo a quarter block out");
        assertTrue(10 * TubeLook.glow(TubeLook.GLOW - 0.01F) * 0xFF < 0.01F, "no step where ten tubes' halos end");
        assertTrue(TubeLook.glow(TubeLook.GLOW - 2.5F) > 4 * TubeLook.glow(TubeLook.GLOW - 1),
            "easing off over the last two pixels");
        assertEquals(0, TubeLook.glow(TubeLook.GLOW));
        assertTrue(TubeLook.tightGlow(2) < TubeLook.glow(2) / 2, "the tight halo alone");
        assertTrue(10 * TubeLook.tightGlow(TubeLook.TIGHT_GLOW - 0.01F) * 0xFF < 0.01F, "no step where it ends");
        assertEquals(0, TubeLook.tightGlow(TubeLook.TIGHT_GLOW));
    }
}
