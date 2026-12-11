package dev.neonart.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Tubes copied as text on the clipboard, and what text reads back as a clip. */
class DesignClipsTest {
    // Two tubes on a 2×1 sign: a sharp-cornered loop, bold, blinking half a cycle late at double speed, in a color off
    // the palette; and an open smooth stroke, steady.
    private static final Design TWO_TUBES = Design.blank(2, 1).withTubes(List.of(
        new Tube(List.of(Point.sharp(2, 2), Point.sharp(10, 2), Point.sharp(10, 10)), true, 0x123456, Thickness.BOLD,
            Effect.BLINK, new Timing(6, Speed.FAST)),
        Tube.open(0xFF00AA, List.of(Point.smooth(14, 4), Point.smooth(20, 12), Point.smooth(28, 6)))));

    @Test
    void aClipReadsBackAsTheDesignCopiedFromAnywhereInTheText() {
        String clip = DesignClips.clip(TWO_TUBES);
        assertTrue(clip.startsWith(DesignClips.PREFIX) && !clip.contains("\n") && !clip.contains(" "), clip);
        assertEquals(Optional.of(TWO_TUBES), DesignClips.unclip(clip));
        assertEquals(Optional.of(TWO_TUBES), DesignClips.unclip("Here, try my arrow: `" + clip + "` (2×1)"));
        assertEquals(Optional.of(TWO_TUBES), DesignClips.unclip("\"" + clip + "\"\n"));
    }

    @Test
    void textHoldingNoClipReadsAsNone() {
        assertEquals(Optional.empty(), DesignClips.unclip(null));
        assertEquals(Optional.empty(), DesignClips.unclip(""));
        assertEquals(Optional.empty(), DesignClips.unclip("OPEN 24 hours"));
        assertEquals(Optional.empty(), DesignClips.unclip(DesignClips.PREFIX));
        assertEquals(Optional.empty(), DesignClips.unclip(DesignClips.PREFIX + "!!!!"));
        assertEquals(Optional.empty(), DesignClips.unclip("neonart:2:" + DesignClips.clip(TWO_TUBES).substring(10)));
    }

    @Test
    void aClipCutShortOrNotJsonReadsAsNone() {
        String clip = DesignClips.clip(TWO_TUBES);
        assertEquals(Optional.empty(), DesignClips.unclip(clip.substring(0, clip.length() / 2)));
        assertEquals(Optional.empty(), DesignClips.unclip(DesignClips.wrapped("not json {")));
        assertEquals(Optional.empty(), DesignClips.unclip(DesignClips.wrapped("[1, 2, 3]")));
    }

    @Test
    void aClipTheCodecRefusesReadsAsNone() {
        JsonObject json = DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, TWO_TUBES).getOrThrow().getAsJsonObject();
        json.addProperty("width", 1);
        assertEquals(Optional.empty(), DesignClips.unclip(DesignClips.wrapped(json.toString())), "tubes off its grid");
        json.addProperty("width", 99);
        assertEquals(Optional.empty(), DesignClips.unclip(DesignClips.wrapped(json.toString())), "past the area");
    }

    @Test
    void tooMuchTextOrTooMuchInflatedReadsAsNone() {
        String clip = DesignClips.clip(TWO_TUBES);
        String padded = "x".repeat(DesignClips.MOST_CHARACTERS) + clip;
        assertEquals(Optional.empty(), DesignClips.unclip(padded), "past the text read");
        String json = DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, TWO_TUBES).getOrThrow().toString();
        String inflating = DesignClips.wrapped(" ".repeat(DesignClips.MOST_INFLATED) + json);
        assertEquals(Optional.of(TWO_TUBES), DesignClips.unclip(DesignClips.wrapped(" ".repeat(1000) + json)));
        assertTrue(inflating.length() < DesignClips.MOST_CHARACTERS, "a small clip " + inflating.length());
        assertEquals(Optional.empty(), DesignClips.unclip(inflating), "inflating past the most");
    }
}
