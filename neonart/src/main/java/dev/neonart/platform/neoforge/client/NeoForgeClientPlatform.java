package dev.neonart.platform.neoforge.client;

import dev.neonart.client.BlockOutline;
import dev.neonart.client.ClientPlatform;
import dev.neonart.mc.Mc;
import dev.neonart.platform.forgelike.ClientReceivers;
import dev.neonart.platform.neoforge.NeoForgePlatform;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.joml.Matrix4fc;
//? if >=26.4 {
/*import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?} else
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
//? if >=1.21.11 {
/*import net.neoforged.neoforge.client.network.ClientPacketDistributor;
*///?} else
import net.neoforged.neoforge.network.PacketDistributor;
//? if >=26.2 {
/*import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.neoforged.neoforge.client.CustomBlockOutlineRenderer;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.neoforged.neoforge.client.CustomBlockOutlineRenderer;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
*///?} else {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
//?}
//? if >=1.21.9
/*import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;*/
//? if <1.21.4 {
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
//?}

/** Neon Art's client half on NeoForge: renderers handed over as the mod bus gathers them, from 26.4 a registry. */
public final class NeoForgeClientPlatform implements ClientPlatform {
    //? if >=26.4 {
    /*private final List<Consumer<RegisterEvent>> renderers = new ArrayList<>();
    *///?} else
    private final List<Consumer<EntityRenderersEvent.RegisterRenderers>> renderers = new ArrayList<>();
    private final IEventBus modBus;
    // The item models' switches to give once the client sets up (before 1.21.4).
    private final List<Runnable> switches = new ArrayList<>();

    public NeoForgeClientPlatform(IEventBus modBus) {
        this.modBus = modBus;
        modBus.addListener(this::registerRenderers);
        //? if <1.21.4
        modBus.addListener(this::setUp);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return NeoForgePlatform.versionOf(modId);
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    //? if >=1.21.9 {
    /*@Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(
        Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
        //? if >=26.4 {
        /^renderers.add(event -> event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, registry ->
            registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type.get()), provider)));
        ^///?} else
        renderers.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
    }
    *///?} else {
    @Override
    public <T extends BlockEntity> void blockEntityRenderer(Supplier<BlockEntityType<T>> type,
        BlockEntityRendererProvider<T> provider) {
        renderers.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
    }
    //?}

    //? if >=26.4 {
    /*private void registerRenderers(RegisterEvent event) {
    *///?} else
    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        renderers.forEach(renderer -> renderer.accept(event));
    }

    //? if <1.21.4 {
    @Override
    public void itemSwitch(Supplier<? extends Item> item, String name, Predicate<ItemStack> on) {
        switches.add(() -> ItemProperties.register(item.get(), Mc.id(name),
            (stack, level, entity, seed) -> on.test(stack) ? 1 : 0));
    }

    // Gives the item models their switches once the client sets up, the items registered by then, on its main thread.
    private void setUp(FMLClientSetupEvent event) {
        event.enqueueWork(() -> switches.forEach(Runnable::run));
    }
    //?}

    @Override
    public void resourcePack(String name, Component title) {
        modBus.addListener((AddPackFindersEvent event) -> event.addPackFinders(Mc.id("resourcepacks/" + name),
            PackType.CLIENT_RESOURCES, title, PackSource.BUILT_IN, false, Pack.Position.TOP));
    }

    /**
     * On NeoForge's game bus: as the outline is taken from the world from 1.21.11, by a renderer of the frame's own in
     * place of the game's; on 1.21.1, as the game would draw the highlight, which is then left out.
     */
    @Override
    public void replaceBlockOutline(Supplier<Optional<BlockOutline>> source) {
        //? if >=1.21.11 {
        /*NeoForge.EVENT_BUS.addListener((ExtractBlockOutlineRenderStateEvent event) -> source.get()
            .ifPresent(outline -> event.addCustomRenderer(renderer(outline))));
        *///?} else
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block event) -> highlighted(event, source));
    }

    //? if >=26.2 {
    /*// A renderer handing an outline to the frame as geometry, the game's left out.
    private static CustomBlockOutlineRenderer renderer(BlockOutline outline) {
        return (state, collector, poseStack, level) -> {
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(),
                (pose, lines) -> outline.draw(pose, lines, level.cameraRenderState.pos));
            return true;
        };
    }
    *///?} else if >=1.21.11 {
    /*// A renderer drawing an outline in the first of the two passes it is asked in, before see-through blocks, which
    // would hide the lines behind them.
    private static CustomBlockOutlineRenderer renderer(BlockOutline outline) {
        return (state, buffers, poseStack, translucent, level) -> drawn(outline, !translucent, poseStack, buffers,
            level.cameraRenderState.pos);
    }

    // Draws an outline into a frame's buffers in its pass; the game's left out in both.
    private static boolean drawn(BlockOutline outline, boolean inItsPass, PoseStack poseStack,
        MultiBufferSource buffers, Vec3 camera) {
        if (inItsPass) {
            outline.draw(poseStack.last(), buffers.getBuffer(RenderTypes.lines()), camera);
        }
        return true;
    }
    *///?} else {
    // Draws the outline a source gives, if any, in place of the game's highlight of the block aimed at.
    private static void highlighted(RenderHighlightEvent.Block event, Supplier<Optional<BlockOutline>> source) {
        Optional<BlockOutline> outline = source.get();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        Vec3 camera = event.getCamera().getPosition();
        outline.ifPresent(drawn -> drawn.draw(poseStack.last(), buffers.getBuffer(RenderType.lines()), camera));
        event.setCanceled(outline.isPresent());
    }
    //?}

    @Override
    public void afterLevel(BiConsumer<Matrix4fc, Vec3> drawing) {
        //? if >=1.21.11 {
        /*NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterLevel event) -> drawing.accept(
            event.getModelViewMatrix(), event.getLevelRenderState().cameraRenderState.pos));
        *///?} else {
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                drawing.accept(event.getModelViewMatrix(), event.getCamera().getPosition());
            }
        });
        //?}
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

    /** Handed to the packet's registration, made on both sides as the mod starts ({@link ClientReceivers}). */
    @Override
    public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        ClientReceivers.on(type, handler);
    }
}
