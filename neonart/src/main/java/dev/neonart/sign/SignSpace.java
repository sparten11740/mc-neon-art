package dev.neonart.sign;

import dev.neonart.sign.rules.Mount.Hold;
import dev.neonart.sign.rules.SignCells.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * A sign's own space ({@link dev.neonart.tube.rules.TubeMesh}'s, in blocks: x to its right as the player faces it, y
 * up, z out from the wall, its anchor cell's lower left corner where that block's is) and the world's: a sign facing
 * south, its right to the east, stands in its anchor's block as its space does; facing any other way, it is turned
 * about the block's middle by the quarter turns that take south to it. What draws a sign and what lights it place it
 * alike by this.
 */
public final class SignSpace {
    private SignSpace() {
    }

    /** To the viewer's right, seen from the front of a sign facing one way: its space's x in the world. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** The way from a cell of a sign facing one way to what holds it, held as seen from the sign's front. */
    public static Direction toward(Direction facing, Hold hold) {
        return switch (hold) {
            case BEHIND -> facing.getOpposite();
            case LEFT -> right(facing).getOpposite();
            case RIGHT -> right(facing);
            case ABOVE -> Direction.UP;
            case BELOW -> Direction.DOWN;
        };
    }

    /** Where a sign's cell is, from its anchor: its column to the sign's right, its row up. */
    public static BlockPos cellPos(BlockPos anchor, Direction facing, Cell cell) {
        return anchor.relative(right(facing), cell.col()).above(cell.row());
    }

    /** The turn about the vertical, in radians, counterclockwise seen from above, that takes south to a facing. */
    public static float turn(Direction facing) {
        return switch (facing) {
            case NORTH -> (float) Math.PI;
            case EAST -> (float) (Math.PI / 2);
            case WEST -> (float) (-Math.PI / 2);
            default -> 0;
        };
    }

    /** Where a point of the space of a sign anchored at a place, facing a way, lies in the world. */
    public static Vec3 inWorld(BlockPos anchor, Direction facing, double x, double y, double z) {
        double turn = turn(facing);
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double across = x - 0.5;
        double out = z - 0.5;
        return new Vec3(anchor.getX() + 0.5 + cos * across + sin * out, anchor.getY() + y,
            anchor.getZ() + 0.5 - sin * across + cos * out);
    }
}
