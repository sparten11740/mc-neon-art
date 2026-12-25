package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.effects.rules.EffectSteps;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.PicturedGlow;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Picture;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A glow picture's texture is made the first time a picture alike is drawn, shared by every picture alike, and let go
 * once none drawn lately shows on it, its name then taken by the next texture made. A picture drawn in steps has one
 * texture holding them all, a tile a step, made within a budget of texels a tick and bytes held.
 */
class GlowPicturesTest {
    private final List<String> made = new ArrayList<>();
    private final Map<String, byte[]> texels = new HashMap<>();
    private final Map<String, int[]> sizes = new HashMap<>();
    private final List<String> smoothed = new ArrayList<>();
    private final List<String> released = new ArrayList<>();
    private final GlowPictures.Textures recorded = new GlowPictures.Textures() {
        @Override
        public void make(ResourceLocation id, int width, int height, byte[] alpha, boolean smooth) {
            made.add(id.getPath());
            if (smooth) {
                smoothed.add(id.getPath());
            }
            texels.put(id.getPath(), alpha);
            sizes.put(id.getPath(), new int[] {width, height});
        }

        @Override
        public void release(ResourceLocation id) {
            released.add(id.getPath());
        }
    };
    private final GlowPictures pictures = new GlowPictures(recorded, Long.MAX_VALUE, Long.MAX_VALUE);

    /** Signs of one design glow alike, on one texture; another design's glow on its own. */
    @Test
    void picturesAlikeShareOneTexture() {
        ResourceLocation one = pictures.of(bar(28));
        assertEquals(one, pictures.of(bar(28)), "a picture alike, of another sign's mesh");
        assertNotEquals(one, pictures.of(bar(20)), "another alpha");
        assertEquals(List.of("glow/0", "glow/1"), made);
        assertEquals(2, pictures.held());
    }

    /** A picture in pixels is drawn unsmoothed, on a texture of its own though a smooth one's alpha is the same. */
    @Test
    void aPictureInPixelsIsNotSmoothed() {
        Picture smooth = bar(28);
        Picture pixels = new Picture(smooth.tube(), smooth.color(), smooth.left(), smooth.bottom(), smooth.step(),
            smooth.across(), smooth.up(), smooth.alpha(), smooth.at(), true);
        assertNotEquals(pictures.of(smooth), pictures.of(pixels));
        assertEquals(List.of("glow/0", "glow/1"), made);
        assertEquals(List.of("glow/0"), smoothed);
    }

    /**
     * A texture is let go at the first sweep after no picture showing on it has been drawn for 10 seconds, past the
     * slowest write-on's cycle; while any picture alike is still drawn it is kept.
     */
    @Test
    void aTextureIsLetGoOnceNoPictureDrawnLatelyShowsOnIt() {
        Picture kept = bar(28);
        Picture gone = bar(28);
        Picture alone = bar(20);
        pictures.of(kept);
        pictures.of(gone);
        pictures.of(alone);
        for (int tick = 1; tick < 220; tick++) {
            pictures.tick();
            pictures.of(kept);
            assertEquals(List.of(), released, "none undrawn past 10 seconds at the sweep of tick " + tick);
        }
        pictures.tick();
        assertEquals(List.of("glow/1"), released, "the picture alone undrawn 11 seconds; the shared one still drawn");
        assertEquals(1, pictures.held());
    }

    /** The name of a texture let go is taken by the next made, so the names stay as few as the textures held. */
    @Test
    void aTextureLetGoFreesItsName() {
        pictures.of(bar(28));
        pictures.of(bar(20));
        for (int tick = 0; tick < 220; tick++) {
            pictures.tick();
        }
        assertEquals(List.of("glow/0", "glow/1"), released.stream().sorted().toList());
        pictures.of(bar(12));
        pictures.of(bar(16));
        pictures.of(bar(24));
        assertEquals(List.of("glow/0", "glow/1", "glow/0", "glow/1", "glow/2"), made);
    }

