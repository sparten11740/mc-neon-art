package dev.neonart.sign.client;

import dev.neonart.client.PaintedTexture;
import dev.neonart.design.rules.Effect;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.mc.Mc;
import dev.neonart.tube.rules.HaloPictures;
import dev.neonart.tube.rules.TubeMesh;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.OptionalInt;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * The textures the glow's pictures are drawn on ({@link TubeMesh.Picture}): one made as a picture is first drawn,
 * shared by every picture alike, as signs of one design glow alike; and for a picture drawn in steps of its tube's
 * cycle where its halo is drawn over a light renderer's light ({@link HaloPictures}), one holding every step, side by
 * side, made as any step of it is first drawn, shared by every picture whose steps are alike, within a budget of
 * texels made a tick and of bytes held at once, the picture drawn whole on its own texture until there is room. Each
 * is let go once nothing drawn in the last 10 seconds shows on it, past the slowest cycle of write-on, its name then
 * free for the next made. Each holds its picture's alpha, or each step's, in white, its color left to the quad it is
 * drawn on, with a clear texel round it, and is drawn smoothed between its texels (linear, clamped to its edge from
 * 1.21.11, no mipmaps), so a quad from its first texel's middle to its last shows the picture as the cells of its grid
 * did. Render thread only.
 */
public final class GlowPictures {
    // Client ticks between two sweeps, and how long a texture nothing drew keeps.
    private static final int SWEEP_EVERY = 20;
    private static final int HELD_UNDRAWN = 200;
    // The bytes a texel takes as the game holds a texture made so: 4 on the graphics card and 4 in the image kept.
    private static final int TEXEL_BYTES = 8;
    // The most bytes the textures of pictures drawn in steps hold at once, and the most texels of them made in a client
    // tick, past the first texture made in it.
    private static final long MOST_STEP_BYTES = 48L << 20;
    private static final long STEP_TEXELS_A_TICK = 256L << 10;
    // How many places along a tube its brightness on the whole is taken at.
    private static final int ALONG_SAMPLES = 16;
    private static final GlowPictures GAME = new GlowPictures(new GameTextures(), MOST_STEP_BYTES, STEP_TEXELS_A_TICK);
    private final Textures textures;
    private final long mostStepBytes;
    private final long stepTexelsATick;
    // Each picture drawn lately, by itself, with its texture; each texture, by the alpha it holds; the names in use.
    private final Map<TubeMesh.Picture, Lately> shown = new IdentityHashMap<>();
    private final Map<Alpha, Made> made = new HashMap<>();
    private final BitSet named = new BitSet();
    // Each halo's pictures drawn in steps lately, by its pictures' places; each texture of steps, by what its steps are
    // worked out from; and the bytes they hold.
    private final Map<HaloPictures, Stepped[]> stepped = new IdentityHashMap<>();
    private final Map<HaloPictures.StepsKey, Steps> steps = new HashMap<>();
    private long stepBytes;
    private long stepTexelsMade;
    private long ticks;

    /** Where the textures are made, so many texels across and up under a name, each texel's alpha, and let go. */
    interface Textures {
        /** A texture made: its texels' alpha, row by row from the top. */
        void make(ResourceLocation id, int width, int height, byte[] alpha);

        void release(ResourceLocation id);
    }

    /** Where on a texture a picture's texels lie: shares of it across and down from its upper left. */
    public record Area(float left, float top, float width, float height) {
        /** A whole texture. */
        public static final Area WHOLE = new Area(0, 0, 1, 1);
    }

    /** A texture a picture is drawn on, by its name, and the area of it holding the picture's texels. */
    public record Tile(ResourceLocation id, Area area) {
    }

    /** Where a picture is drawn now, and how bright there, from 0 to 1. */
    public record Shown(Tile tile, float strength) {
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
    private static final class Lately {
        private final Made made;
        private long drawnAt;

        Lately(Made made) {
            this.made = made;
        }
    }

