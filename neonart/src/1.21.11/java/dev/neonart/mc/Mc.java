package dev.neonart.mc;

import com.mojang.serialization.Codec;
import dev.neonart.NeonArt;
import dev.neonart.Platform;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
//? if <26.4
import com.mojang.brigadier.arguments.BoolArgumentType;
//? if >=26.4
/*import net.minecraft.commands.arguments.BooleanArgument;*/
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if >=26.3 {
/*import net.minecraft.util.Prediction;
*///?}
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
//? if <26.4
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;

/**
 * How Minecraft 1.21.11 to 26.x names things and sets them up, where versions differ: the one place shared code asks,
 * so it never branches on a version. Each version tree has its own.
 */
public final class Mc {
    private Mc() {
    }

    /** An id in Neon Art's namespace. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NeonArt.MOD_ID, path);
    }

    /**
     * A game rule of Neon Art's, on or off, registered through the platform as game rules are since 1.21.11, an entry
     * of the game's registry of them: what it is in a level.
     */
    public static Predicate<ServerLevel> booleanRule(Platform platform, String name, boolean fallback) {
        Supplier<GameRule<Boolean>> rule = platform.register(BuiltInRegistries.GAME_RULE, name,
            () -> new GameRule<>(GameRuleCategory.MISC, GameRuleType.BOOL,
                //? if >=26.4 {
                /*BooleanArgument.INSTANCE,
                *///?} else
                BoolArgumentType.bool(),
                GameRuleTypeVisitor::visitBoolean, Codec.BOOL, on -> on ? 1 : 0, fallback, FeatureFlagSet.of()));
        return level -> level.getGameRules().get(rule.get());
    }

    /** An item by its full name, as minecraft:glass_pane; air for a name the game doesn't know. */
    public static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(name));
    }

    /** A block by its full name, as minecraft:glass; air for a name the game doesn't know. */
    public static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(name));
    }

    /** A block's properties as its version needs them to register it by name: carrying its own id, since 1.21.2. */
    public static BlockBehaviour.Properties blockProperties(String name, BlockBehaviour.Properties properties) {
        return properties.setId(ResourceKey.create(Registries.BLOCK, id(name)));
    }

    /** An item's properties as its version needs them to register it by name: carrying its own id, since 1.21.2. */
    public static Item.Properties itemProperties(String name, Item.Properties properties) {
        return properties.setId(ResourceKey.create(Registries.ITEM, id(name)));
    }

    /** A use that worked, swinging the hand, on either side alike since 1.21.2. */
    public static InteractionResult success(Level level) {
        return InteractionResult.SUCCESS;
    }

    /** Says something to a player over their hotbar: a message of its own from 26.1. */
    public static void tell(Player player, Component message) {
        //? if >=26.1 {
        /*player.sendOverlayMessage(message);
        *///?} else
        player.displayClientMessage(message, true);
    }

    /**
     * Gives a player an item on the server: into their inventory, or dropped at their feet where it is full, the drop
     * unpredicted by the client from 26.3.
     */
    public static void give(Player player, ItemStack stack) {
        //? if >=26.3 {
        /*player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        *///?} else
        player.getInventory().placeItemBackInInventory(stack);
    }

    /** Takes one of a stack a player used, but from one whose materials never run out, as in creative mode. */
    public static void takeOne(ItemStack stack, @Nullable Player player) {
        stack.consume(1, player);
    }

    /** Whether a player's materials never run out, as in creative mode. */
    public static boolean hasInfiniteMaterials(Player player) {
        return player.hasInfiniteMaterials();
    }

    /** Whether a block is within a player's reach, as the server takes it for a use: a block's breadth to spare. */
    public static boolean inReach(Player player, BlockPos pos) {
        return player.isWithinBlockInteractionRange(pos, 1.0);
    }

    /** The server a player plays on. */
    public static MinecraftServer server(ServerPlayer player) {
        return player.level().getServer();
    }

    /**
     * Plays the sound of a block placed, as loud and as high as the block has it, to everyone near: its sounds are a
     * set in a registry from 26.4.
     */
    public static void playPlaced(Level level, BlockPos pos, BlockState state) {
        //? if >=26.4 {
        /*var sounds = state.getSounds(level);
        sounds.placeSound().ifPresent(sound ->
            level.playSound(null, pos, sound, SoundSource.BLOCKS, sounds.volume(), sounds.pitch()));
        *///?} else {
        SoundType sound = state.getSoundType();
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
        //?}
    }
}
