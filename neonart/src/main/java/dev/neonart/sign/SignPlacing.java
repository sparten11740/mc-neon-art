package dev.neonart.sign;

import dev.neonart.NeonArt;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Hanging a sign: where its cells go for a design placed on a block's face, whether it may hang there, and hanging it.
 * Every cell it would cover is checked: within the world's height and border, a block the player may build at, free
 * (air, a replaceable block or water) and with a solid wall behind it; and the anchor's chunk keeps within its budget
 * of designs, so no chunk's data grows past what a client takes. A sign hangs whole or not at all.
 */
public final class SignPlacing {
    /** The most bytes of designs a chunk holds: an eighth of the most a client takes in one packet, compressed. */
    public static final int CHUNK_BUDGET = 256 * 1024;

    private final Direction facing;
    private final Design design;
    private final BlockPos anchor;

    private SignPlacing(Direction facing, Design design, BlockPos anchor) {
        this.facing = facing;
        this.design = design;
        this.anchor = anchor;
    }

    /**
     * A design placed on a block's face: the sign faces out of it, its cell for the block clicked ({@link
     * SignCells#clicked}) in front of that face.
     */
    public static SignPlacing at(BlockPos clicked, Direction face, Design design) {
        Cell middle = SignCells.clicked(design.width(), design.height());
        BlockPos inFront = clicked.relative(face);
        BlockPos anchor = face.getAxis().isHorizontal()
            ? inFront.relative(SignBlock.right(face), -middle.col()).below(middle.row()) : inFront;
        return new SignPlacing(face, design, anchor);
    }

    /** Where the sign's anchor goes. */
    public BlockPos anchor() {
        return anchor;
    }

    /** Where every cell goes, the anchor first. */
    public List<BlockPos> cells() {
        return SignCells.cells(design.width(), design.height()).stream()
            .map(cell -> SignBlock.cellPos(anchor, facing, cell)).toList();
    }

    /**
     * Why the sign may not hang here, said to the player, or nothing where it may. A player of none, as a machine
     * placing it, is asked no permission.
     */
    public Optional<Component> refusal(Level level, @Nullable Player player, ItemStack stack) {
        if (!facing.getAxis().isHorizontal()) {
            return refused("not_on_a_wall");
        }
        for (BlockPos cell : cells()) {
            Optional<Component> refusal = refusal(level, player, stack, cell);
            if (refusal.isPresent()) {
                return refusal;
            }
        }
        boolean fits = bytesInChunk(level, anchor) + DesignCodecs.bytes(design) <= CHUNK_BUDGET;
        return fits ? Optional.empty() : refused("chunk_full");
    }

    /** The bytes the designs of the signs anchored in a block's chunk take, as the chunk budget counts them. */
    public static int bytesInChunk(Level level, BlockPos pos) {
        return level.getChunkAt(pos).getBlockEntities().values().stream()
            .mapToInt(entity -> entity instanceof SignBlockEntity sign ? sign.bytes() : 0).sum();
    }

    private Optional<Component> refusal(Level level, @Nullable Player player, ItemStack stack, BlockPos cell) {
        if (level.isOutsideBuildHeight(cell) || !level.getWorldBorder().isWithinBounds(cell)) {
            return refused("outside_world");
        }
        if (player != null && (!level.mayInteract(player, cell) || !player.mayUseItemAt(cell, facing, stack)
            || !Claims.mayPlace(level, cell, player))) {
            return refused("not_allowed");
        }
        BlockState there = level.getBlockState(cell);
        FluidState fluid = there.getFluidState();
        if (!there.canBeReplaced() || !fluid.isEmpty() && !fluid.is(FluidTags.WATER)) {
            return refused("no_room");
        }
        BlockPos wall = cell.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing) ? Optional.empty() : refused("no_wall");
    }

    private static Optional<Component> refused(String why) {
        return Optional.of(Component.translatable(NeonArt.MOD_ID + ".sign.refused." + why));
    }

    /**
     * Hangs the sign, every cell at once, the anchor first with its design. Each cell placed is the neighbor its
     * neighbors placed before it expect, so none goes. Its cells holding water hold it on; those its tubes run through
     * are lit; each is on or off as the design answers the redstone signal at the cells it hangs in.
     */
    public void place(Level level) {
        Set<Cell> lit = SignCells.lit(design);
        boolean on = SignBlock.switchedOn(level, anchor, facing, design);
        for (Cell cell : SignCells.cells(design.width(), design.height())) {
            BlockPos at = SignBlock.cellPos(anchor, facing, cell);
            boolean water = level.getFluidState(at).getType() == Fluids.WATER;
            level.setBlock(at, Signs.block().cell(facing, cell, design.width(), design.height(), lit.contains(cell), on,
                water), Block.UPDATE_ALL);
            if (cell.col() == 0 && cell.row() == 0 && level.getBlockEntity(at) instanceof SignBlockEntity sign) {
                sign.setDesign(design);
            }
        }
    }
}