    /**
     * A chasing bar's steps share one texture, made as any step is first asked for, each step on its own tile of it
     * holding that step's alpha inside a clear texel round it.
     */
    @Test
    void aPicturesStepsShareOneTextureATileAStep() {
        PicturedGlow halo = moving(Effect.CHASE, 28);
        Picture bar = halo.pictures().get(0);
        GlowPictures.Tile first = pictures.stepOf(halo, 0, 0);
        GlowPictures.Tile fifth = pictures.stepOf(halo, 0, 5);
        assertEquals(List.of("glow/0"), made);
        assertEquals(first.id(), fifth.id());
        int[] size = sizes.get("glow/0");
        int columns = Math.round(1 / first.area().width());
        int rows = Math.round(1 / first.area().height());
        assertEquals(List.of(columns * (bar.across() + 2), rows * (bar.up() + 2)), List.of(size[0], size[1]));
        assertTrue(columns * rows >= EffectSteps.CHASE_STEPS && columns * (rows - 1) < EffectSteps.CHASE_STEPS);
        for (int step : new int[] {0, 5, EffectSteps.CHASE_STEPS - 1}) {
            GlowPictures.Tile tile = pictures.stepOf(halo, 0, step);
            int left = Math.round(tile.area().left() * size[0]);
            int top = Math.round(tile.area().top() * size[1]);
            assertEquals(List.of(step % columns * (bar.across() + 2), step / columns * (bar.up() + 2)),
                List.of(left, top), "step " + step + "'s tile");
            byte[] alpha = halo.stepAlpha(0, step);
            for (int j = 0; j < bar.up(); j++) {
                for (int i = 0; i < bar.across(); i++) {
                    int[] at = GlowPictures.texel(bar.up(), i, j);
                    assertEquals(alpha[j * bar.across() + i], texels.get("glow/0")[(top + at[1]) * size[0] + left
                        + at[0]], "step " + step + ", point " + i + "," + j);
                }
            }
            assertEquals(0, texels.get("glow/0")[top * size[0] + left], "clear round it");
        }
    }

    /** A step no point of which glows, as write-on's first, is drawn on nothing; its last, written, on its tile. */
    @Test
    void aClearStepIsDrawnOnNothing() {
        PicturedGlow halo = moving(Effect.WRITE_ON, 28);
        assertNull(pictures.stepOf(halo, 0, 0));
        assertNotNull(pictures.stepOf(halo, 0, halo.steps(0) - 1));
    }

    /**
     * Two signs of one design share one texture of steps, kept while either is still drawn, let go 10 seconds after
     * neither is.
     */
    @Test
    void picturesWithStepsAlikeShareOneTexture() {
        PicturedGlow one = moving(Effect.CHASE, 28);
        PicturedGlow another = moving(Effect.CHASE, 28);
        assertEquals(pictures.stepOf(one, 0, 3).id(), pictures.stepOf(another, 0, 5).id());
        assertEquals(List.of("glow/0"), made);
        for (int tick = 0; tick < 220; tick++) {
            pictures.tick();
            pictures.stepOf(another, 0, tick % EffectSteps.CHASE_STEPS);
        }
        assertEquals(List.of(), released, "kept while the other sign is drawn");
        for (int tick = 0; tick < 220; tick++) {
            pictures.tick();
        }
        assertEquals(List.of("glow/0"), released);
        assertEquals(0, pictures.stepBytes());
    }

    /**
     * A picture drawn whole for want of room this tick is drawn on the texture of its steps once another sign alike
     * has it made, sharing it.
     */
    @Test
    void aPictureDrawnWholeTakesTheTextureOfItsStepsOnceMade() {
        PicturedGlow first = moving(Effect.CHASE, 28);
        PicturedGlow waiting = moving(Effect.CHASE, 27);
        PicturedGlow maker = moving(Effect.CHASE, 27);
        GlowPictures pictures = new GlowPictures(recorded, Long.MAX_VALUE, 1);
        pictures.stepOf(first, 0, 1);
        assertEquals(GlowPictures.Area.WHOLE, pictures.stepOf(waiting, 0, 1).area(), "no room left this tick");
        pictures.tick();
        GlowPictures.Tile made = pictures.stepOf(maker, 0, 1);
        GlowPictures.Tile taken = pictures.stepOf(waiting, 0, 1);
        assertEquals(made, taken);
        assertNotEquals(GlowPictures.Area.WHOLE, taken.area());
        assertTrue(pictures.onSteps(waiting, 0));
    }

