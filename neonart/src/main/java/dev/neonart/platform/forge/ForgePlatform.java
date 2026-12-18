package dev.neonart.platform.forge;

import dev.neonart.NeonArt;
import dev.neonart.Platform;
import dev.neonart.platform.forgelike.ForgelikeRegistries;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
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
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Neon Art's platform on Forge 1.20.1, registering and hearing as on NeoForge, its packets its own channel's. */
public final class ForgePlatform implements Platform {
    /** The mod's event bus, and what it registers. */
    private final IEventBus modBus;
    private final ForgelikeRegistries registries;

    /** The platform, registering through the mod's event bus. */
    ForgePlatform(IEventBus modBus) {
        this.modBus = modBus;
        registries = new ForgelikeRegistries(modBus);
    }

    @Override
    public String name() {
        return "Forge";
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return versionOf(modId);
    }

    /** The version of a mod loaded, by its id, as Forge's mod list gives it: for both halves of the mod. */
    public static Optional<String> versionOf(String modId) {
        return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getVersion().toString());
    }

    @Override
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
        Supplier<BlockBehaviour.Properties> properties) {
        return registries.block(name, factory, properties);
    }

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
        return registries.item(name, factory);
    }

    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> blockEntity(String name,
        BiFunction<BlockPos, BlockState, T> factory, List<? extends Supplier<? extends Block>> blocks) {
        return registries.blockEntity(name, factory, blocks);
    }

    @Override
    public <T, V extends T> Supplier<V> register(Registry<T> registry, String name, Supplier<V> factory) {
        return registries.register(registry, name, factory);
    }

    /** Into the Redstone tab after the redstone lamp, as the mod's event bus fills the tab. */
    @Override
    public void list(Supplier<ItemStack> stack) {
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> listed(event, stack));
    }

    // Lists a stack in the tab being filled, where it is the Redstone tab.
    private static void listed(BuildCreativeModeTabContentsEvent event, Supplier<ItemStack> stack) {
        if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.getEntries().putAfter(new ItemStack(Items.REDSTONE_LAMP), stack.get(),
                CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    /** Posts Forge's break event for the block, as it does before a player breaks one, and says if it went ahead. */
    @Override
    public boolean mayBreak(Level level, Player player, BlockPos pos, BlockState state) {
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player));
    }

    @Override
    public <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<T, ServerPlayer> handler) {
        ForgePackets.serverbound(type, codec, handler);
    }

    @Override
    public <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        ForgePackets.clientbound(type, codec);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ForgePackets.sendToPlayer(player, payload);
    }

    /**
     * Registers a game rule in the game's own table of rules, which Forge opens to mods, its rules named in full: once
     * the mods are made, one after another, as they are made side by side and the table takes one at a time.
     */
    @Override
    public Predicate<ServerLevel> booleanRule(String name, boolean fallback) {
        AtomicReference<GameRules.Key<GameRules.BooleanValue>> rule = new AtomicReference<>();
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> rule.set(GameRules.register(
            NeonArt.MOD_ID + ":" + name, GameRules.Category.MISC, GameRules.BooleanValue.create(fallback)))));
        return level -> level.getGameRules().getBoolean(rule.get());
    }

    @Override
    public void everyTick(Consumer<MinecraftServer> each) {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> ended(event, each));
    }

    // A server's tick begun or ended: run as it ends.
    private static void ended(TickEvent.ServerTickEvent event, Consumer<MinecraftServer> each) {
        if (event.phase == TickEvent.Phase.END) {
            each.accept(event.getServer());
        }
    }

    /**
     * Hears a break last, at the lowest priority, and not once another listener called it off: a check asking the
     * loader again of another block (as a sign's cell asks of its anchor) then goes out only for a break everything
     * else let through, so mods hearing that second question never take it for a break that did not happen.
     */
    @Override
    public void beforeBreaking(BreakCheck check) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) ->
            heard(check, event));
    }

    // A break heard: called off where the check says no.
    private static void heard(BreakCheck check, BlockEvent.BreakEvent event) {
        boolean allowed = !(event.getLevel() instanceof Level level)
            || check.allowed(level, event.getPlayer(), event.getPos(), event.getState());
        if (!allowed) {
            event.setCanceled(true);
        }
    }
}
