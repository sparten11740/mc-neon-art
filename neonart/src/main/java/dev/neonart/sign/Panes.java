package dev.neonart.sign;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The panes a sign hangs against ({@link dev.neonart.sign.rules.Mount#ON_PANE}): glass panes of any color, iron and
 * copper bars, and any other mod's block of the game's pane kind.
 */
final class Panes {
    private Panes() {
    }

    /** Whether a block is a pane. */
    static boolean is(BlockState state) {
        return state.getBlock() instanceof IronBarsBlock;
    }

    /** Whether a block is a pane running across a side of its block, joined to what stands to either side of it. */
    static boolean across(BlockState state, Direction side) {
        return is(state) && (joined(state, side.getClockWise()) || joined(state, side.getCounterClockWise()));
    }

    private static boolean joined(BlockState pane, Direction to) {
        return pane.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(to));
    }
}
