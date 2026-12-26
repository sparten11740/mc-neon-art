package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.neonart.client.ShaderPacks;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.client.SignHalos;
import dev.neonart.sign.Lie;
import dev.neonart.sign.NeonSignBlockEntity;
import dev.neonart.tube.rules.TubeMesh;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a sign as {@link SignDrawing} does, in the terms of Minecraft 1.21.11 to 26.x: its mesh and the way it faces
 * taken from its block entity each frame into a render state, then submitted as custom geometry.
 */
public final class NeonSignRenderer implements BlockEntityRenderer<NeonSignBlockEntity, NeonSignRenderer.State> {
    /**
     * The order the glow's pictures are submitted at, after the solid layer's (0): the game draws each order's custom
     * geometry by render type in its map's hash order, so submitted at one order, the solid board and cores might be
     * drawn after the glow and glass, which write no depth, and cover them; and a picture, on a texture of its own,
     * might be drawn over the glass.
     */
    private static final int PICTURES_ORDER = 1;
    // Whether the panel's render type under a shader pack ({@link #translucentPanel}) culls faces turned away.
    //? if >=26.1 {
    /*private static final boolean TRANSLUCENT_PANEL_CULLED = true;
    *///?} else
    private static final boolean TRANSLUCENT_PANEL_CULLED = false;
    /** The order the see-through layer is submitted at, its glass, over the pictures, or its glow's cells and glass. */
    private static final int SEE_THROUGH_ORDER = 2;
    /** The order an open sign's glass ({@link SignDrawing.Held#open}) is submitted at, after its other layers. */
    private static final int OPEN_GLASS_ORDER = 3;
    /** The order the glass round a sign inside glass is submitted at: last, over the tubes and their glow. */
    private static final int GLASS_ORDER = 4;
    /**
     * What a frame draws of a sign: its mesh, none where it carries no design or none is built yet, how it is held, the
     * light the world gives each of its cells, how bright its tubes are, whether its glow is drawn as cells alone
     * ({@link #glowAsCells}), and the glass round it inside glass.
     */
    public static final class State extends BlockEntityRenderState {
        @Nullable
        private TubeMesh mesh;
        private SignDrawing.Held held = SignDrawing.Held.blank(Lie.upright(Direction.SOUTH));
        private SignDrawing.CellLights cellLights = SignDrawing.CellLights.all(1, 1, 0);
        private boolean glowOverLight;
        private Brightness brightness = Brightness.STEADY;
        private boolean glowAsCells;
        private boolean shaderPack;
        private List<SignGlassDrawing.Face> glass = List.of();
    }

