package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.neonart.designer.rules.Raster;
import dev.neonart.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The designer's picture as a texture, in the terms of Minecraft 1.21.11 to 26.x, whose images take their pixels as
 * ARGB and whose textures carry a label: made at the picture's size, made again where the size changes, written whole
 * and uploaded when the picture is painted again, drawn scaled onto the grid through the GUI's textured pipeline, and
 * let go as the screen closes.
 */
final class DesignerTexture {
    // How many of the designer's textures are made and not yet let go, for the play tests.
    private static int live;
    private final ResourceLocation id = Mc.id("designer");
    private DynamicTexture texture;

    /** Writes the picture into the texture, made at its size first where it is not yet, and uploads it. */
    void upload(Raster raster) {
        NativeImage image = texture == null ? null : texture.getPixels();
        if (image == null || image.getWidth() != raster.width() || image.getHeight() != raster.height()) {
            release();
            texture = new DynamicTexture(() -> "Neon Art designer", raster.width(), raster.height(), false);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            live++;
            image = texture.getPixels();
        }
        int[] pixels = raster.pixels();
        for (int y = 0; y < raster.height(); y++) {
            for (int x = 0; x < raster.width(); x++) {
                image.setPixel(x, y, pixels[y * raster.width() + x]);
            }
        }
        texture.upload();
    }

    /** Draws the texture over a box of the screen, scaled to it. */
    void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        NativeImage image = texture.getPixels();
        graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, width, height, image.getWidth(),
            image.getHeight(), image.getWidth(), image.getHeight());
    }

    /** How many of the designer's textures are made and not yet let go: none once every designer has closed. */
    static int live() {
        return live;
    }

    /** Lets the texture go, if it was made. */
    void release() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            texture = null;
            live--;
        }
    }
}
