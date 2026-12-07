package dev.neonart.sign;

import dev.neonart.design.DesignCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A sign's anchor saving its design in the terms of Minecraft 1.21.11 to 26.x, under its key (see {@link
 * SignBlockEntity}). A design that fails to load, which the game logs, loads as none.
 */
public final class NeonSignBlockEntity extends SignBlockEntity {
    public NeonSignBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        loaded(input.read(DESIGN, DesignCodecs.CODEC).orElse(null));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(DESIGN, DesignCodecs.CODEC, design());
    }

    /** The design goes onto an item as its component alone, not again in the block entity data copied with it. */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard(DESIGN);
    }
}
