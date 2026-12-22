package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.client.SignPreview.Shown;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignOutline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Where a preview's lines are drawn in the world, from a pose at the camera. */
class SignPreviewTest {
    private static final BlockPos ANCHOR = new BlockPos(10, 64, -3);
    private static final Vec3 CAMERA = new Vec3(12.25, 65.5, 1.75);
    private static final double NEAR = 1e-4;

    /** One end of a line, back in the world, the camera's place added. */
    private record End(Vector3f at) {
        Vec3 world() {
            return new Vec3(at.x + CAMERA.x, at.y + CAMERA.y, at.z + CAMERA.z);
        }
    }

    // The lines a two by two sign on a wall, facing a way, writes from the camera, each end back in the world.
    private static List<End> ends(Direction facing) {
        Shown shown = new Shown(ANCHOR, Lie.upright(facing), Mount.WALL, List.of(),
            SignOutline.of(Design.blank(2, 2), Mount.WALL, List.of()));
        List<End> ends = new ArrayList<>();
        SignPreview.LineWriter writer = (from, to, way, argb) -> {
            ends.add(new End(from));
            ends.add(new End(to));
        };
        SignPreview.draw(shown, new Matrix4f(), CAMERA, writer);
        return ends;
    }

    // The blocks a two by two sign at the anchor takes, facing a way, as one box.
    private static AABB cells(Direction facing) {
        AABB box = null;
        for (SignCells.Cell cell : SignCells.cells(2, 2)) {
            AABB block = new AABB(SignSpace.cellPos(ANCHOR, Lie.upright(facing), cell));
            box = box == null ? block : box.minmax(block);
        }
        return box;
    }

    @Test
    void outlineSpansTheCellsTheSignWouldTakeFacingEachWay() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            AABB cells = cells(facing);
            List<End> ends = ends(facing);
            AABB drawn = ends.stream().map(end -> new AABB(end.world(), end.world())).reduce(AABB::minmax)
                .orElseThrow();
            assertTrue(ends.stream().allMatch(end -> cells.inflate(NEAR).contains(end.world())),
                facing + ": every end within the cells " + cells + ", drawn over " + drawn);
            Direction.Axis across = facing.getClockWise().getAxis();
            assertEquals(cells.min(across), drawn.min(across), NEAR, facing + " across");
            assertEquals(cells.max(across), drawn.max(across), NEAR, facing + " across");
            assertEquals(cells.minY, drawn.minY, NEAR, facing + " up");
            assertEquals(cells.maxY, drawn.maxY, NEAR, facing + " up");
        }
    }

    @Test
    void outlineHugsTheWallBehindTheCellsAsDeepAsTheSign() {
        double depth = SignCells.DEPTH / 16;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            AABB cells = cells(facing);
            Direction.Axis axis = facing.getAxis();
            double wall = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? cells.min(axis)
                : cells.max(axis);
            assertTrue(ends(facing).stream().allMatch(end -> Math.abs(end.world().get(axis) - wall) <= depth + NEAR),
                facing + ": every end within " + depth + " of the wall at " + axis + " " + wall);
        }
    }

    @Test
    void eachLineRunsItsWayAtLengthOne() {
        Shown shown = new Shown(ANCHOR, Lie.upright(Direction.EAST), Mount.HANGING, List.of(),
            SignOutline.of(Design.blank(2, 1), Mount.HANGING, List.of()));
        long before = SignPreview.framesDrawn();
        List<Float> off = new ArrayList<>();
        SignPreview.LineWriter writer = (from, to, way, argb) -> off.add(Math.abs(way.length() - 1)
            + new Vector3f(to).sub(from).normalize().distance(way));
        SignPreview.draw(shown, new Matrix4f(), CAMERA, writer);
        assertEquals(shown.lines().size(), off.size());
        assertTrue(off.stream().allMatch(gap -> gap < NEAR), "ways off their lines by " + off);
        assertEquals(before + 1, SignPreview.framesDrawn());
    }
}
