package dev.neonart.mc;

import dev.neonart.NeonArt;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;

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

    /** A block's properties as its version needs them to register it by name: carrying its own id, since 1.21.2. */
    public static BlockBehaviour.Properties blockProperties(String name, BlockBehaviour.Properties properties) {
        return properties.setId(ResourceKey.create(Registries.BLOCK, id(name)));
    }

    /** An item's properties as its version needs them to register it by name: carrying its own id, since 1.21.2. */
    public static Item.Properties itemProperties(String name, Item.Properties properties) {
        return properties.setId(ResourceKey.create(Registries.ITEM, id(name)));
    }
}