    /**
     * A texture of a picture's steps, by what they are worked out from, its name and number, its steps' tiles so many
     * across in rows, the bytes it holds, which steps are clear, and how many pictures drawn lately show on it.
     */
    private static final class Steps {
        private final HaloPictures.StepsKey key;
        private final ResourceLocation id;
        private final int number;
        private final int columns;
        private final int rows;
        private final long bytes;
        private final boolean[] clear;
        private int pictures;

        Steps(HaloPictures.StepsKey key, ResourceLocation id, int number, int[] tiles, boolean[] clear) {
            this.key = key;
            this.id = id;
            this.number = number;
            this.columns = tiles[0];
            this.rows = tiles[1];
            this.bytes = (long) tiles[2] * TEXEL_BYTES;
            this.clear = clear;
        }
    }

    /**
     * A halo's picture drawn in steps lately: what its steps are worked out from, the texture of them it shows on,
     * none till one is made, and the tick a step of it was last asked for.
     */
    private static final class Stepped {
        private final HaloPictures.StepsKey key;
        @Nullable
        private Steps steps;
        private long drawnAt;

        Stepped(HaloPictures.StepsKey key) {
            this.key = key;
        }
    }

    /**
     * Textures made somewhere, within a budget of bytes the textures of steps hold at once and texels of them made a
     * tick.
     */
    GlowPictures(Textures textures, long mostStepBytes, long stepTexelsATick) {
        this.textures = textures;
        this.mostStepBytes = mostStepBytes;
        this.stepTexelsATick = stepTexelsATick;
    }

    /** The textures the game draws the glow on. */
    public static GlowPictures game() {
        return GAME;
    }

    /** The texture a picture is drawn on, made and uploaded the first time any picture alike is drawn; marked drawn. */
    public static ResourceLocation texture(TubeMesh.Picture picture) {
        return GAME.of(picture);
    }

    /**
     * Where a halo's picture, by its place, is drawn at a step of its tube's cycle: on the texture of its steps, made
     * the first time any step of a picture alike is asked for, in that step's tile; or, while there is no room for it
     * in this tick or in the budget, on its own texture whole; marked drawn. None where that step is clear.
     */
    @Nullable
    public static Tile step(HaloPictures halo, int p, int step) {
        return GAME.stepOf(halo, p, step);
    }

    /**
     * Whether a halo's picture, by its place, is drawn at a step of its tube's cycle ({@link #step}), as far as is
     * known without making anything: not where the texture of its steps is made and the step is clear.
     */
    public static boolean drawsStep(HaloPictures halo, int p, int step) {
        return GAME.drawsStepOf(halo, p, step);
    }

    /**
     * Whether a halo's picture, by its place, is drawn on the texture of its steps, now made; not where it is drawn
     * whole on its own texture till there is room for it.
     */
    public static boolean onSteps(HaloPictures halo, int p) {
        return GAME.onStepsOf(halo, p);
    }

    /** After each client tick: once a second, the textures let go that nothing drawn in 10 seconds shows on. */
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

    /**
     * Where and how bright a halo's picture, by its place, is drawn with its tubes so bright: whole, as bright as its
     * tubes; or on its tube's step's tile, its brightness there in the tile; or whole while there is no room for its
     * steps yet ({@link #unstepped}); or not at all, where it is dark or that step is clear.
     */
    @Nullable
    public Shown shown(HaloPictures halo, int p, Brightness lit) {
        int tube = halo.pictures().get(p).tube();
        boolean stepped = halo.steps(p) > 0;
        OptionalInt step = halo.drawnAt(p, stepped ? lit.step(tube) : -1);
        if (lit.dark() || step.isEmpty()) {
            return null;
        }
        Tile tile = stepped ? stepOf(halo, p, step.getAsInt())
            : new Tile(of(halo.pictures().get(p)), Area.WHOLE);
        float strength = lit.steady() || stepped && onStepsOf(halo, p) ? 1
            : stepped ? unstepped(lit, tube, halo.effect(p)) : lit.of(tube, 0);
        return tile == null || strength <= 0 ? null : new Shown(tile, strength);
    }

