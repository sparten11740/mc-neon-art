package dev.neonart.sign;

import dev.neonart.sign.rules.Mount.Hold;
import dev.neonart.sign.rules.SignCells.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * A sign's own space ({@link dev.neonart.tube.rules.TubeMesh}'s, in blocks: x to its right as the player faces it, y
 * up its design, z out of its front, its anchor cell's lower left corner where that block's is) and the world's: a
 * sign standing upright facing south, its right to the east, stands in its anchor's block as its space does; lying any
 * other way ({@link Lie}), it is turned about the block's middle so its x, y and z run to its right, up and out. What
 * draws a sign and what lights it place it alike by this.
 */
public final class SignSpace {
    private SignSpace() {
    }

    /** The way from a cell of a sign lying one way to what holds it, held as seen from the sign's front. */
    public static Direction toward(Lie lie, Hold hold) {
        return switch (hold) {
            case BEHIND, PANE_BEHIND -> lie.out().getOpposite();
            case PANE_BEFORE -> lie.out();
            case LEFT -> lie.right().getOpposite();
            case RIGHT -> lie.right();
            case ABOVE -> lie.up();
            case BELOW -> lie.up().getOpposite();
        };
    }

    /** Where a sign's cell is, from its anchor: its column to the sign's right, its row up it. */
    public static BlockPos cellPos(BlockPos anchor, Lie lie, Cell cell) {
        return anchor.relative(lie.right(), cell.col()).relative(lie.up(), cell.row());
    }

    /** Where the anchor of a sign lying one way is, from the place of one of its cells. */
    public static BlockPos anchorOf(BlockPos pos, Lie lie, Cell cell) {
        return pos.relative(lie.right(), -cell.col()).relative(lie.up(), -cell.row());
    }

    /** Where a point of the space of a sign anchored at a place, lying a way, lies in the world. */
    public static Vec3 inWorld(BlockPos anchor, Lie lie, double x, double y, double z) {
        Direction right = lie.right();
        Direction up = lie.up();
        Direction out = lie.out();
        double across = x - 0.5;
        double along = y - 0.5;
        double off = z - 0.5;
        return new Vec3(anchor.getX() + 0.5 + across * right.getStepX() + along * up.getStepX() + off * out.getStepX(),
            anchor.getY() + 0.5 + across * right.getStepY() + along * up.getStepY() + off * out.getStepY(),
            anchor.getZ() + 0.5 + across * right.getStepZ() + along * up.getStepZ() + off * out.getStepZ());
    }
}
