package dev.neonart.sign;

import dev.neonart.NeonArt;
import dev.neonart.design.DesignCodecs;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.state.BlockState;
//? if forge
import net.minecraft.world.phys.AABB;

/**
 * A sign's anchor saving its design in Minecraft 1.20.1's terms, under its key in the block entity's tag (see {@link
 * SignBlockEntity}). A design that fails to load is logged and loads as none.
 */
public final class NeonSignBlockEntity extends SignBlockEntity {
    public NeonSignBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loaded(tag.contains(DESIGN) ? DesignCodecs.CODEC.parse(NbtOps.INSTANCE, tag.get(DESIGN))
            .resultOrPartial(why -> NeonArt.LOG.warn("A sign at {} lost its design: {}", worldPosition, why))
            .orElse(null) : null);
        loadedMount(tag.contains(MOUNT) ? tag.getString(MOUNT) : null);
        loadedGlass(tag.contains(GLASS) ? tag.getString(GLASS) : null);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (design() != null) {
            tag.put(DESIGN, DesignCodecs.tag(design()));
        }
        if (savedMount() != null) {
            tag.putString(MOUNT, savedMount());
        }
        if (savedGlass() != null) {
            tag.putString(GLASS, savedGlass());
        }
    }

    //? if forge {
    /** The box Forge culls it by, which it asks of the block entity: round every block the sign covers. */
    @Override
    public AABB getRenderBoundingBox() {
        return bounds();
    }
    //?}
}
