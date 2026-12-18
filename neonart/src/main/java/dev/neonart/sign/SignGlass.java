package dev.neonart.sign;

import dev.neonart.mc.Mc;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A sign inside glass ({@link dev.neonart.sign.rules.Mount#GLASS}): the glass each of its cells took the place of,
 * which its anchor keeps by the block's name, and that glass given back as a player breaks the sign. The cell broken
 * goes, its glass smashed with it; every other cell gets its glass back; the sign drops as any does. A sign taken
 * apart otherwise, as by an explosion, goes as any does, its glass with it.
 */
public final class SignGlass {
    /**
     * The blocks a sign placed on takes the place of, standing inside them: the glass blocks, every color and tinted,
     * as the loaders' common tag and the game's own name them.
     */
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, Mc.id("sign_glass"));

    private SignGlass() {
    }

    /** The names of the blocks at a sign's cells, in the order given, the anchor first. */
    public static List<String> at(Level level, List<BlockPos> cells) {
        return cells.stream().map(cell -> BuiltInRegistries.BLOCK.getKey(level.getBlockState(cell).getBlock())
            .toString()).toList();
    }

    /**
     * The glass a sign's cell took the place of, by the cell's place among the sign's cells: plain glass where none
     * was kept for it, air where the block named is no longer in the game.
     */
    public static BlockState of(List<String> glass, int index) {
        return index < glass.size() ? Mc.block(glass.get(index)).defaultBlockState() : Blocks.GLASS.defaultBlockState();
    }

    /**
     * A player about to break a cell of a sign inside glass: each other cell gets its glass back, quietly, so none of
     * them goes as the sign falls apart; then the anchor, where it is not the cell broken, is broken with its drop, the
     * sign itself, which a creative player doesn't get, and gets its glass back too. The cell broken then goes as the
     * player breaks it.
     */
    static void giveBack(Level level, BlockPos broken, BlockState state, Player player) {
        BlockPos anchor = SignBlock.anchorOf(state, broken);
        if (!(level.getBlockEntity(anchor) instanceof SignBlockEntity sign) || sign.design() == null) {
            return;
        }
        Lie lie = SignBlock.lieOf(level.getBlockState(anchor));
        List<Cell> cells = SignCells.cells(sign.design().width(), sign.design().height());
        List<String> glass = sign.glass();
        for (int i = 1; i < cells.size(); i++) {
            BlockPos at = SignBlock.cellPos(anchor, lie, cells.get(i));
            if (!at.equals(broken) && level.getBlockState(at).getBlock() instanceof SignBlock) {
                level.setBlock(at, of(glass, i), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        if (!anchor.equals(broken)) {
            level.destroyBlock(anchor, !player.isCreative(), player);
            level.setBlock(anchor, of(glass, 0), Block.UPDATE_ALL);
        }
    }
}