    // How bright a picture drawn in steps is drawn whole while there is no room for its steps yet: write-on's once its
    // tube is written, never ahead of its front; chase's, as bright as its tube is on the whole.
    private static float unstepped(Brightness lit, int tube, Effect effect) {
        if (effect == Effect.WRITE_ON) {
            return lit.of(tube, 1);
        }
        float sum = 0;
        for (int at = 0; at < ALONG_SAMPLES; at++) {
            sum += lit.of(tube, (at + 0.5F) / ALONG_SAMPLES);
        }
        return sum / ALONG_SAMPLES;
    }

    ResourceLocation of(TubeMesh.Picture picture) {
        Lately drawn = shown.get(picture);
        if (drawn == null) {
            Made texture = made.computeIfAbsent(Alpha.of(picture), this::made);
            texture.pictures++;
            drawn = new Lately(texture);
            shown.put(picture, drawn);
        }
        drawn.drawnAt = ticks;
        return drawn.made.id;
    }

    @Nullable
    Tile stepOf(HaloPictures halo, int p, int step) {
        Stepped[] each = stepped.computeIfAbsent(halo, asked -> new Stepped[asked.pictures().size()]);
        if (each[p] == null) {
            each[p] = new Stepped(halo.stepsKey(p));
        }
        Stepped drawn = each[p];
        drawn.drawnAt = ticks;
        if (drawn.steps == null) {
            drawn.steps = steps.get(drawn.key);
            drawn.steps = drawn.steps == null ? madeSteps(halo, p, drawn.key) : drawn.steps;
            if (drawn.steps == null) {
                return new Tile(of(halo.pictures().get(p)), Area.WHOLE);
            }
            drawn.steps.pictures++;
        }
        Steps on = drawn.steps;
        if (on.clear[step]) {
            return null;
        }
        float width = 1F / on.columns;
        float height = 1F / on.rows;
        return new Tile(on.id, new Area(step % on.columns * width, step / on.columns * height, width, height));
    }

    boolean drawsStepOf(HaloPictures halo, int p, int step) {
        Steps on = stepsOf(halo, p);
        return on == null || !on.clear[step];
    }

    boolean onStepsOf(HaloPictures halo, int p) {
        return stepsOf(halo, p) != null;
    }

    // The texture of steps a halo's picture shows on, none till one is made for it.
    @Nullable
    private Steps stepsOf(HaloPictures halo, int p) {
        Stepped[] each = stepped.get(halo);
        return each == null || each[p] == null ? null : each[p].steps;
    }

    void tick() {
        ticks++;
        stepTexelsMade = 0;
        if (ticks % SWEEP_EVERY != 0) {
            return;
        }
        for (Iterator<Lately> each = shown.values().iterator(); each.hasNext();) {
            Lately drawn = each.next();
            if (ticks - drawn.drawnAt > HELD_UNDRAWN) {
                each.remove();
                released(drawn.made);
            }
        }
        stepped.values().removeIf(this::sweptAll);
    }

    // How many textures are made and not yet let go.
    int held() {
        return made.size() + steps.size();
    }

