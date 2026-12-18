package dev.neonart.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
//? if >=26.4 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?} else if >=26.3 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;
*///?} else {
import net.minecraft.client.renderer.texture.DynamicTexture;
//?}

/**
 * A texture painted by the mod, registered with the game under an id: its texels are set one by one, uploaded at once,
 * and let go with it. Only how a version makes one, and takes its texels and filter, is its own: from 1.21.11 it
 * carries a label and its texels are ARGB (ABGR before), and from 26.4 the game draws it through a provider, its image
 * and the memory it is uploaded to ours to keep.
 */
public final class PaintedTexture {
    private final ResourceLocation id;
    private final NativeImage image;
    //? if >=26.4 {
    /*private final TextureResources texture;
    *///?} else
    private final DynamicTexture texture;

    /**
     * A clear texture of a size, registered under an id: smooth, sampled between its texels and clamped to its edge
     * where the version can, or each texel a square of its own.
     */
    public PaintedTexture(ResourceLocation id, int width, int height, boolean smooth) {
        this.id = id;
        //? if >=26.4 {
        /*image = new NativeImage(width, height, true);
        texture = smooth
            ? TextureResources.from2dImage(() -> "Neon Art " + id.getPath(), image,
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
            : TextureResources.from2dImage(() -> "Neon Art " + id.getPath(), image);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        *///?} else {
        texture = made(id.getPath(), width, height, smooth);
        image = texture.getPixels();
        Minecraft.getInstance().getTextureManager().register(id, texture);
        //?}
    }

    /** How many texels it is wide. */
    public int width() {
        return image.getWidth();
    }

    /** How many texels it is tall. */
    public int height() {
        return image.getHeight();
    }

    /** Sets a texel, seen once the texture is uploaded. */
    public void set(int x, int y, int argb) {
        //? if >=1.21.11 {
        /*image.setPixel(x, y, argb);
        *///?} else
        image.setPixelRGBA(x, y, argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16);
    }

    /** Hands every texel to the graphics card. */
    public void upload() {
        //? if >=26.4 {
        /*image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
        *///?} else
        texture.upload();
    }

    /** Lets the texture go. */
    public void release() {
        Minecraft.getInstance().getTextureManager().release(id);
        //? if >=26.4 {
        /*texture.close();
        image.close();
        *///?}
    }

    //? if >=26.4 {
    //?} else if >=1.21.11 {
    /*private static DynamicTexture made(String name, int width, int height, boolean smooth) {
        return new DynamicTexture(() -> "Neon Art " + name, width, height, true) {
            {
                if (smooth) {
                    sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                }
            }
        };
    }
    *///?} else {
    // Smooth, it is kept so, without mipmaps, as the render type it is drawn in sets its texture's filter to nearest
    // each time it is drawn.
    private static DynamicTexture made(String name, int width, int height, boolean smooth) {
        if (!smooth) {
            return new DynamicTexture(width, height, true);
        }
        DynamicTexture texture = new DynamicTexture(width, height, true) {
            @Override
            public void setFilter(boolean blur, boolean mipmap) {
                super.setFilter(true, false);
            }
        };
        texture.setFilter(true, false);
        return texture;
    }
    //?}
}
