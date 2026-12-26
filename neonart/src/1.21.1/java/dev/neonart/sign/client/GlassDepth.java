package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The tube glass's depth on 1.21.1, drawn where a sign's halo is drawn over a light renderer's light, just before the
 * halo. The halo is drawn after the frame's block entities there, blended over what the picture shows, and the glass,
 * drawn as the game's emissive translucent entities are, writes no depth, so the halo washed over the glass's pale
 * rims. With the glass's depth written, the halo is cut away behind the glass, while its color is drawn as before: two
 * tubes' glass running through each other still blends as two layers. It is drawn there, after every block entity and
 * the game's sheets held back, so it hides nothing of theirs, through a buffer of its own, so it ends none of the
 * game's. What the game draws after it, the translucent terrain such as water, particles and weather, it hides where
 * they lie behind the glass, as behind a pane at least 0xA0 opaque, where they were drawn over the glass before. Its
 * faces turned away are drawn too, as the glass's color is; 1.21.11's water mask leaves them out, the glass facing out
 * (TubeMeshTest), so both write the nearest face's depth. Where another mod holds the game's drawing back till later,
 * as Iris does even with no shader pack, the glass is drawn after the halo, over it, and its depth is left out: drawn
 * before, it would hide the glass's far side.
 * An open sign's glass has written its depth already ({@link SignDrawing#drawOpenGlass}). Render thread only.
 */
public abstract class GlassDepth extends RenderType {
    // The game's size for the buffers of render types drawn in passing.
    private static final int BUFFER_SIZE = 1536;
    // Writing depth alone from places alone ({@link GlassShell}), through the game's water mask shader, as on 1.21.11:
    // the glass's own shader dropped only texels of its texture under a tenth opaque, and its white texture has none.
    private static final RenderType DEPTH = create("neonart_glass_depth", DefaultVertexFormat.POSITION,
        VertexFormat.Mode.QUADS, BUFFER_SIZE, false, false, CompositeState.builder()
            .setShaderState(RENDERTYPE_WATER_MASK_SHADER).setCullState(NO_CULL).setWriteMaskState(DEPTH_WRITE)
            .createCompositeState(false));
    // The depth's own buffer, growing as a frame's glass needs.
    private static final MultiBufferSource.BufferSource OWN =
        MultiBufferSource.immediate(new ByteBufferBuilder(BUFFER_SIZE));

    private GlassDepth() {
        super(null, null, null, 0, false, false, null, null);
    }

    /** The render type writing it: depth alone, from places alone. */
    static RenderType type() {
        return DEPTH;
    }

    /**
     * Draws at once, writing their depth alone, the quads a drawing writes, placed from the camera, where the game
     * draws as it goes: the buffer ended even where the drawing throws, so it is not left open.
     */
    public static void draw(Consumer<VertexConsumer> drawing) {
        if (Minecraft.getInstance().renderBuffers().bufferSource().getClass() != MultiBufferSource.BufferSource.class) {
            return;
        }
        try {
            drawing.accept(OWN.getBuffer(DEPTH));
        } finally {
            OWN.endBatch(DEPTH);
        }
    }
}
