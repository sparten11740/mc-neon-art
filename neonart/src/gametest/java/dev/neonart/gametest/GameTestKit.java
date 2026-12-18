package dev.neonart.gametest;

import dev.neonart.mc.Mc;
import dev.neonart.net.DesignPackets;
import dev.neonart.survival.rules.Bill;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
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
    /** The data version the game takes a structure saved with none to be at, as its own loader does. */
    private static final int UNVERSIONED = 500;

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
     * 1.20.1, whose items have no components, takes it off the item again in the player's inventory.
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
        *///?} else if 1.21.1 {
        CompoundTag tag = entity.saveCustomAndMetadata(helper.getLevel().registryAccess());
        entity.removeComponentsFromTag(tag);
        net.minecraft.world.item.BlockItem.setBlockEntityData(stack, entity.getType(), tag);
        stack.applyComponents(entity.collectComponents());
        //?} else {
        /*net.minecraft.world.item.BlockItem.setBlockEntityData(stack, entity.getType(), entity.saveWithFullMetadata());
        stack.getOrCreateTagElement("display").put("Lore", new net.minecraft.nbt.ListTag());
        StackKit.inInventory(helper, stack);
        *///?}
        return stack;
    }

    /** A structure template of the site's blocks in a box, their block entities saved as a structure saves them. */
    static StructureTemplate template(GameTestHelper helper, BlockPos corner, BlockPos size) {
        //? if >=26.4 {
        /*return StructureTemplate.createFromWorld(helper.getLevel(), helper.absolutePos(corner), size, "", false,
            java.util.List.of());
        *///?} else if >1.21.1 {
        /*StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(helper.getLevel(), helper.absolutePos(corner), size, false, java.util.List.of());
        return template;
        *///?} else {
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(helper.getLevel(), helper.absolutePos(corner), size, false, (Block) null);
        return template;
        //?}
    }

    /** A box of the site saved as a structure, its blocks and their block entities, as this version saves one. */
    static CompoundTag saveStructure(GameTestHelper helper, BlockPos corner, BlockPos size) {
        return template(helper, corner, size).save(new CompoundTag());
    }

    /**
     * Places a saved structure on the site from a corner, first upgraded from the version that saved it to this one,
     * as the game upgrades a structure it loads; neither turned nor mirrored, as the site never is.
     */
    static void placeStructure(GameTestHelper helper, CompoundTag saved, BlockPos corner) {
        ServerLevel level = helper.getLevel();
        CompoundTag upgraded = DataFixTypes.STRUCTURE.updateToCurrentVersion(level.getServer().getFixerUpper(), saved,
            NbtUtils.getDataVersion(saved, UNVERSIONED));
        //? if >=26.4 {
        /*StructureTemplate template = StructureTemplate.load(level.holderLookup(Registries.BLOCK), upgraded);
        *///?} else {
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), upgraded);
        //?}
        BlockPos origin = helper.absolutePos(corner);
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(),
            Block.UPDATE_CLIENTS);
    }

    /** The data version this Minecraft version saves at. */
    static int dataVersion() {
        //? if >=1.21.6 {
        /*return SharedConstants.getCurrentVersion().dataVersion().version();
        *///?} else
        return SharedConstants.getCurrentVersion().getDataVersion().getVersion();
    }

    /** How mobs find their way through a block of the level, as a pig on it does. */
    static PathType pathType(Mob pig, BlockPos pos) {
        //? if >=1.21.1 {
        return WalkNodeEvaluator.getPathTypeStatic(pig, pos);
        //?} else
        /*return WalkNodeEvaluator.getBlockPathTypeStatic(pig.level(), pos.mutable());*/
    }

    /** Writes a tag to a file, compressed as the game writes its saves. */
    static void writeNbt(CompoundTag tag, Path file) throws IOException {
        try (OutputStream out = Files.newOutputStream(file)) {
            NbtIo.writeCompressed(tag, out);
        }
    }

    /** Reads a tag from a file written as the game writes its saves. */
    static CompoundTag readNbt(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            //? if >=1.21.1 {
            return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            //?} else
            /*return NbtIo.readCompressed(in);*/
        } catch (IOException e) {
            throw new UncheckedIOException("could not read " + file, e);
        }
    }

    /** Sets a level's time of day, in the game's ticks: from 26.1, its own clock's. */
    static void setDayTime(ServerLevel level, long ticks) {
        //? if >=26.1 {
        /*level.clockManager().setTotalTicks(level.dimensionType().defaultClock().orElseThrow(), ticks);
        *///?} else
        level.setDayTime(ticks);
    }
}
