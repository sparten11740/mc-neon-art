package dev.neonart.sign;

import dev.neonart.NeonArt;
import dev.neonart.design.DesignCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A sign's anchor saving its design in Minecraft 1.21.1's terms, under its key in the block entity's tag (see {@link
 * SignBlockEntity}). A design that fails to load is logged and loads as none.
 */
public final class NeonSignBlockEntity extends SignBlockEntity {
    public NeonSignBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loaded(tag.contains(DESIGN) ? DesignCodecs.CODEC.parse(NbtOps.INSTANCE, tag.get(DESIGN))
            .resultOrPartial(why -> NeonArt.LOG.warn("A sign at {} lost its design: {}", worldPosition, why))
            .orElse(null) : null);
        loadedMount(tag.contains(MOUNT) ? tag.getString(MOUNT) : null);
        loadedGlass(tag.contains(GLASS) ? tag.getString(GLASS) : null);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (design() != null) {
            tag.put(DESIGN, DesignCodecs.CODEC.encodeStart(NbtOps.INSTANCE, design()).getOrThrow());
        }
        if (savedMount() != null) {
            tag.putString(MOUNT, savedMount());
        }
        if (savedGlass() != null) {
            tag.putString(GLASS, savedGlass());
        }
    }

    /**
     * The design goes onto an item as its component alone, not again in the block entity data copied with it; nor do
     * the mount and the glass, found afresh where the sign is placed again, and the anchor's place, which a creative
     * player's ctrl-pick copies with it on 1.21.1 (and the item would not stack with signs of its design for it). Only
     * what writes onto an item calls this, so nothing else loses the place.
     */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(DESIGN);
        tag.remove(MOUNT);
        tag.remove(GLASS);
        tag.remove("x");
        tag.remove("y");
        tag.remove("z");
    }
}
