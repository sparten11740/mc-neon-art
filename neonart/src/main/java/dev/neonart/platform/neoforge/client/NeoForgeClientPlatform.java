package dev.neonart.platform.neoforge.client;

import dev.neonart.client.ClientPlatform;
import dev.neonart.platform.neoforge.NeoForgePlatform;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
//? if >=1.21.11 {
/*import net.neoforged.neoforge.client.network.ClientPacketDistributor;
*///?} else
import net.neoforged.neoforge.network.PacketDistributor;
//? if >=1.21.9
/*import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;*/

/** Neon Art's client half on NeoForge: renderers handed over as the mod bus gathers them. */
public final class NeoForgeClientPlatform implements ClientPlatform {
    private final List<Consumer<EntityRenderersEvent.RegisterRenderers>> renderers = new ArrayList<>();

    public NeoForgeClientPlatform(IEventBus modBus) {
        modBus.addListener(this::registerRenderers);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getVersion().toString());
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    //? if >=1.21.9 {
    /*@Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(
        Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
        renderers.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
    }
    *///?} else {
    @Override
    public <T extends BlockEntity> void blockEntityRenderer(Supplier<BlockEntityType<T>> type,
        BlockEntityRendererProvider<T> provider) {
        renderers.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
    }
    //?}

    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        renderers.forEach(renderer -> renderer.accept(event));
    }

    /** On NeoForge's game bus, as each client tick ends. */
    @Override
    public void everyTick(Runnable each) {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> each.run());
    }

    /** Sends the server a packet, through NeoForge's client half from 1.21.11. */
    @Override
    public void sendToServer(CustomPacketPayload payload) {
        //? if >=1.21.11 {
        /*ClientPacketDistributor.sendToServer(payload);
        *///?} else
        PacketDistributor.sendToServer(payload);
    }

    /** Handed to the packet's registration, made on both sides as the mod starts ({@link NeoForgePlatform}). */
    @Override
    public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        NeoForgePlatform.onClient(type, handler);
    }
}
