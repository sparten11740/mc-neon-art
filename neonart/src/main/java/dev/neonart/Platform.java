package dev.neonart;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What Neon Art asks of the loader it runs on: registering its blocks, block entities, items and what else it adds to
 * the game's registries under its id, and listing items in its own creative menu tab. Each loader's half of the mod (in
 * {@code dev.neonart.platform}) is one and hands itself to {@link NeonArt#init} as the loader starts the mod, so
 * nothing else in the mod names a loader. Registration may come later than asked, as NeoForge registers when the game
 * is ready, so each answer is a supplier of what is registered.
 */
public interface Platform {
    /** The loader's name, as players know it. */
    String name();

    /** The version of a mod loaded, by its id, as its metadata gives it; none where it is not loaded. */
    Optional<String> modVersion(String modId);

    /** Registers a block by its name, made from fresh properties when the game registers blocks. */
    <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
        Supplier<BlockBehaviour.Properties> properties);

    /** Registers an item by its name, made from fresh properties when the game registers items. */
    <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory);

    /**
     * Registers a block entity type by its name, for the blocks given, its block entities made by the factory from
     * their position and block state, when the game registers them.
     */
    <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
        BiFunction<BlockPos, BlockState, T> factory, List<? extends Supplier<? extends Block>> blocks);

    /** Registers something by its name in another of the game's registries (a data component), made when it fills. */
    <T, V extends T> Supplier<V> register(Registry<T> registry, String name, Supplier<V> factory);

    /**
     * Lists an item stack in Neon Art's own creative menu tab, after those listed before it; the first listed is the
     * tab's icon. Made as the tab is shown, once everything is registered.
     */
    void list(Supplier<ItemStack> stack);

    /**
     * Whether the loader, and the mods hearing it (claims, protections), let a player break a block, asked as the
     * loader asks before a player breaks one; nothing is broken.
     */
    boolean mayBreak(Level level, Player player, BlockPos pos, BlockState state);

    /**
     * Registers a packet of Neon Art's own that a player's client sends the server, read by its codec, with what the
     * server does on receiving it from the player, on the server thread.
     */
    <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler);

    /**
     * Registers a packet of Neon Art's own that the server sends a player's client, read by its codec; what the client
     * does on receiving it, {@link dev.neonart.client.ClientPlatform#receive} says, on a client only.
     */
    <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec);

    /** Sends a player's client one of Neon Art's own packets, registered through {@link #clientbound}. */
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /**
     * Registers a game rule of Neon Art's, on or off, by its name in Neon Art's namespace (as `/gamerule
     * neonart:free_signs`), off or on by default: what it is in a level, asked on the server.
     */
    Predicate<ServerLevel> booleanRule(String name, boolean fallback);

    /** Runs something as each of the server's ticks ends. */
    void everyTick(Consumer<MinecraftServer> each);

    /** Hears a player about to break a block, on the server, before it breaks: a check saying no keeps the block. */
    void beforeBreaking(BreakCheck check);

    /** A check of a player about to break a block, as {@link #beforeBreaking} hears it. */
    @FunctionalInterface
    interface BreakCheck {
        /** Whether the player may break the block. */
        boolean allowed(Level level, Player player, BlockPos pos, BlockState state);
    }
}
