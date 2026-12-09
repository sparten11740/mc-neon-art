package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A tube's glass reads as round: deeper and denser toward its rims, and shining where it faces the light. */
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
}
