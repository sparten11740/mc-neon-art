package dev.neonart.sign.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.neonart.mc.Mc;
import dev.neonart.tube.rules.TubeMesh;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
//? if >=1.21.11 {
/*import com.mojang.blaze3d.systems.RenderSystem;
*///?}
//? if >=26.3 {
/*import com.mojang.renderpearl.api.textures.FilterMode;
*///?} else if >=1.21.11 {
/*import com.mojang.blaze3d.textures.FilterMode;
*///?}

/**
 * The textures the glow of tubes lit alike is drawn on ({@link TubeMesh.Picture}): one made as a picture is first
 * drawn, shared by every picture alike, as signs of one design glow alike, and let go once no picture drawn in the last
 * 5 seconds shows on it. Each holds its picture's alpha in white, its color left to the quad it is drawn on, with a
 * clear texel round it, and is drawn smoothed between its texels (linear, clamped to its edge from 1.21.11, no
 * mipmaps), so a quad from its first texel's middle to its last shows the picture as the cells of its grid did. Render
 * thread only.
 */
public final class GlowPictures {
    // Client ticks between two sweeps, and how long a picture no frame drew keeps its texture.
    private static final int SWEEP_EVERY = 20;
    private static final int HELD_UNDRAWN = 100;
    // Each picture drawn lately, by itself, with its texture; and each texture, by the alpha it holds.
    private static final Map<TubeMesh.Picture, Shown> SHOWN = new IdentityHashMap<>();
    private static final Map<Alpha, Made> MADE = new HashMap<>();
    private static long ticks;
    private static long named;

    /** A picture's alpha, so many points across and up, equal to another's point for point. */
    private record Alpha(int across, int up, byte[] alpha, int hash) {
        static Alpha of(TubeMesh.Picture picture) {
            return new Alpha(picture.across(), picture.up(), picture.alpha(),
                31 * (31 * picture.across() + picture.up()) + Arrays.hashCode(picture.alpha()));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Alpha that && across == that.across && up == that.up
                && Arrays.equals(alpha, that.alpha);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    /** A texture made for an alpha, by its name, and how many pictures drawn lately show on it. */
    private static final class Made {
        private final Alpha alpha;
        private final ResourceLocation id;
        private int pictures;

        Made(Alpha alpha, ResourceLocation id) {
            this.alpha = alpha;
            this.id = id;
        }
    }

    /** A picture drawn lately: the texture it shows on, and the tick it was last drawn in. */
    private static final class Shown {
        private final Made made;
        private long drawnAt;

        Shown(Made made) {
            this.made = made;
        }
    }

    private GlowPictures() {
    }

    /** The texture a picture is drawn on, made and uploaded the first time any picture alike is drawn; marked drawn. */
    public static ResourceLocation texture(TubeMesh.Picture picture) {
        Shown shown = SHOWN.get(picture);
        if (shown == null) {
            Made made = MADE.computeIfAbsent(Alpha.of(picture), GlowPictures::made);
            made.pictures++;
            shown = new Shown(made);
            SHOWN.put(picture, shown);
        }
        shown.drawnAt = ticks;
        return shown.made.id;
    }

    /** After each client tick: once a second, the textures let go that no picture drawn in 5 seconds shows on. */
    public static void clientTick() {
        ticks++;
        if (ticks % SWEEP_EVERY != 0) {
            return;
        }
        for (Iterator<Shown> each = SHOWN.values().iterator(); each.hasNext();) {
            Shown shown = each.next();
            if (ticks - shown.drawnAt > HELD_UNDRAWN) {
                each.remove();
                released(shown.made);
            }
        }
    }

    /**
     * Where a point of a picture so many points across and up lies on its texture, by how far across and up the grid
     * it lies: x and y in texels from the texture's upper left, inside the clear texel round them, its first row
     * lowest.
     */
    static int[] texel(int across, int up, int i, int j) {
        return new int[] {i + 1, up - j};
    }

    /** How many textures are made and not yet let go, for the play tests. */
    public static int live() {
        return MADE.size();
    }

    // One picture fewer shown on a texture: let go once none is.
    private static void released(Made made) {
        made.pictures--;
        if (made.pictures == 0) {
            MADE.remove(made.alpha);
            Minecraft.getInstance().getTextureManager().release(made.id);
        }
    }

    // A texture holding an alpha in white, with a clear texel round it, uploaded under a name of its own.
    private static Made made(Alpha alpha) {
        ResourceLocation id = Mc.id("glow/" + named++);
        DynamicTexture texture = smoothed(id.getPath(), alpha.across() + 2, alpha.up() + 2);
        NativeImage image = texture.getPixels();
        for (int j = 0; j < alpha.up(); j++) {
            for (int i = 0; i < alpha.across(); i++) {
                int[] texel = texel(alpha.across(), alpha.up(), i, j);
                write(image, texel[0], texel[1], (alpha.alpha()[j * alpha.across() + i] & 0xFF) << 24 | 0xFFFFFF);
            }
        }
        texture.upload();
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new Made(alpha, id);
    }

    //? if >=1.21.11 {
    /*// A clear texture of a size, sampled linearly and clamped to its edge, without mipmaps.
    private static DynamicTexture smoothed(String name, int width, int height) {
        return new DynamicTexture(() -> "Neon Art " + name, width, height, true) {
            {
                sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            }
        };
    }

    private static void write(NativeImage image, int x, int y, int argb) {
        image.setPixel(x, y, argb);
    }
    *///?} else {
    // A clear texture of a size, sampled linearly, without mipmaps: kept so, as the render type it is drawn in sets
    // its texture's filter to nearest each time it is drawn.
    private static DynamicTexture smoothed(String name, int width, int height) {
        DynamicTexture texture = new DynamicTexture(width, height, true) {
            @Override
            public void setFilter(boolean blur, boolean mipmap) {
                super.setFilter(true, false);
            }
        };
        texture.setFilter(true, false);
        return texture;
    }

    // White with an alpha reads the same as ARGB and as the ABGR this version's images take.
    private static void write(NativeImage image, int x, int y, int argb) {
        image.setPixelRGBA(x, y, argb);
    }
    //?}
}