    /**
     * Textures of steps of five bars of other lengths are made two a tick here, the third drawn whole on its own
     * texture till the next, and held four at once, the fifth drawn whole till one is let go, 10 seconds after nothing
     * asked for its steps; asked for at any step, one is kept. A name let go is taken by the next made.
     */
    @Test
    void texturesOfStepsAreMadeWithinTheirBudget() {
        List<PicturedGlow> halos = Stream.of(28, 27, 26, 25, 24).map(length -> moving(Effect.CHASE, length)).toList();
        long[] texels = new long[halos.size()];
        GlowPictures probe = new GlowPictures(recorded, Long.MAX_VALUE, Long.MAX_VALUE);
        for (int each = 0; each < texels.length; each++) {
            int[] size = sizes.get(probe.stepOf(halos.get(each), 0, 1).id().getPath());
            texels[each] = (long) size[0] * size[1];
        }
        made.clear();
        GlowPictures pictures = new GlowPictures(recorded, 8 * (texels[0] + texels[1] + texels[2] + texels[3]),
            texels[0] + texels[1]);
        assertNotEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(0), 0, 1).area());
        assertNotEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(1), 0, 1).area());
        assertEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(2), 0, 1).area(), "no room left this tick");
        pictures.tick();
        assertNotEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(2), 0, 1).area());
        assertNotEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(3), 0, 1).area());
        pictures.tick();
        assertEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(4), 0, 1).area(), "four held, the most bytes");
        assertEquals(List.of("glow/0", "glow/1", "glow/2", "glow/3", "glow/4", "glow/5"), made, "two drawn whole");
        for (int tick = 0; tick < 220; tick++) {
            pictures.tick();
            pictures.stepOf(halos.get(0), 0, tick % EffectSteps.CHASE_STEPS);
        }
        assertEquals(1, pictures.held(), "the one asked for at every step kept");
        assertEquals(8 * texels[0], pictures.stepBytes(), "8 bytes a texel");
        assertEquals(List.of("glow/1", "glow/2", "glow/3", "glow/4", "glow/5"), released.stream().sorted().toList());
        assertNotEquals(GlowPictures.Area.WHOLE, pictures.stepOf(halos.get(4), 0, 1).area(), "room again");
        assertEquals("glow/1", made.get(made.size() - 1), "on the first name let go");
    }

    /**
     * A steady tube's picture is drawn whole at full strength, a pulsing one's whole as bright as its tube, a chasing
     * one's on its step's tile, bright as the tile has it; none where the sign is dark, or a writing tube's at its
     * start; and whole at full strength where every tube is lit whole, whatever its effect.
     */
    @Test
    void aPictureIsShownWhereAndAsBrightAsItsTubeIs() {
        for (Effect whole : List.of(Effect.STEADY, Effect.PULSE)) {
            GlowPictures.Shown shown = pictures.shown(moving(whole, 28), 0, lit(whole, 28, 17));
            assertEquals(GlowPictures.Area.WHOLE, shown.tile().area(), whole + "");
            assertEquals(lit(whole, 28, 17).of(0, 0), shown.strength(), whole + "");
        }
        PicturedGlow chase = moving(Effect.CHASE, 28);
        GlowPictures.Shown shown = pictures.shown(chase, 0, lit(Effect.CHASE, 28, 3));
        assertEquals(pictures.stepOf(chase, 0, lit(Effect.CHASE, 28, 3).step(0)), shown.tile());
        assertEquals(1, shown.strength());
        assertNull(pictures.shown(chase, 0, Brightness.DARK));
        assertNull(pictures.shown(moving(Effect.WRITE_ON, 28), 0, lit(Effect.WRITE_ON, 28, 0)), "nothing written");
        assertEquals(new GlowPictures.Shown(new GlowPictures.Tile(pictures.of(chase.pictures().get(0)),
            GlowPictures.Area.WHOLE), 1), pictures.shown(chase, 0, Brightness.STEADY), "lit whole");
    }

    /**
     * With no room for its steps a chasing tube's picture is drawn whole, between its dimmest and its brightest, and a
     * writing one's not until it is written.
     */
    @Test
    void aPictureWithoutRoomForItsStepsIsShownWhole() {
        GlowPictures full = new GlowPictures(recorded, 0, Long.MAX_VALUE);
        GlowPictures.Shown chase = full.shown(moving(Effect.CHASE, 28), 0, lit(Effect.CHASE, 28, 3));
        assertEquals(GlowPictures.Area.WHOLE, chase.tile().area());
        assertTrue(chase.strength() > Effects.CHASE_LOW && chase.strength() < 1, "as bright as on the whole");
        PicturedGlow writing = moving(Effect.WRITE_ON, 28);
        assertNull(full.shown(writing, 0, lit(Effect.WRITE_ON, 28, Effects.WRITING / 2)), "half written");
        assertEquals(1, full.shown(writing, 0, lit(Effect.WRITE_ON, 28, Effects.WRITING + 1)).strength(), "written");
    }

    // How bright a short bar with an effect is at a tick.
    private static Brightness lit(Effect effect, int length, long tick) {
        TubeMesh mesh = mesh(effect, length);
        return Brightness.at(mesh.animations(), mesh.lengths(), tick, 0, 0);
    }

    // A fresh picture of a short pink bar so many points long, from its own mesh.
    private static Picture bar(int length) {
        return TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(4 + length, 8))))).picturedGlow().pictures().get(0);
    }

    // The halo pictures of a short pink bar so many points long with an effect, from its own mesh.
    private static PicturedGlow moving(Effect effect, int length) {
        return mesh(effect, length).picturedGlow();
    }

    private static TubeMesh mesh(Effect effect, int length) {
        return TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(4 + length, 8))).withEffect(effect)));
    }
}
