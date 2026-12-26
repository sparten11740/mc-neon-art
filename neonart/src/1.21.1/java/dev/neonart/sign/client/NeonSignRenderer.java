package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.neonart.client.BoundedRenderer;
import dev.neonart.client.ShaderPacks;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.client.SignHalos;
import dev.neonart.sign.NeonSignBlockEntity;
import dev.neonart.tube.rules.TubeMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws a sign as {@link SignDrawing} does, in Minecraft 1.21.1's terms: from its block entity each frame, into the
 * frame's buffers.
 */
public final class NeonSignRenderer implements BlockEntityRenderer<NeonSignBlockEntity>,
    BoundedRenderer<NeonSignBlockEntity> {
    public NeonSignRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(NeonSignBlockEntity sign, float partialTick, PoseStack pose, MultiBufferSource buffers,
        int light, int overlay) {
        Matrix4f anchor = pose.last().pose();
        TubeMesh mesh = SignMeshes.toDraw(sign);
        if (mesh != null) {
            drawTubes(sign, partialTick, buffers, anchor, mesh);
        }
        // The glass last, as the game draws glass over what stands behind it: asking for its buffer ends the tubes'
        // batches, so they are drawn first, and their depth keeps the glass from hiding them.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        SignGlassDrawing.draw(buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)), anchor,
            SignGlassDrawing.faces(sign, camera, NeonSignRenderer::uv));
    }

    // The sign's board and cores, its glow's pictures, each on its texture, then its glass: asking for each
    // texture's buffer ends the one before, so each is drawn in that order.
    private static void drawTubes(NeonSignBlockEntity sign, float partialTick, MultiBufferSource buffers,
        Matrix4f anchor, TubeMesh mesh) {
        SignDrawing.Held held = SignDrawing.Held.of(sign);
        Brightness lit = SignDrawing.brightness(sign, mesh, partialTick);
        boolean glowOverLight = SignHalos.overLight(sign, lit);
        SignDrawing.drawSolid(buffers.getBuffer(RenderType.entityCutout(SignDrawing.WHITE)), anchor, held, mesh,
            SignDrawing.cellLights(sign), lit);
        SignDrawing.Textured pictures = (texture, writing) -> writing.write(anchor,
            buffers.getBuffer(GlowRenderType.on(texture)));
        // The glow's render type here culls no face, so a picture shows from both sides drawn once.
        SignDrawing.drawPanel(pictures, held, mesh, lit, false);
        SignDrawing.drawPictures(pictures, held, mesh, glowOverLight, lit, false);
        SignDrawing.drawSeeThrough(buffers.getBuffer(ShaderPacks.loadable() ? GlowRenderType.GLASS
            : RenderType.entityTranslucentEmissive(SignDrawing.WHITE)), anchor, held, mesh, lit, false);
        // The plain translucent type writes depth, where the emissive one does not.
        if (held.open()) {
            SignDrawing.drawOpenGlass(buffers.getBuffer(RenderType.entityTranslucent(SignDrawing.WHITE)), anchor, held,
                mesh, lit);
        }
    }

    // Where a glass block's texture lies on the block atlas: its model's particle texture, as glass is one texture.
    private static float[] uv(BlockState glass) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModel(glass).getParticleIcon();
        return new float[] {sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1()};
    }

    /** Drawn wherever any of the sign may be seen, though its anchor is not. */
    @Override
    public boolean shouldRenderOffScreen(NeonSignBlockEntity sign) {
        return true;
    }

    /** Drawn as far off as the world is ({@link SignMeshes#inReach}), past the game's 64 blocks. */
    @Override
    public boolean shouldRender(NeonSignBlockEntity sign, Vec3 camera) {
        return SignMeshes.inReach(sign, camera);
    }

    /** The reach, for whatever reads it rather than asking {@link #shouldRender}: the game's render distance. */
    @Override
    public int getViewDistance() {
        return SignMeshes.reach();
    }

    /**
     * The box NeoForge culls it by (its default is the anchor's block), and Neon Art's Fabric half: round every block
     * the sign covers.
     */
    @Override
    public AABB getRenderBoundingBox(NeonSignBlockEntity sign) {
        return sign.bounds();
    }
}
