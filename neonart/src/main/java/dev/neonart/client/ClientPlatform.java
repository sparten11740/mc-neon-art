package dev.neonart.client;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
//? if >=1.21.9
/*import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;*/

/**
 * What Neon Art's client half asks of the loader it runs on, as {@link dev.neonart.Platform} is for the rest: which
 * mods are loaded beside it, where the game's settings are kept, giving the game how its block entities are drawn,
 * what its item models switch on and a resource pack to offer, running something every client tick, and sending and
 * receiving Neon Art's own packets. Each loader's client half (in {@code dev.neonart.platform}) is one and hands itself
 * to {@link NeonArtClient#init} on a client only.
 */
public interface ClientPlatform {
    /** The version of a mod loaded, by its id, as its metadata gives it; none where it is not loaded. */
    Optional<String> modVersion(String modId);

    /** The folder the loader keeps the game's settings in, {@code config/} as the loader has it. */
    Path configDir();

    /**
     * Draws a block entity type's block entities by the renderer a provider makes, once the game takes renderers: from
     * 1.21.9, as the renderer's own state taken from the block entity each frame.
     */
    //? if >=1.21.9 {
    /*<T extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(
        Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider);
    *///?} else {
    <T extends BlockEntity> void blockEntityRenderer(Supplier<BlockEntityType<T>> type,
        BlockEntityRendererProvider<T> provider);
    //?}

    /**
     * Gives an item's models a property to switch on, by name in Neon Art's space: 1 for the stacks a test holds, 0 for
     * the rest. Before 1.21.4 only, as from then an item's model reads its components itself.
     */
    //? if <1.21.4
    void itemSwitch(Supplier<? extends Item> item, String name, Predicate<ItemStack> on);

    /**
     * Draws the outline a source gives in place of the game's outline of the block the player aims at, each frame it
     * gives one, as the loader's hook for the outline lets it; the game's own where it gives none.
     */
    void replaceBlockOutline(Supplier<Optional<BlockOutline>> source);

    /**
     * Offers a resource pack the jar holds under {@code resourcepacks/} by its name, titled so among the game's packs
     * and off until the player picks it.
     */
    void resourcePack(String name, Component title);

    /**
     * Draws something each frame once the whole level is drawn, a shader pack's picture finished: given the level's
     * view, which turns what lies along the world's axes from the camera as the camera is, and the camera's place.
     */
    void afterLevel(BiConsumer<Matrix4fc, Vec3> drawing);

    /** Runs something at the end of every client tick, on the client's main thread, in a world or not. */
    void everyTick(Runnable each);

    /** Sends the server one of Neon Art's own packets, registered through {@link dev.neonart.Platform#serverbound}. */
    void sendToServer(CustomPacketPayload payload);

    /**
     * What the client does on receiving one of Neon Art's own packets from the server, registered through {@link
     * dev.neonart.Platform#clientbound}: handled on the client's main thread. Asked as the client starts.
     */
    <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler);
}
