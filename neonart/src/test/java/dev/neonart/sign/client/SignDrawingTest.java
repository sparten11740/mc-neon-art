package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.sign.SignSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * A sign's frame turns its own space to the wall it hangs on: its x to its right as the player faces it, its y up, its
 * z out from the wall, its anchor cell's lower left corner where the block's is, and by a turn alone, never a mirror,
 * so the solid layer's quads, which the game culls by their winding, still face out.
 */
class SignDrawingTest {
    @Test
    void aSignsSpaceTurnsToTheWayItFaces() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Matrix4f frame = SignDrawing.frame(new Matrix4f(), facing);
            Direction right = facing.getCounterClockWise();
            assertAlong(frame, new Vector3f(1, 0, 0), right.getStepX(), 0, right.getStepZ(), facing + "'s right");
            assertAlong(frame, new Vector3f(0, 1, 0), 0, 1, 0, facing + "'s up");
            assertAlong(frame, new Vector3f(0, 0, 1), facing.getStepX(), 0, facing.getStepZ(), facing + "'s out");
            assertEquals(1, frame.determinant(), 1e-5, facing + " mirrors");
        }
    }

    @Test
    void aSignsCornerStaysInItsAnchorsBlock() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Vector3f middle = SignDrawing.frame(new Matrix4f(), facing).transformPosition(new Vector3f(0.5F, 0.5F,
                0.5F));
            assertEquals(0.5F, middle.x, 1e-5, facing + " moves the block's middle");
            assertEquals(0.5F, middle.z, 1e-5, facing + " moves the block's middle");
        }
    }

    /** The renderer places a sign's corners where SignSpace says they are in the world, its anchor anywhere. */
    @Test
    void aSignIsDrawnWhereItsSpaceLiesInTheWorld() {
        BlockPos anchor = new BlockPos(-37, 64, 1021);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Matrix4f frame = SignDrawing.frame(new Matrix4f().translation(anchor.getX(), anchor.getY(),
                anchor.getZ()), facing);
            for (float[] point : new float[][] {{0, 0, 0}, {3, 2, 0.1F}, {1.25F, 0.5F, 0.09375F}}) {
                Vector3f drawn = frame.transformPosition(new Vector3f(point[0], point[1], point[2]));
                Vec3 lit = SignSpace.inWorld(anchor, facing, point[0], point[1], point[2]);
                assertEquals(lit.x, drawn.x, 1e-3, facing + " x");
                assertEquals(lit.y, drawn.y, 1e-3, facing + " y");
                assertEquals(lit.z, drawn.z, 1e-3, facing + " z");
            }
        }
    }

    private static void assertAlong(Matrix4f frame, Vector3f way, int x, int y, int z, String what) {
        Vector3f turned = frame.transformDirection(way);
        assertEquals(x, turned.x, 1e-5, what);
        assertEquals(y, turned.y, 1e-5, what);
        assertEquals(z, turned.z, 1e-5, what);
    }
}
