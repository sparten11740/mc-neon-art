package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The library panel's pictures: a one-block design painted whole in its square; a wider one made smaller by its width
 * in blocks and centered, the rest of its square clear, each texel the mean of those it stands for; four to a row.
 */
class LibraryIconsTest {
    private static final Design ONE = Design.blank(1, 1)
        .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(2, 8), Point.sharp(14, 8))));
    private static final Design WIDE = Design.blank(2, 1)
        .withTube(Tube.open(0x2D6BFF, List.of(Point.sharp(2, 8), Point.sharp(30, 8))));

    @Test
    void aOneBlockDesignIsPaintedWholeAndAWiderOneSmallerAndCentered() {
        LibraryIcons icons = LibraryIcons.of(List.of(ONE, WIDE, ONE, ONE, WIDE));
        assertEquals(4 * 64, icons.width());
        assertEquals(2 * 64, icons.height(), "five, four to a row");
        int[] one = Raster.of(ONE).pixels();
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                assertEquals(one[y * 64 + x], icons.pixels()[y * icons.width() + x]);
            }
        }
        int[] wide = Raster.of(WIDE).pixels();
        int[] painted = icons.pixels();
        int u = LibraryIcons.u(1);
        assertEquals(0, painted[15 * icons.width() + u + 30], "clear above the picture");
        assertEquals(0, painted[48 * icons.width() + u + 30], "and under it");
        assertNotEquals(0, painted[16 * icons.width() + u + 30]);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                assertEquals(mean(wide, 128, 2 * x, 2 * y), painted[(16 + y) * icons.width() + u + x],
                    "the mean of the two by two it stands for at " + x + ", " + y);
            }
        }
        assertEquals(64, LibraryIcons.v(4));
        assertEquals(new DesignerLayout.Box(u, 16, 64, 32), LibraryIcons.painted(1, 2, 1), "the texels it is in");
    }

    // The mean of the two by two texels of a picture so wide from a top left, each of A, R, G and B alike.
    private static int mean(int[] picture, int width, int x0, int y0) {
        int mean = 0;
        for (int shift = 24; shift >= 0; shift -= 8) {
            int sum = 0;
            for (int at : new int[] {y0 * width + x0, y0 * width + x0 + 1, (y0 + 1) * width + x0,
                (y0 + 1) * width + x0 + 1}) {
                sum += (picture[at] >>> shift) & 0xFF;
            }
            mean |= sum / 4 << shift;
        }
        return mean;
    }
}
