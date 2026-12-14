package dev.neonart.gametest;

import dev.neonart.mc.Mc;
import dev.neonart.net.DesignPackets;
import dev.neonart.survival.rules.Bill;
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
import net.minecraft.world.phys.Vec3;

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

    /** Fails saying why, where something that should hold does not. */
    static void check(boolean holds, String why) {
        if (!holds) {
            throw new IllegalStateException(why);
        }
    }

    /** Where on the site the make-believe player stands as each test takes it: before the middle, facing south. */
    static final Vec3 STANDS_AT = new Vec3(4.5, 1, 1.5);

    /**
     * The loader's make-believe player on the test's level, in a game mode, carrying nothing, as it stood before any
     * test: the loader keeps one for each level, so where the test before left it, crouching, under an effect, with
     * another slot selected or just after an edit of a held sign, is put right.
     */
    static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = serverPlayers.apply(helper.getLevel());
        player.setGameMode(mode);
        player.getInventory().clearContent();
        player.setShiftKeyDown(false);
        player.removeAllEffects();
        DesignPackets.forget(player);
        standAt(player, helper.absoluteVec(STANDS_AT));
        //? if >1.21.1 {
        /*player.getInventory().setSelectedSlot(0);
        *///?} else {
        player.getInventory().selected = 0;
        //?}
        return player;
    }

    /** Puts a player at a place in the level, facing south, as every test stands them first. */
    static void standAt(ServerPlayer player, Vec3 at) {
        //? if >1.21.1 {
        /*player.snapTo(at.x, at.y, at.z, 0, 0);
        *///?} else {
        player.moveTo(at.x, at.y, at.z, 0, 0);
        //?}
    }

    /**
     * Gives a player 64 of every item a sign's bill may name, so their edits and copies pay without running short: in
     * the slots above the hotbar (9 on), the hands and hotbar left as they are.
     */
    static void stocked(ServerPlayer player) {
        for (int i = 0; i < Bill.ITEMS.size(); i++) {
            player.getInventory().setItem(9 + i, new ItemStack(Mc.item(Bill.ITEMS.get(i)), 64));
        }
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
     * with the block entity's data saved onto it as the game copies it, then its components. On 1.21.1 the client
     * copies it with its id and place (Minecraft.addCustomNbtData), later the server without (addBlockDataToItem).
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
        *///?} else {
        net.minecraft.nbt.CompoundTag tag = entity.saveCustomAndMetadata(helper.getLevel().registryAccess());
        entity.removeComponentsFromTag(tag);
        net.minecraft.world.item.BlockItem.setBlockEntityData(stack, entity.getType(), tag);
        stack.applyComponents(entity.collectComponents());
        //?}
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

    /** Sets a level's time of day, in the game's ticks: from 26.1, its own clock's. */
    static void setDayTime(ServerLevel level, long ticks) {
        //? if >=26.1 {
        /*level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), ticks);
        *///?} else
        level.setDayTime(ticks);
    }
}
