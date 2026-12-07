package dev.neonart.mc;

import dev.neonart.NeonArt;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * How Minecraft 1.21.1 names things and sets them up, where versions differ: the one place shared code asks, so it
 * never branches on a version. Each version tree has its own.
 */
public final class Mc {
    private Mc() {
    }

    /** An id in Neon Art's namespace. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NeonArt.MOD_ID, path);
    }

    /** A block's properties as its version needs them to register it by name: as they are, before 1.21.2. */
    public static BlockBehaviour.Properties blockProperties(String name, BlockBehaviour.Properties properties) {
        return properties;
    }

    /** An item's properties as its version needs them to register it by name: as they are, before 1.21.2. */
    public static Item.Properties itemProperties(String name, Item.Properties properties) {
        return properties;
    }
}
