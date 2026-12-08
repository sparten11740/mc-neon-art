package dev.neonart.sign;

import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.light.SignLights;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A sign's anchor: the block entity of its lower left cell, holding its design, the same on every Minecraft version.
 * Saved with the world and sent to clients as they load it and whenever it changes; its design is the component its
 * item carries, so its loot table copies it onto the item it drops. Each version's {@code NeonSignBlockEntity} saves
 * and loads the design in that version's terms.
 */
public abstract class SignBlockEntity extends BlockEntity {
    /** The key the design is saved under. */
    protected static final String DESIGN = "design";

    @Nullable
    private Design design;
    /** How many bytes the design takes in its chunk's data, for the chunk's budget. */
    private int bytes;

    protected SignBlockEntity(BlockPos pos, BlockState state) {
        super(Signs.blockEntityType(), pos, state);
    }

    /** The sign's design; none only before it is first set, or where a save held none. */
    @Nullable
    public Design design() {
        return design;
    }

    /**
     * Whether the sign is switched on, as its design answers redstone ({@link SignBlock#ON}); on where its anchor's
     * state is not a sign's, as for a moment while it is taken down.
     */
    public boolean switchedOn() {
        BlockState state = getBlockState();
        return !state.hasProperty(SignBlock.ON) || state.getValue(SignBlock.ON);
    }

    /** How many bytes the design takes in its chunk's data. */
    public int bytes() {
        return bytes;
    }

    /** Sets the design, saved with the world and sent to the clients that see the sign. */
    public void setDesign(Design newDesign) {
        loaded(newDesign);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Takes a design loaded from a save or from the server, or none. */
    protected void loaded(@Nullable Design loaded) {
        design = loaded;
        bytes = loaded == null ? 0 : DesignCodecs.bytes(loaded);
    }

    /** Gone from its level, on a client: its light goes with it ({@link SignLights}). */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && level.isClientSide()) {
            SignLights.gone(this);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** What a client is sent of it: its design, as saved. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    /** The design, as the component the item carries, which the loot table and picking a cell copy. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (design != null) {
            components.set(Signs.designComponent(), design);
        }
    }
}
