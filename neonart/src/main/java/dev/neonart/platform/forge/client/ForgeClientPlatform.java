package dev.neonart.platform.forge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.neonart.NeonArt;
import dev.neonart.client.BlockOutline;
import dev.neonart.client.ClientPlatform;
import dev.neonart.mc.Mc;
import dev.neonart.platform.forge.ForgePackets;
import dev.neonart.platform.forge.ForgePlatform;
import dev.neonart.platform.forgelike.ClientReceivers;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Neon Art's client half on Forge 1.20.1: renderers handed over as the mod bus gathers them. */
public final class ForgeClientPlatform implements ClientPlatform {
    private final List<Consumer<EntityRenderersEvent.RegisterRenderers>> renderers = new ArrayList<>();
    private final IEventBus modBus;
    // The item models' switches to give once the client sets up.
    private final List<Runnable> switches = new ArrayList<>();

    public ForgeClientPlatform(IEventBus modBus) {
        this.modBus = modBus;
        modBus.addListener(this::registerRenderers);
        modBus.addListener(this::setUp);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return ForgePlatform.versionOf(modId);
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public <T extends BlockEntity> void blockEntityRenderer(Supplier<BlockEntityType<T>> type,
        BlockEntityRendererProvider<T> provider) {
        renderers.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
    }

    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        renderers.forEach(renderer -> renderer.accept(event));
    }

    @Override
    public void itemSwitch(Supplier<? extends Item> item, String name, Predicate<ItemStack> on) {
        switches.add(() -> ItemProperties.register(item.get(), Mc.id(name),
            (stack, level, entity, seed) -> on.test(stack) ? 1 : 0));
    }

    // Gives the item models their switches once the client sets up, the items registered by then, on its main thread.
    private void setUp(FMLClientSetupEvent event) {
        event.enqueueWork(() -> switches.forEach(Runnable::run));
    }

    @Override
    public void resourcePack(String name, Component title) {
        modBus.addListener((AddPackFindersEvent event) -> {
            if (event.getPackType() == PackType.CLIENT_RESOURCES) {
                Path folder = ModList.get().getModFileById(NeonArt.MOD_ID).getFile()
                    .findResource("resourcepacks", name);
                Pack pack = Pack.readMetaAndCreate(Mc.id(name).toString(), title, false,
                    id -> new PathPackResources(id, folder, true), PackType.CLIENT_RESOURCES, Pack.Position.TOP,
                    PackSource.BUILT_IN);
                event.addRepositorySource(packs -> packs.accept(pack));
            }
        });
    }

    /** On Forge's game bus, as the game would draw the highlight, which is then left out. */
    @Override
    public void replaceBlockOutline(Supplier<Optional<BlockOutline>> source) {
        MinecraftForge.EVENT_BUS.addListener((RenderHighlightEvent.Block event) -> highlighted(event, source));
    }

    // Draws the outline a source gives, if any, in place of the game's highlight of the block aimed at.
    private static void highlighted(RenderHighlightEvent.Block event, Supplier<Optional<BlockOutline>> source) {
        Optional<BlockOutline> outline = source.get();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        Vec3 camera = event.getCamera().getPosition();
        outline.ifPresent(drawn -> drawn.draw(poseStack.last(), buffers.getBuffer(RenderType.lines()), camera));
        event.setCanceled(outline.isPresent());
    }

    @Override
    public void afterLevel(BiConsumer<Matrix4fc, Vec3> drawing) {
        // The view is kept from an earlier stage, as Forge hands over the projection's poses at the last.
        Matrix4f view = new Matrix4f();
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                view.set(event.getPoseStack().last().pose());
            } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                drawing.accept(view, event.getCamera().getPosition());
            }
        });
    }

    /** On Forge's game bus, as each client tick ends. */
    @Override
    public void everyTick(Runnable each) {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> ended(event, each));
    }

    // A client tick begun or ended: run as it ends.
    private static void ended(TickEvent.ClientTickEvent event, Runnable each) {
        if (event.phase == TickEvent.Phase.END) {
            each.run();
        }
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ForgePackets.sendToServer(payload);
    }

    /** Handed to the packet's registration, made on both sides as the mod starts ({@link ClientReceivers}). */
    @Override
    public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        ClientReceivers.on(type, handler);
    }
}
