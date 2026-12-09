package dev.neonart.sign;

import dev.neonart.NeonArt;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.Mount.Hold;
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
 * Hanging a sign: where its cells go for a design placed on a block's face, held as {@link Mounting} picks, whether it
 * may hang there, and hanging it. Every cell it would cover is checked: within the world's height and border, a block
 * the player may build at, free (air, a replaceable block or water), and held where its mount holds it ({@link
 * Mount#hold}); and the anchor's chunk keeps within its budget of designs, so no chunk's data grows past what a client
 * takes. A sign hangs whole or not at all.
 */
public final class SignPlacing {
    /** The most bytes of designs a chunk holds: an eighth of the most a client takes in one packet, compressed. */
    public static final int CHUNK_BUDGET = 256 * 1024;

    private final Direction facing;
    private final Mount mount;
    private final Design design;
    private final BlockPos anchor;

    private SignPlacing(Mounting mounting, Design design, BlockPos anchor) {
        this.facing = mounting.facing();
        this.mount = mounting.mount();
        this.design = design;
        this.anchor = anchor;
    }

    /**
     * A design placed on a block's face, held as given, in the block before that face: on a wall, its cell for the
     * block clicked ({@link SignCells#clicked}) there; on a bracket, its column against the wall there, its middle row
     * level with it; standing, its bottom row's middle cell there, over the post or base; hanging, its top row's.
     */
    public static SignPlacing at(BlockPos clicked, Direction face, Design design, Mounting mounting) {
        Cell middle = SignCells.clicked(design.width(), design.height());
        BlockPos inFront = clicked.relative(face);
        Direction right = SignBlock.right(mounting.facing());
        BlockPos anchor = switch (mounting.mount()) {
            case WALL -> inFront.relative(right, -middle.col()).below(middle.row());
            case BRACKET_LEFT -> inFront.below(middle.row());
            case BRACKET_RIGHT -> inFront.relative(right, 1 - design.width()).below(middle.row());
            case POST, BASE -> inFront.relative(right, -middle.col());
            case HANGING -> inFront.relative(right, -middle.col()).below(design.height() - 1);
        };
        return new SignPlacing(mounting, design, anchor);
    }

    /** A design placed flat on a wall, its face clicked, as by a player looking straight at it. */
    public static SignPlacing at(BlockPos clicked, Direction face, Design design) {
        return at(clicked, face, design, new Mounting(Mount.WALL, face));
    }

    /** How the sign is held. */
    public Mount mount() {
        return mount;
    }

    /** Where the sign's anchor goes. */
    public BlockPos anchor() {
        return anchor;
    }

    /** The way the sign faces. */
    public Direction facing() {
        return facing;
    }

    /**
     * The cells that would not fit where they go as the world stands: outside it, where a block stands, or not held
     * where their mount holds them; who places it and the chunk's budget, which the server alone knows, left out.
     */
    public List<Cell> misfits(Level level) {
        return SignCells.cells(design.width(), design.height()).stream().filter(cell -> misfits(level, cell)).toList();
    }

    private boolean misfits(Level level, Cell cell) {
        BlockPos at = SignBlock.cellPos(anchor, facing, cell);
        return outside(level, at) || fit(level, at, cell).isPresent();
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
        for (Cell cell : SignCells.cells(design.width(), design.height())) {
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

    private Optional<Component> refusal(Level level, @Nullable Player player, ItemStack stack, Cell placed) {
        BlockPos cell = SignBlock.cellPos(anchor, facing, placed);
        if (outside(level, cell)) {
            return refused("outside_world");
        }
        if (player != null && (!level.mayInteract(player, cell) || !player.mayUseItemAt(cell, facing, stack)
            || !Claims.mayPlace(level, cell, player))) {
            return refused("not_allowed");
        }
        return fit(level, cell, placed);
    }

    private static boolean outside(Level level, BlockPos cell) {
        return level.isOutsideBuildHeight(cell) || !level.getWorldBorder().isWithinBounds(cell);
    }

    // Why a cell would not fit where it goes, the world's edge aside: a block in its way, or nothing to hold it.
    private Optional<Component> fit(Level level, BlockPos cell, Cell placed) {
        BlockState there = level.getBlockState(cell);
        FluidState fluid = there.getFluidState();
        if (!there.canBeReplaced() || !fluid.isEmpty() && !fluid.is(FluidTags.WATER)) {
            return refused("no_room");
        }
        Hold hold = mount.hold(placed, design.width(), design.height());
        if (hold == null || SignBlock.holds(level, cell, SignSpace.toward(facing, hold), hold)) {
            return Optional.empty();
        }
        return switch (hold) {
            case BEHIND -> refused("no_wall");
            case LEFT, RIGHT -> refused("no_bracket_wall");
            case ABOVE -> refused("no_ceiling");
            case BELOW -> refused("no_footing");
        };
    }

    private static Optional<Component> refused(String why) {
        return Optional.of(Component.translatable(NeonArt.MOD_ID + ".sign.refused." + why));
    }

    /**
     * Hangs the sign, every cell at once, the anchor first with its design and mount. Each cell placed is the neighbor
     * its neighbors placed before it expect, so none goes. Its cells holding water hold it on; those its tubes run
     * through are lit; each is on or off as the design answers the redstone signal at the cells it hangs in.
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
                sign.setDesign(design, mount);
            }
        }
    }
}
