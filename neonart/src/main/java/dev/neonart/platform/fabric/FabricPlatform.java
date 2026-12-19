package dev.neonart.platform.fabric;

import dev.neonart.NeonArt;
import dev.neonart.Platform;
import dev.neonart.mc.Mc;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
//? if <1.21.11 {
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
//?}
//? if >=1.21.1
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//? if >=26.1 {
/*import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
*///?} else
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if <1.21.11
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Neon Art's platform on Fabric, which registers at once, as the mod starts, and lists items in the game's creative
 * menu tabs through Fabric API's event for a tab's items (its item group API up to 1.21.11, its creative tab API, named
 * as the game names tabs, from 26.1).
 */
public final class FabricPlatform implements Platform {
    /** The phase Neon Art hears Fabric's events in when it should hear them after every other listener. */
    private static final ResourceLocation AFTER_OTHERS = Mc.id("after_others");
    /** The platform on Fabric. */
    FabricPlatform() {
    }

    @Override
    public String name() {
        return "Fabric";
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return versionOf(modId);
    }

    /** The version of a mod loaded, by its id, as Fabric's metadata gives it: for both halves of the mod. */
    public static Optional<String> versionOf(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString());
    }

    @Override
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
        Supplier<BlockBehaviour.Properties> properties) {
        T block = factory.apply(Mc.blockProperties(name, properties.get()));
        Registry.register(BuiltInRegistries.BLOCK, Mc.id(name), block);
        return () -> block;
    }

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
        T item = factory.apply(Mc.itemProperties(name, new Item.Properties()));
        Registry.register(BuiltInRegistries.ITEM, Mc.id(name), item);
        return () -> item;
    }

    /**
     * Registers a block entity type through Fabric API's builder: on Fabric, vanilla's constructor, or the factory type
     * it takes, is closed to mods.
     */
    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
        BiFunction<BlockPos, BlockState, T> factory, List<? extends Supplier<? extends Block>> blocks) {
        Block[] valid = blocks.stream().map(Supplier::get).toArray(Block[]::new);
        BlockEntityType<T> type = FabricBlockEntityTypeBuilder.<T>create(factory::apply, valid).build();
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Mc.id(name), type);
        return () -> type;
    }

    @Override
    public <T, V extends T> Supplier<V> register(Registry<T> registry, String name, Supplier<V> factory) {
        V made = Registry.register(registry, Mc.id(name), factory.get());
        return () -> made;
    }

    /** Into the Redstone tab after the redstone lamp, as Fabric API fills the tab. */
    @Override
    public void list(Supplier<ItemStack> stack) {
        //? if >=26.1 {
        /*CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS)
            .register(output -> output.insertAfter(Items.REDSTONE_LAMP, stack.get()));
        *///?} else {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.REDSTONE_BLOCKS)
            .register(entries -> entries.addAfter(Items.REDSTONE_LAMP, stack.get()));
        //?}
    }

    @Override
    public boolean mayBreak(Level level, Player player, BlockPos pos, BlockState state) {
        return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state,
            level.getBlockEntity(pos));
    }

    /**
     * Registers a game rule, as the game's registry of them takes it from 1.21.11, and as Fabric API's game rule
     * registry does before, whose rules are named in full.
     */
    @Override
    public Predicate<ServerLevel> booleanRule(String name, boolean fallback) {
        //? if >=1.21.11 {
        /*return Mc.booleanRule(this, name, fallback);
        *///?} else {
        GameRules.Key<GameRules.BooleanValue> rule = GameRuleRegistry.register(NeonArt.MOD_ID + ":" + name,
            GameRules.Category.MISC, GameRuleFactory.createBooleanRule(fallback));
        return level -> level.getGameRules().getBoolean(rule);
        //?}
    }

    @Override
    public void everyTick(Consumer<MinecraftServer> each) {
        ServerTickEvents.END_SERVER_TICK.register(each::accept);
    }

    /**
     * Hears a break last, in a phase after Fabric's default one, which every other listener's callback runs in unless
     * it asks otherwise: Fabric stops at the first callback saying no, so a check asking the loader again of another
     * block (as a sign's cell asks of its anchor) goes out only for a break everything else let through.
     */
    @Override
    public void beforeBreaking(BreakCheck check) {
        PlayerBlockBreakEvents.BEFORE.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_OTHERS);
        PlayerBlockBreakEvents.BEFORE.register(AFTER_OTHERS, (level, player, pos, state, entity) ->
            check.allowed(level, player, pos, state));
    }

    /**
     * Handle edits on the server thread. On 1.20.1 the receiver runs on the network thread, so it must decode
     * the payload before returning and schedule the edit itself.
     */
    @Override
    public <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
        //? if <1.21.1 {
        /*FabricPackets.register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type.id(), (server, player, connection, buffer, reply) -> {
            T payload = FabricPackets.read(type, buffer);
            server.execute(() -> {
                // A respawn replaces the player on the same connection while an edit may still be queued.
                if (connection.isAcceptingMessages() && connection.player == player) {
                    handler.accept(payload, player);
                }
            });
        });
        *///?} else {
        //? if >=26.1 {
        /*PayloadTypeRegistry.serverboundPlay().register(type, codec);
        *///?} else
        PayloadTypeRegistry.playC2S().register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type,
            (payload, context) -> handler.accept(payload, context.player()));
        //?}
    }

    /**
     * Registers a packet the server sends players' clients, as Fabric's networking reads it; the client half registers
     * what the client does with it. Fabric names its registry for that direction clientbound from 26.1.
     */
    @Override
    public <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        //? if <1.21.1 {
        /*FabricPackets.register(type, codec);
        *///?} else if >=26.1 {
        /*PayloadTypeRegistry.clientboundPlay().register(type, codec);
        *///?} else
        PayloadTypeRegistry.playS2C().register(type, codec);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        //? if <1.21.1 {
        /*ServerPlayNetworking.send(player, payload.type().id(), FabricPackets.write(payload));
        *///?} else
        ServerPlayNetworking.send(player, payload);
    }
}
