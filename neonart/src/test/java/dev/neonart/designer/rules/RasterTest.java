package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeLook;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The designer's picture: a tube painted as it looks lit, its glow fading out, and painted again only within the boxes
 * of the tubes changed, which the texels a repaint writes are counted against rather than timed.
 */
class RasterTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final Tube LEFT = Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(10, 8)));
    private static final Tube RIGHT = Tube.open(PINK, List.of(Point.sharp(22, 8), Point.sharp(30, 8)));
    private static final Design BOTH = Design.blank(2, 1).withTubes(List.of(LEFT, RIGHT));

    // The texel nearest a place on the grid, in pixels, as ARGB.
    private static int at(Raster raster, Design design, double x, double y) {
        int tx = (int) Math.floor(x * Raster.SCALE);
        int ty = (int) Math.floor((design.pixelsUp() - y) * Raster.SCALE);
        return raster.pixels()[ty * raster.width() + tx];
    }

    private static double luma(int argb) {
        return 0.2126 * (argb >> 16 & 0xFF) + 0.7152 * (argb >> 8 & 0xFF) + 0.0722 * (argb & 0xFF);
    }

    @Test
    void aTubeIsPaintedBrightWithItsGlowAroundItOnTheWall() {
        Raster raster = Raster.of(BOTH);
        assertEquals(32 * Raster.SCALE, raster.width());
        assertEquals(16 * Raster.SCALE, raster.height());
        int middle = at(raster, BOTH, 6, 8);
        assertTrue(luma(middle) > luma(PINK), "the core, through the glass, brighter than the tube's color");
        int glow = at(raster, BOTH, 6, 10);
        assertTrue(luma(glow) > luma(Raster.WALL) && (glow >> 16 & 0xFF) > (glow & 0xFF), "pink glow on the wall");
        assertEquals(Raster.WALL, at(raster, BOTH, 6, 13), "the wall, past the glow's reach");
        assertEquals(Raster.WALL, at(raster, BOTH, 16, 8), "between the tubes");
    }

    @Test
    void theGlowFadesOutFromTheGlass() {
        Raster raster = Raster.of(BOTH);
        double near = luma(at(raster, BOTH, 6, 9.25));
        double mid = luma(at(raster, BOTH, 6, 10.25));
        double far = luma(at(raster, BOTH, 6, 11.25));
        assertTrue(near > mid && mid > far && far > luma(Raster.WALL), near + " > " + mid + " > " + far);
    }

    @Test
    void theBoardStandsBehindWhereTheDesignHasOne() {
        Design backed = BOTH.withBacking(Backing.BOARD);
        assertEquals(TubeLook.BOARD_COLOR, at(Raster.of(backed), backed, 16, 8));
    }

    /** One tube recolored: only its box painted again, the other tube's texels untouched, as if painted whole. */
    @Test
    void aRepaintWritesWithinTheChangedTubesBoxAlone() {
        Raster raster = Raster.of(BOTH);
        int[] before = raster.pixels().clone();
        Design recolored = BOTH.withTubes(List.of(LEFT, RIGHT.withColor(BLUE)));
        int written = raster.paint(recolored);
        double reach = 0.75 + TubeLook.GLOW;
        long box = Math.round(((8 + 2 * reach) * Raster.SCALE + 4) * (2 * reach * Raster.SCALE + 4));
        assertTrue(written > 0 && written <= box, written + " texels written, the box " + box);
        for (int y = 0; y < raster.height(); y++) {
            for (int x = 0; x < raster.width() / 2; x++) {
                assertEquals(before[y * raster.width() + x], raster.pixels()[y * raster.width() + x], "left half");
            }
        }
        assertArrayEquals(Raster.of(recolored).pixels(), raster.pixels(), "as painted whole");
    }

    @Test
    void aTubeTakenAwayIsPaintedOverWithTheWall() {
        Raster raster = Raster.of(BOTH);
        Design left = BOTH.withTubes(List.of(LEFT));
        raster.paint(left);
        assertArrayEquals(Raster.of(left).pixels(), raster.pixels());
        assertEquals(Raster.WALL, at(raster, left, 26, 8));
    }

    @Test
    void theSameDesignWritesNothingAndAnotherSizeOrBackingAll() {
        Raster raster = Raster.of(BOTH);
        assertEquals(0, raster.paint(Design.blank(2, 1).withTubes(List.of(LEFT, RIGHT))));
        assertEquals(raster.width() * raster.height(), raster.paint(BOTH.withBacking(Backing.BOARD)));
        assertEquals(64 * Raster.SCALE * 16 * Raster.SCALE, raster.paint(BOTH.resized(4, 1)));
    }
}
