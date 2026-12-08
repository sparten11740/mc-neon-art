package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A camera's view cone holds its whole picture, corners included, and nothing behind or well beside it. */
class ViewConeTest {
    /** A camera at the origin looking along +z, 70 degrees from top to bottom, its picture 16:9. */
    private static final ViewCone CAMERA = ViewCone.of(0, 0, 0, 0, 0, 2, 70, 16 / 9.0);

    /** A ball straight ahead is seen; the same ball behind the camera is not. */
    @Test
    void aheadIsSeenAndBehindIsNot() {
        assertTrue(CAMERA.sees(0, 0, 20, 1));
        assertFalse(CAMERA.sees(0, 0, -20, 1));
    }

    /** The cone reaches the picture's corners, from the field of view and the picture's shape. */
    @Test
    void itReachesThePicturesCorners() {
        double tall = Math.tan(Math.toRadians(35));
        assertEquals(Math.atan(tall * Math.hypot(1, 16 / 9.0)), CAMERA.halfAngle(), 1e-9);
        assertTrue(CAMERA.sees(tall * 16 / 9.0 * 10 * 0.99, tall * 10 * 0.99, 10, 0), "just inside a corner");
        assertFalse(CAMERA.sees(30, 0, 10, 1), "well off to the side");
    }

    /** A ball whose middle lies outside the cone is seen where its edge reaches in, and one round the camera always. */
    @Test
    void aBallReachingInIsSeen() {
        double wide = CAMERA.halfAngle();
        double x = 10 * Math.tan(wide + 0.05);
        assertFalse(CAMERA.sees(x, 0, 10, 0.1), "its middle outside, its edge too");
        assertTrue(CAMERA.sees(x, 0, 10, 2), "its edge reaching in");
        assertTrue(CAMERA.sees(0, 0, -0.5, 1), "round the camera");
    }
}
