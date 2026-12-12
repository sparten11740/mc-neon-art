package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;

/** The colors, the pixel and the measures of quads that the tests of a sign's mesh share. */
final class TubeMeshFixtures {
    static final int PINK = 0xFF2D95;

    static final int BLUE = 0x2D6BFF;

    static final float PX = 1F / Limits.PIXELS;

    // Every glow quad is a cell so many pixels across, its first corner on a multiple of them, on the wall a pixel's
    // tenth out, its corners counterclockwise seen off the wall from its lower left.
    static void assertCells(Quads glow, int pixels) {
        assertTrue(glow.count() > 0);
        float across = pixels * PX;
        for (int quad = 0; quad < glow.count(); quad++) {
            float[] first = corner(glow, quad, 0);
            float[][] expected = {first, {first[0] + across, first[1], first[2]},
                {first[0] + across, first[1] + across, first[2]}, {first[0], first[1] + across, first[2]}};
            for (int corner = 0; corner < 4; corner++) {
                assertArrayEquals(expected[corner], corner(glow, quad, corner), 1e-5F, "glow quad " + quad);
            }
            assertEquals(0, Math.IEEEremainder(first[0] / across, 1), 1e-3, "glow quad " + quad + " on the grid");
            assertEquals(0.1F * PX, first[2], 1e-6F);
        }
    }

    // The least and the most x of a layer's corners, in blocks.
    static float[] across(Quads quads) {
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (int quad = 0; quad < quads.count(); quad++) {
            for (int corner = 0; corner < 4; corner++) {
                least = Math.min(least, corner(quads, quad, corner)[0]);
                most = Math.max(most, corner(quads, quad, corner)[0]);
            }
        }
        return new float[] {least, most};
    }

    /** Every glow quad faces off the wall, by both its triangles; one held to no width is left out. */
    static void assertEveryGlowFacesOut(TubeMesh mesh) {
        assertEveryGlowFacesOut(mesh, "");
    }

    static void assertEveryGlowFacesOut(TubeMesh mesh, String what) {
        Quads glow = mesh.layer(Layer.GLOW);
        for (int quad = 0; quad < glow.count(); quad++) {
            float[] a = corner(glow, quad, 0);
            float[] b = corner(glow, quad, 1);
            float[] c = corner(glow, quad, 2);
            float[] d = corner(glow, quad, 3);
            float first = cross(minus(b, a), minus(c, a))[2];
            float second = cross(minus(c, a), minus(d, a))[2];
            assertTrue(first >= -1e-9F && second >= -1e-9F, what + "glow quad " + quad + " folds toward the wall");
        }
    }

    /** Every corner within the grid grown by a tube's glow and radius, and no deeper off the wall than its blocks. */
    static void assertWithinSign(Design design, TubeMesh mesh) {
        assertWithinSign(design, mesh, (float) SignCells.DEPTH);
    }

    // As above, no farther off the wall than so many pixels.
    static void assertWithinSign(Design design, TubeMesh mesh, float most) {
        float margin = (TubeLook.GLOW + Thickness.BOLD.pixels() / 2) * PX + 1e-4F;
        for (Layer layer : Layer.values()) {
            float[] corners = mesh.layer(layer).corners();
            for (int i = 0; i < corners.length; i += 3) {
                String at = layer + " corner " + corners[i] + ", " + corners[i + 1] + ", " + corners[i + 2];
                assertTrue(corners[i] >= -margin && corners[i] <= design.width() + margin, at);
                assertTrue(corners[i + 1] >= -margin && corners[i + 1] <= design.height() + margin, at);
                assertTrue(corners[i + 2] >= 0 && corners[i + 2] <= most * PX + 1e-4F, at);
            }
        }
    }

    static float[] corner(Quads quads, int quad, int corner) {
        int at = 12 * quad + 3 * corner;
        return new float[] {quads.corners()[at], quads.corners()[at + 1], quads.corners()[at + 2]};
    }

    static float[] minus(float[] a, float[] b) {
        return new float[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private TubeMeshFixtures() {
    }
}
