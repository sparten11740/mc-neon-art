package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Consumer;
//? if <26.1 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
//?}
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * The tube glass's depth before 26.1, drawn where a sign's halo is drawn over a light renderer's light, just before the
 * halo. A light renderer lays its light and the halo over it after the frame's features there, the glass among them,
 * which writes no depth, so the halo washed over the glass's pale rims. The glass's depth is written as the game's
 * water mask writes a boat's, so the halo is cut away behind it, and drawn at once, as the game draws the water mask
 * later on some loaders; its faces turned away are left out, as the nearest face's depth is all it needs, the glass
 * facing out (TubeMeshTest). What the game draws after it, the translucent terrain such as water, particles and
 * weather, it hides where they lie behind the glass, as behind a pane at least 0xA0 opaque. From 26.1
 * the halo is drawn before the glass, and nothing is drawn here.
 * An open sign's glass has written its depth already ({@link SignDrawing#drawOpenGlass}). Render thread only.
 */
public final class GlassDepth {
    private GlassDepth() {
    }

    /** The render type writing it: depth alone, from places alone. */
    static RenderType type() {
        return RenderTypes.waterMask();
    }

    /**
     * Draws at once, writing their depth alone, the quads a drawing writes, placed from the camera: the buffer ended
     * even where the drawing throws, so the game's water mask is not left open.
     */
    public static void draw(Consumer<VertexConsumer> drawing) {
        //? if <26.1 {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        try {
            drawing.accept(buffers.getBuffer(RenderTypes.waterMask()));
        } finally {
            buffers.endBatch(RenderTypes.waterMask());
        }
        //?}
    }
}
