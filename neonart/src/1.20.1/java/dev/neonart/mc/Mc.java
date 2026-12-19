package dev.neonart.mc;

import dev.neonart.NeonArt;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How Minecraft 1.20.1 names things and sets them up, where versions differ: the one place shared code asks, so it
 * never branches on a version. Each version tree has its own.
 */
public final class Mc {
    private Mc() {
    }

    /** An id in Neon Art's namespace. */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(NeonArt.MOD_ID, path);
    }

    /** An item by its full name, as minecraft:glass_pane; air for a name the game doesn't know. */
    public static Item item(String name) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(name));
    }

    /** A block by its full name, as minecraft:glass; air for a name the game doesn't know. */
    public static Block block(String name) {
        return BuiltInRegistries.BLOCK.get(new ResourceLocation(name));
    }

    /** A block's properties as its version needs them to register it by name: as they are, before 1.21.2. */
    public static BlockBehaviour.Properties blockProperties(String name, BlockBehaviour.Properties properties) {
        return properties;
    }

    /** An item's properties as its version needs them to register it by name: as they are, before 1.21.2. */
    public static Item.Properties itemProperties(String name, Item.Properties properties) {
        return properties;
    }

    /** A use that worked, swinging the hand: on the client, where it is seen, and on the server, consumed. */
    public static InteractionResult success(Level level) {
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Says something to a player over their hotbar. */
    public static void tell(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    /** Gives a player an item on the server: into their inventory, or dropped at their feet where it is full. */
    public static void give(Player player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack);
    }

    /** Takes one of a stack a player used, but from one whose materials never run out, as in creative mode. */
    public static void takeOne(ItemStack stack, @Nullable Player player) {
        if (player == null || !hasInfiniteMaterials(player)) {
            stack.shrink(1);
        }
    }

    /** Whether a player's materials never run out, as in creative mode. */
    public static boolean hasInfiniteMaterials(Player player) {
        return player.getAbilities().instabuild;
    }

    /** Whether a block is within a player's reach, as the server takes it for a use: a block's breadth to spare. */
    public static boolean inReach(Player player, BlockPos pos) {
        //? if fabric {
        /*// Vanilla 1.20.1 accepts block uses within six blocks of the player's eyes.
        return player.getEyePosition().distanceToSqr(pos.getCenter()) <= 36.0;
        *///?} else
        return player.canReach(pos, 1.5);
    }

    /** The server a player plays on. */
    public static MinecraftServer server(ServerPlayer player) {
        return player.server;
    }

    /** Plays the sound of a block placed, as loud and as high as the block has it, to everyone near. */
    public static void playPlaced(Level level, BlockPos pos, BlockState state) {
        SoundType sound = state.getSoundType();
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
    }
}
