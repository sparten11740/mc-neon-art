package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.neonart.designer.rules.Raster;
import dev.neonart.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
//? if >=1.21.11
/*import net.minecraft.client.renderer.RenderPipelines;*/

/**
 * The designer's picture as a texture: made at the picture's size, made again where the size changes, written whole and
 * uploaded when the picture is painted again, drawn scaled onto the grid, and let go as the screen closes. Only three
 * calls are a version's own: from 1.21.11 a texture carries a label, an image takes its pixels as ARGB (ABGR before),
 * and the GUI draws a texture through its textured pipeline.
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
            texture = made(raster.width(), raster.height());
            Minecraft.getInstance().getTextureManager().register(id, texture);
            live++;
            image = texture.getPixels();
        }
        int[] pixels = raster.pixels();
        for (int y = 0; y < raster.height(); y++) {
            for (int x = 0; x < raster.width(); x++) {
                write(image, x, y, pixels[y * raster.width() + x]);
            }
        }
        texture.upload();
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

    //? if >=1.21.11 {
    /*private static DynamicTexture made(int width, int height) {
        return new DynamicTexture(() -> "Neon Art designer", width, height, false);
    }

    private static void write(NativeImage image, int x, int y, int argb) {
        image.setPixel(x, y, argb);
    }

    // Draws the texture over a box of the screen, scaled to it.
    void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        NativeImage image = texture.getPixels();
        graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, width, height, image.getWidth(),
            image.getHeight(), image.getWidth(), image.getHeight());
    }
    *///?} else {
    private static DynamicTexture made(int width, int height) {
        return new DynamicTexture(width, height, false);
    }

    private static void write(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16);
    }

    // Draws the texture over a box of the screen, scaled to it.
    void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        NativeImage image = texture.getPixels();
        graphics.blit(id, x, y, width, height, 0, 0, image.getWidth(), image.getHeight(), image.getWidth(),
            image.getHeight());
    }
    //?}
}