    // The bytes the textures of steps hold.
    long stepBytes() {
        return stepBytes;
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

    // A halo's pictures drawn in steps let go that nothing drew in 10 seconds, each a picture fewer shown on its
    // texture of steps; whether none is left.
    private boolean sweptAll(Stepped[] each) {
        boolean none = true;
        for (int p = 0; p < each.length; p++) {
            each[p] = each[p] == null ? null : kept(each[p]);
            none &= each[p] == null;
        }
        return none;
    }

    // A picture drawn in steps, kept where drawn in the last 10 seconds, else let go: none.
    @Nullable
    private Stepped kept(Stepped drawn) {
        if (ticks - drawn.drawnAt <= HELD_UNDRAWN) {
            return drawn;
        }
        if (drawn.steps != null) {
            released(drawn.steps);
        }
        return null;
    }

    // One picture fewer shown on a texture of steps: let go once none is, its name free again.
    private void released(Steps texture) {
        texture.pictures--;
        if (texture.pictures == 0) {
            steps.remove(texture.key);
            stepBytes -= texture.bytes;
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
        byte[] texels = new byte[(alpha.across() + 2) * (alpha.up() + 2)];
        tile(texels, alpha.across() + 2, 0, 0, alpha.across(), alpha.up(), alpha.alpha());
        textures.make(id, alpha.across() + 2, alpha.up() + 2, texels);
        return new Made(alpha, number, id);
    }

    // A texture of a halo's picture's steps, by what they are worked out from, laid out about as wide as tall, kept for
    // pictures alike; none made where there is no room for it this tick, past the first made in it, or in the budget.
    @Nullable
    private Steps madeSteps(HaloPictures halo, int p, HaloPictures.StepsKey key) {
        TubeMesh.Picture picture = halo.pictures().get(p);
        int count = halo.steps(p);
        int across = picture.across() + 2;
        int up = picture.up() + 2;
        int columns = (int) Math.max(1, Math.min(count, Math.round(Math.sqrt((double) count * up / across))));
        int rows = (count + columns - 1) / columns;
        long texels = (long) columns * across * rows * up;
        boolean roomThisTick = stepTexelsMade == 0 || stepTexelsMade + texels <= stepTexelsATick;
        if (!roomThisTick || stepBytes + texels * TEXEL_BYTES > mostStepBytes) {
            return null;
        }
        byte[] alpha = new byte[(int) texels];
        boolean[] clear = new boolean[count];
        for (int step = 0; step < count; step++) {
            byte[] stepped = halo.stepAlpha(p, step);
            clear[step] = isClear(stepped);
            tile(alpha, columns * across, step % columns * across, step / columns * up, picture.across(),
                picture.up(), stepped);
        }
        int number = named.nextClearBit(0);
        named.set(number);
        ResourceLocation id = Mc.id("glow/" + number);
        textures.make(id, columns * across, rows * up, alpha);
        stepTexelsMade += texels;
        stepBytes += texels * TEXEL_BYTES;
        Steps made = new Steps(key, id, number, new int[] {columns, rows, (int) texels}, clear);
        steps.put(key, made);
        return made;
    }

    // Writes a picture's alpha, so many points across and up, into a texture so many texels wide as a tile from a
    // texel across and down, inside the tile's clear texel round it.
    private static void tile(byte[] texels, int width, int left, int top, int across, int up, byte[] alpha) {
        for (int j = 0; j < up; j++) {
            for (int i = 0; i < across; i++) {
                int[] texel = texel(across, up, i, j);
                texels[(top + texel[1]) * width + left + texel[0]] = alpha[j * across + i];
            }
        }
    }

    // Whether no point of an alpha glows.
    private static boolean isClear(byte[] alpha) {
        for (byte one : alpha) {
            if (one != 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * The game's texture manager, each texture holding its alpha in white, so smoothing between a texel glowing and
     * one clear fades it without darkening it.
     */
    private static final class GameTextures implements Textures {
        private final Map<ResourceLocation, PaintedTexture> held = new HashMap<>();

        @Override
        public void make(ResourceLocation id, int width, int height, byte[] alpha) {
            PaintedTexture texture = new PaintedTexture(id, width, height, true);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    texture.set(x, y, (alpha[y * width + x] & 0xFF) << 24 | 0xFFFFFF);
                }
            }
            texture.upload();
            held.put(id, texture);
        }

        @Override
        public void release(ResourceLocation id) {
            PaintedTexture texture = held.remove(id);
            if (texture != null) {
                texture.release();
            }
        }
    }
}
