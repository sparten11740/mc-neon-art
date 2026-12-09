package dev.neonart.platform.neoforge;

import dev.neonart.NeonArt;
import dev.neonart.Platform;
import dev.neonart.mc.Mc;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
//? if >=26.1
/*import net.neoforged.neoforge.event.level.block.BreakBlockEvent;*/
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Neon Art's platform on NeoForge, which registers through deferred registers the mod's event bus fills when the game
 * is ready, and lists items in the game's creative menu tabs as the mod's event bus fills each.
 */
public final class NeoForgePlatform implements Platform {
    private final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, NeonArt.MOD_ID);
    private final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, NeonArt.MOD_ID);
    private final DeferredRegister<BlockEntityType<?>> blockEntities =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NeonArt.MOD_ID);
    /** The mod's event bus, and the deferred registers for the game's other registries, made as each is first asked. */
    private final IEventBus modBus;
    private final Map<ResourceKey<?>, DeferredRegister<?>> others = new HashMap<>();
    /** Neon Art's packets, both ways, each registered as the mod's event bus asks for its payloads. */
    private final List<Consumer<PayloadRegistrar>> packets = new ArrayList<>();
    /** Whether the mod's event bus has asked for the payloads, after which one asked for would never be registered. */
    private boolean payloadsRegistered;
    /**
     * What the client does with each packet the server sends it, as the client half gives it ({@link #onClient}): on
     * NeoForge a packet's handler is registered with the packet, where the client half's is not yet known.
     */
    private static final Map<CustomPacketPayload.Type<?>, Consumer<?>> CLIENT_HANDLERS = new ConcurrentHashMap<>();

    /** The platform, registering through the mod's event bus. */
    NeoForgePlatform(IEventBus modBus) {
        this.modBus = modBus;
        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, this::registerPayloads);
    }

    /** Registers every packet asked for, under Neon Art's protocol version. */
    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NeonArt.PROTOCOL);
        packets.forEach(packet -> packet.accept(registrar));
        payloadsRegistered = true;
    }

    /**
     * Registers a packet players' clients send, handled on the server thread, as NeoForge does by default; refused once
     * NeoForge has asked for the payloads, as Fabric would take it then but NeoForge never would.
     */
    @Override
    public <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
        asked(type, registrar -> registrar.playToServer(type, codec,
            (payload, context) -> received(payload, context.player(), handler)));
    }

    /**
     * Registers a packet the server sends players' clients, handled on the client's main thread, as NeoForge does by
     * default, by what the client half gave for it; refused once NeoForge has asked for the payloads.
     */
    @Override
    public <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        asked(type, registrar -> registrar.playToClient(type, codec, (payload, context) -> onClient(payload)));
    }

    // A packet's registration kept for the payloads event; refused once it has passed, as it would never be made.
    private void asked(CustomPacketPayload.Type<?> type, Consumer<PayloadRegistrar> registration) {
        if (payloadsRegistered) {
            throw new IllegalStateException("Neon Art's packet " + type.id() + " was asked for after NeoForge "
                + "registered the payloads; register packets as the mod starts");
        }
        packets.add(registration);
    }

    /** What the client does with a packet the server sends, given by the client half as the client starts. */
    public static <T extends CustomPacketPayload> void onClient(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        CLIENT_HANDLERS.put(type, handler);
    }

    // A packet from the server, handed to what the client half gave for its type, if it gave anything.
    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> void onClient(T payload) {
        Consumer<T> handler = (Consumer<T>) CLIENT_HANDLERS.get(payload.type());
        if (handler != null) {
            handler.accept(payload);
        }
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    /** A packet received from a client: handled where it came from a player on the server, as a client's always do. */
    private static <T> void received(T payload, Player player, BiConsumer<T, ServerPlayer> handler) {
        if (player instanceof ServerPlayer serverPlayer) {
            handler.accept(payload, serverPlayer);
        }
    }

    @Override
    public String name() {
        return "NeoForge";
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return versionOf(modId);
    }

    /** The version of a mod loaded, by its id, as NeoForge's mod list gives it: for both halves of the mod. */
    public static Optional<String> versionOf(String modId) {
        return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getVersion().toString());
    }

    @Override
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
        Supplier<BlockBehaviour.Properties> properties) {
        return blocks.register(name, () -> factory.apply(Mc.blockProperties(name, properties.get())));
    }

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
        return items.register(name, () -> factory.apply(Mc.itemProperties(name, new Item.Properties())));
    }

    /** Registers a block entity type through vanilla's constructor, which NeoForge opens to mods. */
    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
        BiFunction<BlockPos, BlockState, T> factory, List<? extends Supplier<? extends Block>> blocks) {
        //? if >=1.21.2 {
        /*return blockEntities.register(name, () -> new BlockEntityType<>(factory::apply, validFor(blocks)));
        *///?} else
        return blockEntities.register(name, () -> new BlockEntityType<>(factory::apply, validFor(blocks), null));
    }

    /** The blocks a block entity type is for, as the game's constructor takes them, once they are registered. */
    private static Set<Block> validFor(List<? extends Supplier<? extends Block>> blocks) {
        return blocks.stream().<Block>map(Supplier::get).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public <T, V extends T> Supplier<V> register(Registry<T> registry, String name, Supplier<V> factory) {
        @SuppressWarnings("unchecked")
        DeferredRegister<T> register = (DeferredRegister<T>) others.computeIfAbsent(registry.key(),
            key -> registerOn(registry));
        return register.register(name, factory);
    }

    /** A deferred register for a registry, filled through the mod's event bus. */
    private <T> DeferredRegister<T> registerOn(Registry<T> registry) {
        DeferredRegister<T> register = DeferredRegister.create(registry.key(), NeonArt.MOD_ID);
        register.register(modBus);
        return register;
    }

    /** Into the Redstone tab after the redstone lamp, as the mod's event bus fills the tab. */
    @Override
    public void list(Supplier<ItemStack> stack) {
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> listed(event, stack));
    }

    // Lists a stack in the tab being filled, where it is the Redstone tab.
    private static void listed(BuildCreativeModeTabContentsEvent event, Supplier<ItemStack> stack) {
        if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.insertAfter(new ItemStack(Items.REDSTONE_LAMP), stack.get(),
                CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    /** Posts NeoForge's break event for the block, as it does before a player breaks one, and says if it went ahead. */
    @Override
    public boolean mayBreak(Level level, Player player, BlockPos pos, BlockState state) {
        //? if >=26.1 {
        /*return !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled();
        *///?} else
        return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
    }

    /**
     * Registers a game rule, as the game's registry of them takes it from 1.21.11, and before as the game's own table
     * of rules does, which NeoForge opens to mods, its rules named in full.
     */
    @Override
    public Predicate<ServerLevel> booleanRule(String name, boolean fallback) {
        //? if >=1.21.11 {
        /*return Mc.booleanRule(this, name, fallback);
        *///?} else {
        GameRules.Key<GameRules.BooleanValue> rule = GameRules.register(NeonArt.MOD_ID + ":" + name,
            GameRules.Category.MISC, GameRules.BooleanValue.create(fallback));
        return level -> level.getGameRules().getBoolean(rule);
        //?}
    }

    @Override
    public void everyTick(Consumer<MinecraftServer> each) {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> each.accept(event.getServer()));
    }

    /**
     * Hears a break last, at the lowest priority, and not once another listener called it off: a check asking the
     * loader again of another block (as a sign's cell asks of its anchor) then goes out only for a break everything
     * else let through, so mods hearing that second question never take it for a break that did not happen.
     */
    @Override
    public void beforeBreaking(BreakCheck check) {
        //? if >=26.1 {
        /*NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,
            (BreakBlockEvent event) -> heard(check, event, event.getPlayer()));
        *///?} else {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,
            (BlockEvent.BreakEvent event) -> heard(check, event, event.getPlayer()));
        //?}
    }

    /** A break heard: called off where the check says no. */
    private static <E extends BlockEvent & ICancellableEvent> void heard(BreakCheck check, E event, Player player) {
        boolean allowed = !(event.getLevel() instanceof Level level)
            || check.allowed(level, player, event.getPos(), event.getState());
        if (!allowed) {
            event.setCanceled(true);
        }
    }
}
