package dev.neonart.sign;

import com.mojang.serialization.Codec;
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
        loadedMount(input.read(MOUNT, Codec.STRING).orElse(null));
        loadedGlass(input.read(GLASS, Codec.STRING).orElse(null));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable(DESIGN, DesignCodecs.CODEC, design());
        output.storeNullable(MOUNT, Codec.STRING, savedMount());
        output.storeNullable(GLASS, Codec.STRING, savedGlass());
    }

    /**
     * The design goes onto an item as its component alone, not again in the block entity data copied with it; nor do
     * the mount and the glass, found afresh where the sign is placed again.
     */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard(DESIGN);
        output.discard(MOUNT);
        output.discard(GLASS);
    }
}
