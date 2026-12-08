package dev.neonart.mc;

import dev.neonart.NeonArt;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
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

    /** A use that worked, swinging the hand: on the client, where it is seen, and on the server, consumed. */
    public static InteractionResult success(Level level) {
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Says something to a player over their hotbar. */
    public static void tell(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    /** Whether a block is within a player's reach, as the server takes it for a use: a block's breadth to spare. */
    public static boolean inReach(Player player, BlockPos pos) {
        return player.canInteractWithBlock(pos, 1.0);
    }

    /** The server's tick count, which counts on while /tick freeze stops the levels'. */
    public static long serverTicks(ServerPlayer player) {
        return player.server.getTickCount();
    }
}
