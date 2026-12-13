package dev.neonart.sign.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.neonart.mc.Mc;
import dev.neonart.tube.rules.TubeMesh;
import java.util.Arrays;
import java.util.BitSet;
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
 * The textures the glow's pictures are drawn on ({@link TubeMesh.Picture}): one made as a picture is first
 * drawn, shared by every picture alike, as signs of one design glow alike, and let go once no picture drawn in the last
 * 10 seconds shows on it, past the slowest cycle of write-on, whose steps each show once a cycle ({@link
 * dev.neonart.effects.rules.EffectSteps}), its name then free for the next made. Each holds its picture's alpha in
 * white, its color left to the quad it is drawn on, with a clear texel round it, and is drawn smoothed between its
 * texels (linear, clamped to its edge from 1.21.11, no mipmaps), so a quad from its first texel's middle to its last
 * shows the picture as the cells of its grid did. Render thread only.
 */
public final class GlowPictures {
    // Client ticks between two sweeps, and how long a picture no frame drew keeps its texture.
    private static final int SWEEP_EVERY = 20;
    private static final int HELD_UNDRAWN = 200;
    private static final GlowPictures GAME = new GlowPictures(new GameTextures());
    private final Textures textures;
    // Each picture drawn lately, by itself, with its texture; each texture, by the alpha it holds; the names in use.
    private final Map<TubeMesh.Picture, Shown> shown = new IdentityHashMap<>();
    private final Map<Alpha, Made> made = new HashMap<>();
    private final BitSet named = new BitSet();
    private long ticks;

    /** Where the textures are made, an alpha so many points across and up under a name, and let go. */
    interface Textures {
        void make(ResourceLocation id, int across, int up, byte[] alpha);

        void release(ResourceLocation id);
    }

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

    /** A texture made for an alpha, by its name and its number, and how many pictures drawn lately show on it. */
    private static final class Made {
        private final Alpha alpha;
        private final int number;
        private final ResourceLocation id;
        private int pictures;

        Made(Alpha alpha, int number, ResourceLocation id) {
            this.alpha = alpha;
            this.number = number;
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

    GlowPictures(Textures textures) {
        this.textures = textures;
    }

    /** The texture a picture is drawn on, made and uploaded the first time any picture alike is drawn; marked drawn. */
    public static ResourceLocation texture(TubeMesh.Picture picture) {
        return GAME.of(picture);
    }

    /** After each client tick: once a second, the textures let go that no picture drawn in 10 seconds shows on. */
    public static void clientTick() {
        GAME.tick();
    }

    /** How many textures are made and not yet let go, for the play tests. */
    public static int live() {
        return GAME.held();
    }

    /**
     * Where a point of a picture so many points across and up lies on its texture, by how far across and up the grid
     * it lies: x and y in texels from the texture's upper left, inside the clear texel round them, its first row
     * lowest.
     */
    static int[] texel(int across, int up, int i, int j) {
        return new int[] {i + 1, up - j};
    }

    ResourceLocation of(TubeMesh.Picture picture) {
        Shown drawn = shown.get(picture);
        if (drawn == null) {
            Made texture = made.computeIfAbsent(Alpha.of(picture), this::made);
            texture.pictures++;
            drawn = new Shown(texture);
            shown.put(picture, drawn);
        }
        drawn.drawnAt = ticks;
        return drawn.made.id;
    }

    void tick() {
        ticks++;
        if (ticks % SWEEP_EVERY != 0) {
            return;
        }
        for (Iterator<Shown> each = shown.values().iterator(); each.hasNext();) {
            Shown drawn = each.next();
            if (ticks - drawn.drawnAt > HELD_UNDRAWN) {
                each.remove();
                released(drawn.made);
            }
        }
    }

    // How many textures are made and not yet let go.
    int held() {
        return made.size();
    }

    // One picture fewer shown on a texture: let go once none is, its name free again.
    private void released(Made texture) {
        texture.pictures--;
        if (texture.pictures == 0) {
            made.remove(texture.alpha);
            named.clear(texture.number);
            textures.release(texture.id);
        }
    }

    // A texture for an alpha under the first name free, so the names, and the render types made for each, stay as
    // few as the textures held at once.
    private Made made(Alpha alpha) {
        int number = named.nextClearBit(0);
        named.set(number);
        ResourceLocation id = Mc.id("glow/" + number);
        textures.make(id, alpha.across(), alpha.up(), alpha.alpha());
        return new Made(alpha, number, id);
    }

    /** The game's texture manager, each texture holding its alpha in white with a clear texel round it. */
    private static final class GameTextures implements Textures {
        @Override
        public void make(ResourceLocation id, int across, int up, byte[] alpha) {
            DynamicTexture texture = smoothed(id.getPath(), across + 2, up + 2);
            NativeImage image = texture.getPixels();
            for (int j = 0; j < up; j++) {
                for (int i = 0; i < across; i++) {
                    int[] texel = texel(across, up, i, j);
                    write(image, texel[0], texel[1], (alpha[j * across + i] & 0xFF) << 24 | 0xFFFFFF);
                }
            }
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }

        @Override
        public void release(ResourceLocation id) {
            Minecraft.getInstance().getTextureManager().release(id);
        }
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
