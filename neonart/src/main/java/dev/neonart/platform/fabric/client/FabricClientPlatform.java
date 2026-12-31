package dev.neonart.platform.fabric.client;

import dev.neonart.NeonArt;
import dev.neonart.client.BlockOutline;
import dev.neonart.client.ClientPlatform;
import dev.neonart.mc.Mc;
import java.util.function.BiConsumer;
import org.joml.Matrix4fc;
//? if <1.21.1
/*import dev.neonart.platform.fabric.FabricPackets;*/
import dev.neonart.platform.fabric.FabricPlatform;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
//? if >=26.4 {
/*import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
*///?} else
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
//? if >=26.2 {
/*import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else if >=26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.BlockOutlineRenderState;
*///?} else {
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//?}
//? if >=1.21.11 {
/*import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
*///?} else {
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
//?}
//? if >=1.21.11 <26.2
/*import javax.annotation.Nullable;*/
//? if >=1.21.9
/*import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;*/
//? if <1.21.4
import net.fabricmc.fabric.api.object.builder.v1.client.model.FabricModelPredicateProviderRegistry;
//? if <1.21.9 {
import dev.neonart.client.BoundedRenderer;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
//?}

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
        //? if >=26.4 {
        /^Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
            BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type.get()), provider);
        ^///?} else
        BlockEntityRendererRegistry.register(type.get(), provider);
    }
    *///?} else {
    /** Draws a block entity type's block entities by the renderer a provider makes, once a frame ({@link Framed}). */
    @Override
    public <T extends BlockEntity> void blockEntityRenderer(Supplier<BlockEntityType<T>> type,
        BlockEntityRendererProvider<T> provider) {
        Framed.listen();
        BlockEntityRendererRegistry.register(type.get(), context -> new Framed<>(provider.create(context)));
    }

    /**
     * A renderer drawing a block entity once a frame in each place it is drawn, and only where the frame's view takes
     * in the box round all it draws, as its renderer says it ({@link BoundedRenderer}). Before 1.21.9, the game puts a
     * block entity drawn off screen both in its section's list and in its list of those drawn wherever they are, and
     * draws both lists, so it is drawn twice a frame (MC-112730, which NeoForge fixes); and Fabric culls that second
     * list by no box, so it is drawn when the player looks away too.
     */
    private static final class Framed<T extends BlockEntity> implements BlockEntityRenderer<T> {
        // Where each block entity was drawn this frame, by its pose, so the same draw again is left out. Render thread
        // only, cleared at the end of the frame so the last world can be collected after disconnect.
        private static final Map<BlockEntity, Matrix4f> DRAWN = new IdentityHashMap<>();
        private static boolean listening;
        // What this frame's view takes in; none where Fabric gave none, drawing everything.
        private static Frustum view;
        private final BlockEntityRenderer<T> drawn;

        Framed(BlockEntityRenderer<T> drawn) {
            this.drawn = drawn;
        }

        // Starts each frame afresh once its view is known, before any block entity is drawn.
        static void listen() {
            if (!listening) {
                listening = true;
                WorldRenderEvents.AFTER_SETUP.register(context -> reset(context.frustum()));
                WorldRenderEvents.END.register(context -> reset(null));
            }
        }

        private static void reset(Frustum frameView) {
            DRAWN.clear();
            view = frameView;
        }

        @Override
        public void render(T blockEntity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
            int overlay) {
            Matrix4f at = pose.last().pose();
            if (at.equals(DRAWN.get(blockEntity)) || !seen(blockEntity)) {
                return;
            }
            DRAWN.put(blockEntity, new Matrix4f(at));
            drawn.render(blockEntity, partialTick, pose, buffers, light, overlay);
        }

        // Whether the frame's view takes in the box round all a block entity is drawn as, where its renderer says it.
        @SuppressWarnings("unchecked")
        private boolean seen(T blockEntity) {
            return view == null || !(drawn instanceof BoundedRenderer<?> bounded)
                || view.isVisible(((BoundedRenderer<T>) bounded).getRenderBoundingBox(blockEntity));
        }

        @Override
        public boolean shouldRenderOffScreen(T blockEntity) {
            return drawn.shouldRenderOffScreen(blockEntity);
        }

        @Override
        public int getViewDistance() {
            return drawn.getViewDistance();
        }

        @Override
        public boolean shouldRender(T blockEntity, Vec3 camera) {
            return drawn.shouldRender(blockEntity, camera);
        }
    }
    //?}

    //? if >=1.21.11 {
    /*private static BiConsumer<Matrix4fc, Vec3> afterLevel = (view, camera) -> { };

    /^* The whole level is drawn: called by the mixin, as every Fabric event for it comes before Iris is done. ^/
    public static void levelDrawn(Matrix4fc view, Vec3 camera) {
        afterLevel.accept(view, camera);
    }

    @Override
    public void afterLevel(BiConsumer<Matrix4fc, Vec3> drawing) {
        afterLevel = drawing;
    }
    *///?} else {
    @Override
    public void afterLevel(BiConsumer<Matrix4fc, Vec3> drawing) {
        //? if >=1.21.1 {
        WorldRenderEvents.END.register(context -> drawing.accept(context.positionMatrix(),
            context.camera().getPosition()));
        //?} else {
        /*WorldRenderEvents.END.register(context -> drawing.accept(context.matrixStack().last().pose(),
            context.camera().getPosition()));
        *///?}
    }
    //?}

    //? if <1.21.4 {
    @Override
    public void itemSwitch(Supplier<? extends Item> item, String name, Predicate<ItemStack> on) {
        FabricModelPredicateProviderRegistry.register(item.get(), Mc.id(name),
            (stack, level, entity, seed) -> on.test(stack) ? 1 : 0);
    }
    //?}

    @Override
    public void resourcePack(String name, Component title) {
        ModContainer mod = FabricLoader.getInstance().getModContainer(NeonArt.MOD_ID).orElseThrow();
        //? if >=1.21.11 {
        /*ResourceLoader.registerBuiltinPack(Mc.id(name), mod, title, PackActivationType.NORMAL);
        *///?} else
        ResourceManagerHelper.registerBuiltinResourcePack(Mc.id(name), mod, title, ResourcePackActivationType.NORMAL);
    }

    /**
     * Before the game draws its block outline, through Fabric API's event, which leaves the game's out where it is
     * told so: drawn into the frame's buffers, or from 26.2 handed to the frame as geometry of its own. On 1.21.11 and
     * 26.1 the game draws a see-through block's outline only once such blocks are drawn, which would hide the lines
     * behind them: with one to draw in its place, the block is taken for a solid one.
     */
    @Override
    public void replaceBlockOutline(Supplier<Optional<BlockOutline>> source) {
        //? if >=26.2 {
        /*LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> submitted(source, context));
        *///?} else if >=26.1 {
        /*LevelRenderEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hit) -> context.levelState()
            .blockOutlineRenderState = beforeGlass(source, context.levelState().blockOutlineRenderState));
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> drawn(source, context.poseStack(),
            context.bufferSource(), context.levelState().cameraRenderState.pos));
        *///?} else if >=1.21.11 {
        /*WorldRenderEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hit) -> context.worldState()
            .blockOutlineRenderState = beforeGlass(source, context.worldState().blockOutlineRenderState));
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, state) -> drawn(source, context.matrices(),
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
    //? if >=1.21.11 {
    /*// The outline the game is to draw, if any, as a solid block's where a source gives one to draw in its place.
    private static @Nullable BlockOutlineRenderState beforeGlass(Supplier<Optional<BlockOutline>> source,
        @Nullable BlockOutlineRenderState state) {
        return state != null && state.isTranslucent() && source.get().isPresent()
            ? new BlockOutlineRenderState(state.pos(), false, state.highContrast(), state.shape()) : state;
    }

    *///?}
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
        //? if <1.21.1 {
        /*ClientPlayNetworking.send(payload.type().id(), FabricPackets.write(payload));
        *///?} else
        ClientPlayNetworking.send(payload);
    }

    /** Decode on receipt and handle on the client thread. Fabric schedules the handler from 1.21.1 on. */
    @Override
    public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        //? if <1.21.1 {
        /*ClientPlayNetworking.registerGlobalReceiver(type.id(), (client, connection, buffer, reply) -> {
            T payload = FabricPackets.read(type, buffer);
            client.execute(() -> {
                if (client.getConnection() == connection && connection.isAcceptingMessages()) {
                    handler.accept(payload);
                }
            });
        });
        *///?} else
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(payload));
    }
}
