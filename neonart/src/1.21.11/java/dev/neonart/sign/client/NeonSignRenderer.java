package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.client.SignHalos;
import dev.neonart.sign.NeonSignBlockEntity;
import dev.neonart.sign.SignBlock;
import dev.neonart.tube.rules.TubeMesh;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a sign as {@link SignDrawing} does, in the terms of Minecraft 1.21.11 to 26.x: its mesh and the way it faces
 * taken from its block entity each frame into a render state, then submitted as custom geometry.
 */
public final class NeonSignRenderer implements BlockEntityRenderer<NeonSignBlockEntity, NeonSignRenderer.State> {
    /**
     * The order the see-through layer is submitted at, after the solid one's (0): the game draws each order's custom
     * geometry by render type in its map's hash order, so submitted at one order, the solid board and cores might be
     * drawn after the glow and glass, which write no depth, and cover them.
     */
    private static final int SEE_THROUGH_ORDER = 1;
    /**
     * What a frame draws of a sign: its mesh, none where it carries no design or none is built yet, its facing, the
     * light the world gives each of its cells and how bright its tubes are.
     */
    public static final class State extends BlockEntityRenderState {
        @Nullable
        private TubeMesh mesh;
        private Direction facing = Direction.SOUTH;
        private SignDrawing.CellLights cellLights = SignDrawing.CellLights.all(1, 1, 0);
        private boolean glowOverLight;
        private Brightness brightness = Brightness.STEADY;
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
        state.mesh = SignMeshes.of(sign);
        state.facing = sign.getBlockState().getValue(SignBlock.FACING);
        state.cellLights = SignDrawing.cellLights(sign);
        state.brightness = SignDrawing.brightness(sign, state.mesh, partialTick);
        state.glowOverLight = SignHalos.overLight(sign, state.brightness);
    }

    /** Drawn wherever any of the sign may be seen, though its anchor is not. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** The box NeoForge culls it by (its default is the anchor's block): round every block the sign covers. */
    public AABB getRenderBoundingBox(NeonSignBlockEntity sign) {
        return SignDrawing.bounds(sign);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        TubeMesh mesh = state.mesh;
        if (mesh == null) {
            return;
        }
        Direction facing = state.facing;
        SignDrawing.CellLights cellLights = state.cellLights;
        boolean glowOverLight = state.glowOverLight;
        Brightness lit = state.brightness;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SignDrawing.WHITE), (last, consumer) ->
            SignDrawing.drawSolid(consumer, SignDrawing.frame(last.pose(), facing), mesh, cellLights, lit));
        collector.order(SEE_THROUGH_ORDER).submitCustomGeometry(pose,
            RenderTypes.entityTranslucentEmissive(SignDrawing.WHITE), (last, consumer) ->
                SignDrawing.drawSeeThrough(consumer, SignDrawing.frame(last.pose(), facing), mesh, glowOverLight,
                    lit));
    }
}
