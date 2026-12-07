package dev.neonart.gametest;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * The GameTests' make-believe players, and the GameTest helper's calls that differ between Minecraft versions, so the
 * tests themselves never branch on one.
 */
final class GameTestKit {
    /**
     * The loader's make-believe server players, as its glue hands them to {@link NeonArtTests#all}: players the game
     * takes for real ones on the server, though none logs in.
     */
    static Function<ServerLevel, ServerPlayer> serverPlayers;

    private GameTestKit() {
    }

    /** The loader's make-believe player on the test's level, in a game mode, carrying nothing. */
    static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = serverPlayers.apply(helper.getLevel());
        player.setGameMode(mode);
        player.getInventory().clearContent();
        return player;
    }

    /** Ticks the water at a block of the site once, as the level does when its tick comes: it flows on. */
    static void tickFluid(GameTestHelper helper, BlockPos at) {
        BlockPos pos = helper.absolutePos(at);
        ServerLevel level = helper.getLevel();
        //? if >=1.21.2 {
        /*level.getFluidState(pos).tick(level, pos, level.getBlockState(pos));
        *///?} else
        level.getFluidState(pos).tick(level, pos);
    }

    /** What picking a block of the site gives, as middle-clicking it in creative mode does. */
    static ItemStack picked(GameTestHelper helper, BlockPos at) {
        BlockPos pos = helper.absolutePos(at);
        BlockState state = helper.getLevel().getBlockState(pos);
        //? if >=1.21.4 {
        /*return state.getCloneItemStack(helper.getLevel(), pos, true);
        *///?} else
        return state.getBlock().getCloneItemStack(helper.getLevel(), pos, state);
    }

    /**
     * What picking a block of the site with its data gives, as a creative player's ctrl-pick does: the picked item,
     * with the block entity's data saved onto it as the game copies it, then its components.
     */
    static ItemStack pickedWithData(GameTestHelper helper, BlockPos at) {
        ItemStack stack = picked(helper, at);
        BlockEntity entity = helper.getLevel().getBlockEntity(helper.absolutePos(at));
        //? if >1.21.1 {
        /*var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
            net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        entity.saveCustomOnly(output);
        entity.removeComponentsFromTag(output);
        net.minecraft.world.item.BlockItem.setBlockEntityData(stack, entity.getType(), output);
        stack.applyComponents(entity.collectComponents());
        *///?} else
        entity.saveToItem(stack, helper.getLevel().registryAccess());
        return stack;
    }

    /** A structure template of the site's blocks in a box, their block entities saved as a structure saves them. */
    static StructureTemplate template(GameTestHelper helper, BlockPos corner, BlockPos size) {
        StructureTemplate template = new StructureTemplate();
        //? if >1.21.1 {
        /*template.fillFromWorld(helper.getLevel(), helper.absolutePos(corner), size, false, java.util.List.of());
        *///?} else
        template.fillFromWorld(helper.getLevel(), helper.absolutePos(corner), size, false, (Block) null);
        return template;
    }
}
