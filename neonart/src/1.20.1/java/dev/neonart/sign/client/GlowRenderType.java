package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * The render types the glow pictures are drawn in on 1.20.1, one for each texture's name: blended over what stands
 * behind, unlit, writing no depth and seen from both sides, as the game's emissive translucent entities are, its
 * texture smoothed unless it keeps itself in pixels; but drawn with the shader the game draws eyes with, which keeps
 * every texel however faint. The emissive translucent shader drops each texel less than a tenth opaque by the texture
 * alone, before its color is applied, which cut a picture's glow off where it fades out. Render thread only.
 */
abstract class GlowRenderType extends RenderType {
    // The game's size for the buffers of render types drawn in passing.
    private static final int BUFFER_SIZE = 1536;
    private static final Map<ResourceLocation, RenderType> MADE = new HashMap<>();

    /**
     * The glass beside Iris, with a shader pack on or none: the game's emissive translucent type, but writing depth, as
     * Iris draws a block entity's see-through layers in an order of its own, and a glow drawn after the glass lay over
     * the tubes' sides.
     */
    static final RenderType GLASS = create("neonart_glass", DefaultVertexFormat.NEW_ENTITY,
        VertexFormat.Mode.QUADS, BUFFER_SIZE, true, true, CompositeState.builder()
            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
            .setTextureState(new TextureStateShard(SignDrawing.WHITE, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setOverlayState(OVERLAY)
            .setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false));

    private GlowRenderType() {
        super(null, null, null, 0, false, false, null, null);
    }

    /** The render type a glow picture on a texture is drawn in, made the first time that texture's name is drawn. */
    static RenderType on(ResourceLocation texture) {
        return MADE.computeIfAbsent(texture, id -> create("neonart_glow", DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS, BUFFER_SIZE, false, true, CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER).setTextureState(new TextureStateShard(id, true, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false)));
    }
}
