package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.tube.rules.TubeMesh.Detail;
import org.junit.jupiter.api.Test;

/** How plainly a sign is drawn for how large it shows: by the pixels its design's pixels span, held past each turn. */
class MeshDetailTest {
    // What a pixel of a 1080-pixel-tall window spans a block off at the game's default field of view of 70 degrees.
    private static final double SPAN = 2 * Math.tan(Math.toRadians(70) / 2) / 1080;

    /** Fine while a pixel of its design spans more than three quarters of one of the screen's; plainer below. */
    @Test
    void itTurnsPlainerAsItsPixelsShrink() {
        assertEquals(Detail.FINE, MeshDetail.of(2, Detail.FINE));
        assertEquals(Detail.FINE, MeshDetail.of(0.76, Detail.FINE));
        assertEquals(Detail.PLAIN, MeshDetail.of(0.75, Detail.FINE));
        assertEquals(Detail.PLAIN, MeshDetail.of(0.38, Detail.FINE));
        assertEquals(Detail.FLAT, MeshDetail.of(0.375, Detail.FINE));
        assertEquals(Detail.FLAT, MeshDetail.of(0.01, Detail.PLAIN));
    }

    /** It turns finer only once it shows a quarter larger than it turned plainer at, from either detail. */
    @Test
    void itTurnsFinerAQuarterPastWhereItTurnedPlainer() {
        assertEquals(Detail.PLAIN, MeshDetail.of(0.9, Detail.PLAIN), "within a quarter of three quarters");
        assertEquals(Detail.FINE, MeshDetail.of(0.94, Detail.PLAIN));
        assertEquals(Detail.FLAT, MeshDetail.of(0.46, Detail.FLAT), "within a quarter of three eighths");
        assertEquals(Detail.PLAIN, MeshDetail.of(0.47, Detail.FLAT));
        assertEquals(Detail.PLAIN, MeshDetail.of(0.9, Detail.FLAT), "still a quarter from it");
        assertEquals(Detail.FINE, MeshDetail.of(0.94, Detail.FLAT), "from the coarsest to fine at once");
        assertEquals(Detail.PLAIN, MeshDetail.of(0.4, Detail.PLAIN), "short of three eighths, held plain");
    }

    /**
     * On a 1080-pixel window at 70 degrees plain past about 64 blocks and flat past about 128; through a spyglass, its
     * field of view a tenth, fine out to ten times as far.
     */
    @Test
    void atTheDefaultViewItTurnsAboutWhereItsCellsGoUnderAPixel() {
        assertEquals(Detail.FINE, MeshDetail.of(MeshDetail.pixels(60, SPAN), Detail.FINE));
        assertEquals(Detail.PLAIN, MeshDetail.of(MeshDetail.pixels(70, SPAN), Detail.FINE));
        assertEquals(Detail.PLAIN, MeshDetail.of(MeshDetail.pixels(125, SPAN), Detail.FINE));
        assertEquals(Detail.FLAT, MeshDetail.of(MeshDetail.pixels(135, SPAN), Detail.FINE));
        double spyglass = 2 * Math.tan(Math.toRadians(7) / 2) / 1080;
        assertEquals(Detail.FINE, MeshDetail.of(MeshDetail.pixels(600, spyglass), Detail.FINE));
    }

    /** Coming from nearer, a sign turns to each plainer detail just past where it says, and is fine short of both. */
    @Test
    void itTurnsWhereItSays() {
        for (Detail detail : java.util.List.of(Detail.PLAIN, Detail.FLAT)) {
            double from = MeshDetail.from(detail, SPAN);
            assertEquals(detail, MeshDetail.of(MeshDetail.pixels(from * 1.001, SPAN), Detail.FINE));
            assertTrue(MeshDetail.of(MeshDetail.pixels(from * 0.999, SPAN), Detail.FINE).compareTo(detail) < 0);
        }
        assertEquals(0, MeshDetail.from(Detail.FINE, SPAN));
    }

    /** A sign the camera stands in shows as large as a pixel can. */
    @Test
    void upCloseItsPixelsAreAsLargeAsCanBe() {
        assertTrue(MeshDetail.pixels(0, SPAN) > 1e6);
        assertEquals(Detail.FINE, MeshDetail.of(MeshDetail.pixels(0, SPAN), Detail.FLAT));
    }
}
