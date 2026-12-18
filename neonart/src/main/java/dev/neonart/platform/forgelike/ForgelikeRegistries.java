package dev.neonart.platform.forgelike;

import dev.neonart.NeonArt;
import dev.neonart.mc.Mc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
//? if neoforge {
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
//?} else {
/*import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
*///?}

/**
 * What Neon Art registers on NeoForge and on Forge, which do it alike: through deferred registers the mod's event bus
 * fills when the game is ready. Only their package names differ, which the imports switch between.
 */
public final class ForgelikeRegistries {
    private final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, NeonArt.MOD_ID);
    private final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, NeonArt.MOD_ID);
    private final DeferredRegister<BlockEntityType<?>> blockEntities =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NeonArt.MOD_ID);
    /** The mod's event bus, and the deferred registers for the game's other registries, made as each is first asked. */
    private final IEventBus modBus;
    private final Map<ResourceKey<?>, DeferredRegister<?>> others = new HashMap<>();

    /** The registries, filled through the mod's event bus. */
    public ForgelikeRegistries(IEventBus modBus) {
        this.modBus = modBus;
        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);
    }

    /** {@link dev.neonart.Platform#block}. */
    public <T extends Block> Supplier<T> block(String name, Function<BlockBehaviour.Properties, T> factory,
        Supplier<BlockBehaviour.Properties> properties) {
        return blocks.register(name, () -> factory.apply(Mc.blockProperties(name, properties.get())));
    }

    /** {@link dev.neonart.Platform#item}. */
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
        return items.register(name, () -> factory.apply(Mc.itemProperties(name, new Item.Properties())));
    }

    /** {@link dev.neonart.Platform#blockEntity}, through vanilla's constructor, which both loaders open to mods. */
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

    /** {@link dev.neonart.Platform#register}. */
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
}