    public NeonSignRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NeonSignBlockEntity sign, State state, float partialTick, Vec3 camera,
        @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(sign, state, partialTick, camera, crumbling);
        state.mesh = SignMeshes.toDraw(sign);
        state.held = SignDrawing.Held.of(sign);
        state.cellLights = SignDrawing.cellLights(sign);
        state.brightness = SignDrawing.brightness(sign, state.mesh, partialTick);
        state.glowOverLight = SignHalos.overLight(sign, state.brightness);
        state.glowAsCells = glowAsCells();
        state.shaderPack = ShaderPacks.inUse();
        state.glass = SignGlassDrawing.faces(sign, camera, NeonSignRenderer::uv);
    }

    // Whether the glow is drawn as cells alone, its pictures not drawn: where the eyes render type cuts texels less
    // than a tenth opaque by the texture alone, cutting a picture's glow off where it fades out; a cell, on a white
    // texture, fades by its corners. From 26.4 it always does; on 26.3 while the game draws with Improved Transparency
    // (its option on, as the game renderer tells it), by its order-independent pipeline (OIT_EYES); before never.
    private static boolean glowAsCells() {
        //? if >=26.4 {
        /*return true;
        *///?} else if >=26.3 {
        /*return Minecraft.getInstance().gameRenderer.useImprovedTransparency();
        *///?} else
        return false;
    }

    // Where a glass block's texture lies on the block atlas: its model's particle texture, as glass is one texture.
    private static float[] uv(BlockState glass) {
        //? if >=26.1 {
        /*TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getBlockStateModelSet()
            .getParticleMaterial(glass).sprite();
        *///?} else
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModel(glass).particleIcon();
        return new float[] {sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1()};
    }

    /** Drawn wherever any of the sign may be seen, though its anchor is not. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /**
     * Drawn as far off as the world is ({@link SignMeshes#inReach}), past the game's 64 blocks, where the frame's view
     * takes in any of it ({@link SignView#inView}).
     */
    @Override
    public boolean shouldRender(NeonSignBlockEntity sign, Vec3 camera) {
        return SignMeshes.inReach(sign, camera) && SignView.inView(sign.bounds());
    }

    /** The reach, for whatever reads it rather than asking {@link #shouldRender}: the game's render distance. */
    @Override
    public int getViewDistance() {
        return SignMeshes.reach();
    }

    /** The box NeoForge culls it by (its default is the anchor's block): round every block the sign covers. */
    public AABB getRenderBoundingBox(NeonSignBlockEntity sign) {
        return sign.bounds();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        List<SignGlassDrawing.Face> glass = state.glass;
        if (!glass.isEmpty()) {
            collector.order(GLASS_ORDER).submitCustomGeometry(pose,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS), (last, consumer) ->
                    SignGlassDrawing.draw(consumer, last.pose(), glass));
        }
        TubeMesh mesh = state.mesh;
        if (mesh == null) {
            return;
        }
        SignDrawing.Held held = state.held;
        SignDrawing.CellLights cellLights = state.cellLights;
        boolean glowOverLight = state.glowOverLight;
        boolean glowAsCells = state.glowAsCells;
        boolean shaderPack = state.shaderPack;
        Brightness lit = state.brightness;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SignDrawing.WHITE), (last, consumer) ->
            SignDrawing.drawSolid(consumer, last.pose(), held, mesh, cellLights, lit));
        // The glow's pictures drawn as the game draws eyes: blended, unlit, writing no depth, as emissive translucent
        // entities are, but keeping every texel however faint, where the emissive translucent pipeline's alpha cutout
        // drops those less than a tenth opaque by the texture alone, cutting a picture's glow off where it fades out.
        // None while the eyes render type cuts them too (glowAsCells), the whole glow drawn as cells instead.
        // The eyes render type culls faces turned away, so a picture to be seen from both sides is drawn both ways. The
        // acrylic panel is drawn either way, its faintest texels a tenth opaque, which the cutout keeps.
        // A shader pack brightens all that is drawn as eyes or emissive, or draws it white, so under one the panel and
        // the glass are drawn as plain translucent entities; the panel as banner patterns are, writing no depth, which
        // would hide the glow on a hanging sign from behind.
        SignDrawing.Textured pictures = textured(collector, pose, RenderTypes::eyes);
        SignDrawing.drawPanel(
            shaderPack ? textured(collector, pose, NeonSignRenderer::translucentPanel) : pictures, held, mesh, lit,
            !shaderPack || TRANSLUCENT_PANEL_CULLED);
        if (!glowAsCells) {
            SignDrawing.drawPictures(pictures, held, mesh, glowOverLight, lit, true);
        }
        collector.order(SEE_THROUGH_ORDER).submitCustomGeometry(pose,
            shaderPack ? RenderTypes.entityTranslucent(SignDrawing.WHITE)
                : RenderTypes.entityTranslucentEmissive(SignDrawing.WHITE), (last, consumer) ->
                SignDrawing.drawSeeThrough(consumer, last.pose(), held, mesh, lit,
                    glowAsCells && !glowOverLight));
        // The plain translucent type writes depth, where the emissive one does not.
        if (held.open()) {
            collector.order(OPEN_GLASS_ORDER).submitCustomGeometry(pose,
                RenderTypes.entityTranslucent(SignDrawing.WHITE), (last, consumer) ->
                    SignDrawing.drawOpenGlass(consumer, last.pose(), held, mesh, lit));
        }
    }

    private static RenderType translucentPanel(Identifier texture) {
        //? if >=26.1 {
        /*return RenderTypes.bannerPattern(texture);
        *///?} else
        return RenderTypes.entityNoOutline(texture);
    }

    // Pictures submitted as a render type of their texture, before the glass.
    private static SignDrawing.Textured textured(SubmitNodeCollector collector, PoseStack pose,
        Function<Identifier, RenderType> type) {
        return (texture, writing) -> collector.order(PICTURES_ORDER).submitCustomGeometry(pose, type.apply(texture),
            (last, consumer) -> writing.write(last.pose(), consumer));
    }
}
