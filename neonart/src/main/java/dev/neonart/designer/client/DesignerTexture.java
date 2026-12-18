package dev.neonart.designer.client;

import dev.neonart.client.PaintedTexture;
import dev.neonart.designer.rules.Picture;
import dev.neonart.mc.Mc;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
//? if >=26.4 {
/*import net.minecraft.client.gui.GuiPipeline;
*///?} else if >=1.21.11
/*import net.minecraft.client.renderer.RenderPipelines;*/

/**
 * A picture of the designer's as a texture, by name: the design's own, the shapes panel's: made at the picture's size,
 * made again where the size changes, written whole and uploaded when the picture is painted again, drawn scaled onto
 * the screen, whole or a part of it, and let go as the screen closes. Only its drawing is a version's own: from 1.21.11
 * the GUI draws a texture through its textured pipeline.
 */
final class DesignerTexture {
    // How many of the designer's textures are made and not yet let go, for the play tests.
    private static int live;
    private final ResourceLocation id;
    private PaintedTexture texture;

    /** A texture named for what it shows, as "designer" or "shapes", not yet made. */
    DesignerTexture(String name) {
        this.id = Mc.id(name);
    }

    /** Writes the picture into the texture, made at its size first where it is not yet, and uploads it. */
    void upload(Picture picture) {
        if (texture == null || texture.width() != picture.width() || texture.height() != picture.height()) {
            release();
            texture = new PaintedTexture(id, picture.width(), picture.height(), false);
            live++;
        }
        int[] pixels = picture.pixels();
        for (int y = 0; y < picture.height(); y++) {
            for (int x = 0; x < picture.width(); x++) {
                texture.set(x, y, pixels[y * picture.width() + x]);
            }
        }
        texture.upload();
    }

    /** Draws the whole texture over a box of the screen, scaled to it. */
    void draw(GuiGraphics graphics, int x, int y, int width, int height) {
        draw(graphics, x, y, width, height, 0, 0, texture.width(), texture.height());
    }

    /** How many of the designer's textures are made and not yet let go: none once every designer has closed. */
    static int live() {
        return live;
    }

    /** Lets the texture go, if it was made. */
    void release() {
        if (texture != null) {
            texture.release();
            texture = null;
            live--;
        }
    }

    // Draws a part of the texture, from texel u,v so many across and up, over a box of the screen, scaled to it.
    void draw(GuiGraphics graphics, int x, int y, int width, int height, int u, int v, int across, int up) {
        //? if >=26.4 {
        /*graphics.blit(GuiPipeline.TEXTURED, id, x, y, u, v, width, height, across, up, texture.width(),
            texture.height());
        *///?} else if >=1.21.11 {
        /*graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, u, v, width, height, across, up, texture.width(),
            texture.height());
        *///?} else
        graphics.blit(id, x, y, width, height, u, v, across, up, texture.width(), texture.height());
    }
}
