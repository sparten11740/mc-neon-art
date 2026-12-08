package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.client.SignHalos;
import dev.neonart.sign.NeonSignBlockEntity;
import dev.neonart.sign.SignBlock;
import dev.neonart.tube.rules.TubeMesh;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Draws a sign as {@link SignDrawing} does, in Minecraft 1.21.1's terms: from its block entity each frame, into the
 * frame's buffers.
 */
public final class NeonSignRenderer implements BlockEntityRenderer<NeonSignBlockEntity> {
    public NeonSignRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(NeonSignBlockEntity sign, float partialTick, PoseStack pose, MultiBufferSource buffers,
        int light, int overlay) {
        TubeMesh mesh = SignMeshes.of(sign);
        if (mesh == null) {
            return;
        }
        Matrix4f frame = SignDrawing.frame(pose.last().pose(), sign.getBlockState().getValue(SignBlock.FACING));
        Brightness lit = SignDrawing.brightness(sign, mesh, partialTick);
        SignDrawing.drawSolid(buffers.getBuffer(RenderType.entityCutout(SignDrawing.WHITE)), frame, mesh,
            SignDrawing.cellLights(sign), lit);
        SignDrawing.drawSeeThrough(buffers.getBuffer(RenderType.entityTranslucentEmissive(SignDrawing.WHITE)), frame,
            mesh, SignHalos.overLight(sign, lit), lit);
    }

    /** Drawn wherever any of the sign may be seen, though its anchor is not. */
    @Override
    public boolean shouldRenderOffScreen(NeonSignBlockEntity sign) {
        return true;
    }

    /** The box NeoForge culls it by (its default is the anchor's block): round every block the sign covers. */
    public AABB getRenderBoundingBox(NeonSignBlockEntity sign) {
        return SignDrawing.bounds(sign);
    }
}
