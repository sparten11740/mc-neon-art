package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.neonart.designer.rules.Picture;
import dev.neonart.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
//? if >=1.21.11
/*import net.minecraft.client.renderer.RenderPipelines;*/

/**
 * A picture of the designer's as a texture, by name: the design's own, the shapes panel's: made at the picture's size,
 * made again where the size changes, written whole and uploaded when the picture is painted again, drawn scaled onto
 * the screen, whole or a part of it, and let go as the screen closes. Only three calls are a version's own: from
 * 1.21.11 a texture carries a label, an image takes its pixels as ARGB (ABGR before), and the GUI draws a texture
 * through its textured pipeline.
 */
final class DesignerTexture {
    // How many of the designer's textures are made and not yet let go, for the play tests.
    private static int live;
    private final String name;
    private final ResourceLocation id;
    private DynamicTexture texture;

    /** A texture named for what it shows, as "designer" or "shapes", not yet made. */
    DesignerTexture(String name) {
        this.name = name;
        this.id = Mc.id(name);
    }

    /** Writes the picture into the texture, made at its size first where it is not yet, and uploads it. */
    void upload(Picture picture) {
        NativeImage image = texture == null ? null : texture.getPixels();
        if (image == null || image.getWidth() != picture.width() || image.getHeight() != picture.height()) {
            release();
            texture = made(name, picture.width(), picture.height());
            Minecraft.getInstance().getTextureManager().register(id, texture);
            live++;
            image = texture.getPixels();
        }
        int[] pixels = picture.pixels();
        for (int y = 0; y < picture.height(); y++) {
            for (int x = 0; x < picture.width(); x++) {
                write(image, x, y, pixels[y * picture.width() + x]);
            }
        }
        texture.upload();
    }

    /** Draws the whole texture over a box of the screen, scaled to it. */
    void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        NativeImage image = texture.getPixels();
        draw(graphics, x, y, width, height, 0, 0, image.getWidth(), image.getHeight());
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
    /*private static DynamicTexture made(String name, int width, int height) {
        return new DynamicTexture(() -> "Neon Art " + name, width, height, false);
    }

    private static void write(NativeImage image, int x, int y, int argb) {
        image.setPixel(x, y, argb);
    }

    // Draws a part of the texture, from texel u,v so many across and up, over a box of the screen, scaled to it.
    void draw(GuiGraphics graphics, int x, int y, int width, int height, int u, int v, int across, int up) {
        NativeImage image = texture.getPixels();
        graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, u, v, width, height, across, up, image.getWidth(),
            image.getHeight());
    }
    *///?} else {
    private static DynamicTexture made(String name, int width, int height) {
        return new DynamicTexture(width, height, false);
    }

    private static void write(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16);
    }

    // Draws a part of the texture, from texel u,v so many across and up, over a box of the screen, scaled to it.
    void draw(GuiGraphics graphics, int x, int y, int width, int height, int u, int v, int across, int up) {
        NativeImage image = texture.getPixels();
        graphics.blit(id, x, y, width, height, u, v, across, up, image.getWidth(), image.getHeight());
    }
    //?}
}
