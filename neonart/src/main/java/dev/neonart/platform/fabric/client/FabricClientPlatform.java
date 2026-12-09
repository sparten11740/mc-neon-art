package dev.neonart.platform.fabric.client;

import dev.neonart.client.BlockOutline;
import dev.neonart.client.ClientPlatform;
import dev.neonart.mc.Mc;
import dev.neonart.platform.fabric.FabricPlatform;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
//? if >=26.2 {
/*import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else if >=26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else {
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//?}
//? if >=1.21.9
/*import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;*/
//? if <1.21.4
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;

/** Neon Art's client half on Fabric: renderers through Fabric API's registry. */
public final class FabricClientPlatform implements ClientPlatform {
    @Override
    public Optional<String> modVersion(String modId) {
        return FabricPlatform.versionOf(modId);
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    //? if >=1.21.9 {
    /*@Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(
        Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> provider) {
        BlockEntityRendererRegistry.register(type.get(), provider);
    }
    *///?} else {
    @Override
    public <T extends BlockEntity> void blockEntityRenderer(Supplier<BlockEntityType<T>> type,
        BlockEntityRendererProvider<T> provider) {
        BlockEntityRendererRegistry.register(type.get(), provider);
    }
    //?}

    //? if <1.21.4 {
    @Override
    public void itemSwitch(Supplier<? extends Item> item, String name, Predicate<ItemStack> on) {
        FabricModelPredicateProviderRegistry.register(item.get(), Mc.id(name),
            (stack, level, entity, seed) -> on.test(stack) ? 1 : 0);
    }
    //?}

    /**
     * Before the game draws its block outline, through Fabric API's event, which leaves the game's out where it is
     * told so: drawn into the frame's buffers, or from 26.2 handed to the frame as geometry of its own.
     */
    @Override
    public void replaceBlockOutline(Supplier<Optional<BlockOutline>> source) {
        //? if >=26.2 {
        /*LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> submitted(source, context));
        *///?} else if >=26.1 {
        /*LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> drawn(source, context.poseStack(),
            context.bufferSource(), context.levelState().cameraRenderState.pos));
        *///?} else if >=1.21.11 {
        /*WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> drawn(source, context.matrices(),
            context.consumers(), context.worldState().cameraRenderState.pos));
        *///?} else {
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hit) -> drawn(source, context.matrixStack(),
            context.consumers(), context.camera().getPosition()));
        //?}
    }

    //? if >=26.2 {
    /*// Hands the outline a source gives, if any, to the frame as geometry; whether the game should draw its own.
    private static boolean submitted(Supplier<Optional<BlockOutline>> source, LevelRenderContext context) {
        Optional<BlockOutline> outline = source.get();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        outline.ifPresent(drawn -> context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
            RenderTypes.lines(), (pose, lines) -> drawn.draw(pose, lines, camera)));
        return outline.isEmpty();
    }
    *///?} else {
    // Draws the outline a source gives, if any, into the frame's buffers; whether the game should draw its own.
    private static boolean drawn(Supplier<Optional<BlockOutline>> source, PoseStack poseStack,
        MultiBufferSource buffers, Vec3 camera) {
        Optional<BlockOutline> outline = source.get();
        //? if >=1.21.11 {
        /*outline.ifPresent(drawn -> drawn.draw(poseStack.last(), buffers.getBuffer(RenderTypes.lines()), camera));
        *///?} else
        outline.ifPresent(drawn -> drawn.draw(poseStack.last(), buffers.getBuffer(RenderType.lines()), camera));
        return outline.isEmpty();
    }
    //?}

    @Override
    public void everyTick(Runnable each) {
        ClientTickEvents.END_CLIENT_TICK.register(client -> each.run());
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPlayNetworking.send(payload);
    }

    /** Through Fabric's client networking, whose receivers run on the client's main thread. */
    @Override
    public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(payload));
    }
}
