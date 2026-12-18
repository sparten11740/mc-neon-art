package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.sign.client.SignGlassDrawing.Face;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** How the glass round a sign inside glass is drawn: each face on its cell's side, facing out, its texture upright. */
class SignGlassDrawingTest {
    /**
     * Each face lies on its side of its cell's cube, its corners within that side, wound counterclockwise seen from
     * outside, its texture's top along the side's top (or, for a top or underside, its north), its left at the left.
     */
    @Test
    void eachFaceLiesOnItsSideFacingOutWithItsTextureUpright() {
        for (Direction toward : Direction.values()) {
            List<Corner> corners = drawn(new Face(2, 0, -1, toward, 0.25F, 0.5F, 0.75F, 1, 0xF000F0));
            assertEquals(4, corners.size(), toward + ": one quad");
            Vector3f out = new Vector3f(toward.getStepX(), toward.getStepY(), toward.getStepZ());
            Vector3f middle = new Vector3f(2.5F, 0.5F, -0.5F).add(new Vector3f(out).mul(0.5F));
            for (Corner corner : corners) {
                Vector3f from = new Vector3f(corner.at()).sub(middle);
                assertEquals(0, from.dot(out), 1e-6, toward + ": on its side " + corner.at());
                assertEquals(Math.sqrt(0.5), from.length(), 1e-6, toward + ": at a corner of its side " + corner.at());
            }
            Vector3f a = new Vector3f(corners.get(1).at()).sub(corners.get(0).at());
            Vector3f b = new Vector3f(corners.get(2).at()).sub(corners.get(1).at());
            assertTrue(a.cross(b).dot(out) > 0, toward + ": counterclockwise seen from outside");
            assertEquals(0.25F, corners.get(0).u(), toward + ": the first corner at the texture's left");
            assertEquals(1, corners.get(0).v(), toward + ": and its bottom");
            assertEquals(0.75F, corners.get(2).u(), toward + ": the third at its right");
            assertEquals(0.5F, corners.get(2).v(), toward + ": and its top");
        }
    }

    /** The upright sides' tops lie along the cube's top, so a glass texture with a top stands as the block's does. */
    @Test
    void anUprightSidesTextureTopLiesAlongTheCubesTop() {
        for (Direction toward : Direction.Plane.HORIZONTAL) {
            List<Corner> corners = drawn(new Face(0, 0, 0, toward, 0, 0, 1, 1, 0));
            assertEquals(1, corners.get(2).at().y(), 1e-6, toward + ": the texture's top at the top");
            assertEquals(0, corners.get(0).at().y(), 1e-6, toward + ": its bottom at the bottom");
        }
    }

    // The corners a face is drawn with, from the anchor's place.
    private static List<Corner> drawn(Face face) {
        List<Corner> corners = new ArrayList<>();
        SignGlassDrawing.draw(Corner.recording(corners), new Matrix4f(), List.of(face));
        return corners;
    }
}
