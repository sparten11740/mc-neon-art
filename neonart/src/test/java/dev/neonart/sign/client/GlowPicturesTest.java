package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Picture;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * A glow picture's texture is made the first time a picture alike is drawn, shared by every picture alike, and let go
 * once none drawn lately shows on it, its name then taken by the next texture made.
 */
class GlowPicturesTest {
    private final List<String> made = new ArrayList<>();
    private final List<String> released = new ArrayList<>();
    private final GlowPictures pictures = new GlowPictures(new GlowPictures.Textures() {
        @Override
        public void make(ResourceLocation id, int across, int up, byte[] alpha) {
            made.add(id.getPath());
        }

        @Override
        public void release(ResourceLocation id) {
            released.add(id.getPath());
        }
    });

    /** Signs of one design glow alike, on one texture; another design's glow on its own. */
    @Test
    void picturesAlikeShareOneTexture() {
        ResourceLocation one = pictures.of(bar(28));
        assertEquals(one, pictures.of(bar(28)), "a picture alike, of another sign's mesh");
        assertNotEquals(one, pictures.of(bar(20)), "another alpha");
        assertEquals(List.of("glow/0", "glow/1"), made);
        assertEquals(2, pictures.held());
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

    // A fresh picture of a short pink bar so many points long, from its own mesh.
    private static Picture bar(int length) {
        return TubeMesh.of(Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
            Point.sharp(4 + length, 8))))).pictures().getFirst();
    }
}
