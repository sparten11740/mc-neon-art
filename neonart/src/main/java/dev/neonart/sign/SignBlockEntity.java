package dev.neonart.sign;

import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.light.SignLights;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.MountParts;
import dev.neonart.sign.rules.MountParts.Box;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.tube.rules.TubeMesh;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
//? if >=26.4 {
/*import net.minecraft.core.HolderGetter;
*///?} else if >=1.21.1
import net.minecraft.core.HolderLookup;
//? if >=1.21.1
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A sign's anchor: the block entity of its lower left cell, holding its design, the same on every Minecraft version.
 * Saved with the world and sent to clients as they load it and whenever it changes; its design is the component its
 * item carries, so its loot table copies it onto the item it drops. Each version's {@code NeonSignBlockEntity} saves
 * and loads the design in that version's terms.
 */
public abstract class SignBlockEntity extends BlockEntity {
    /** The key the design is saved under. */
    protected static final String DESIGN = "design";
    /** The key the mount is saved under, left out for the wall, as signs were saved before mounts. */
    protected static final String MOUNT = "mount";
    /** The key the glass a sign inside glass took the place of is saved under, left out for every other mount. */
    protected static final String GLASS = "glass";

    @Nullable
    private Design design;
    /** How many bytes the design takes in its chunk's data, for the chunk's budget. */
    private int bytes;
    private Mount mount = Mount.WALL;
    private List<String> glass = List.of();
    // The metal the sign is held by, as last fitted, the design and mount it is being fitted to, and the fitting off
    // the render thread; none before it is asked.
    private List<Box> parts = List.of();
    @Nullable
    private Design partsDesign;
    private Mount partsMount = Mount.WALL;
    @Nullable
    private CompletableFuture<List<Box>> fitting;
    // Whether the sign's hours lit it as its server tick last looked; none before it first looks, as after loading.
    @Nullable
    private Boolean hoursLit;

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

    /**
     * Whether the sign's hours light it now, as its server tick finds, kept for its next look: whether that turned
     * since it last looked, or it never had.
     */
    public boolean hoursTurned(boolean lit) {
        boolean turned = hoursLit == null || hoursLit != lit;
        hoursLit = lit;
        return turned;
    }

    /** How many bytes the design takes in its chunk's data. */
    public int bytes() {
        return bytes;
    }

    /** How the sign is held ({@link Mount}): on its wall where it was placed so, or saved before mounts. */
    public Mount mount() {
        return mount;
    }

    /**
     * The metal the sign is held by ({@link MountParts}), as drawing asks for it each frame: fitted to its design's
     * tubes once for each design and mount it takes, off the render thread, as its meshes are; what was fitted last
     * until then, none at first, and none where it carries no design. Render thread only.
     */
    public List<Box> mountParts() {
        if (design == null) {
            return List.of();
        }
        if (partsDesign != design || partsMount != mount) {
            Design fitted = design;
            Mount held = mount;
            partsDesign = fitted;
            partsMount = held;
            fitting = CompletableFuture.supplyAsync(() -> MountParts.of(held, fitted), Util.backgroundExecutor())
                .exceptionally(failed -> List.of());
        }
        if (fitting != null && fitting.isDone()) {
            parts = fitting.join();
            fitting = null;
        }
        return parts;
    }

    /**
     * The glass each cell of a sign inside glass took the place of ({@link SignGlass}), by name, in the order of its
     * cells, the anchor first; none for any other mount.
     */
    public List<String> glass() {
        return glass;
    }

    /** Sets the design and how the sign is held, both saved with the world and sent to the clients that see it. */
    public void setDesign(Design newDesign, Mount held) {
        setDesign(newDesign, held, List.of());
    }

    /**
     * Sets the design, how the sign is held and, inside glass, the glass each cell took the place of, all saved with
     * the world and sent to the clients that see it.
     */
    public void setDesign(Design newDesign, Mount held, List<String> newGlass) {
        mount = held;
        glass = List.copyOf(newGlass);
        setDesign(newDesign);
    }

    /** Sets the design, saved with the world and sent to the clients that see the sign. */
    public void setDesign(Design newDesign) {
        loaded(newDesign);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Takes a mount loaded from a save or from the server, by its name: the wall for none ({@link Mount#byId}). */
    protected void loadedMount(@Nullable String id) {
        mount = Mount.byId(id);
    }

    /** The name the mount is saved by, or none for the wall, which signs saved before mounts are on. */
    @Nullable
    protected String savedMount() {
        return mount == Mount.WALL ? null : mount.id();
    }

    /** Takes the glass loaded from a save or from the server, its names joined by commas, or none. */
    protected void loadedGlass(@Nullable String names) {
        glass = names == null || names.isEmpty() ? List.of() : List.of(names.split(","));
    }

    /** The names of the glass each cell took the place of, joined by commas, or none where it took none. */
    @Nullable
    protected String savedGlass() {
        return glass.isEmpty() ? null : String.join(",", glass);
    }

    /** Takes a design loaded from a save or from the server, or none. */
    protected void loaded(@Nullable Design loaded) {
        design = loaded;
        bytes = loaded == null ? 0 : DesignCodecs.bytes(loaded);
    }

    /**
     * The box round every block a sign covers, for a loader that culls its renderer by one, grown by as far as its
     * glow reaches past them ({@link TubeMesh#REACH}), so its glow does not go as its blocks leave the screen: its
     * anchor's block alone where it carries no design.
     */
    public AABB bounds() {
        if (design == null) {
            return new AABB(worldPosition);
        }
        BlockPos far = SignBlock.cellPos(worldPosition, SignBlock.lieOf(getBlockState()),
            new Cell(design.width() - 1, design.height() - 1));
        return new AABB(worldPosition).minmax(new AABB(far)).inflate(TubeMesh.REACH);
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

    /** What a client is sent of it: its design, mount and glass, as saved. */
    //? if >=26.4 {
    /*@Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }
    *///?} else if >=1.21.1 {
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
    //?} else {
    /*@Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }
    *///?}

    //? if >=1.21.1 {
    /** The design, as the component the item carries, which the loot table and picking a cell copy. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (design != null) {
            components.set(SignDesigns.component(), design);
        }
    }
    //?}
}
