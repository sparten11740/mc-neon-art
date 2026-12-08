package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import org.junit.jupiter.api.Test;

/**
 * The designer's grid on the screen: the largest scale that fits, held to its most and least, centered; the design's
 * pixels counted up from its bottom and the screen's down from its top, each found from the other.
 */
class GridTest {
    @Test
    void theLargestScaleThatFitsIsCentered() {
        Grid grid = Grid.fit(Design.blank(2, 1), 10, 20, 300, 200);
        assertEquals(9, grid.scale(), "300 / 32 across is less than 200 / 16 up");
        assertEquals(288, grid.width());
        assertEquals(144, grid.height());
        assertEquals(16, grid.left());
        assertEquals(48, grid.top());
    }

    @Test
    void theScaleIsHeldToItsMostAndLeast() {
        assertEquals(Grid.MOST_SCALE, Grid.fit(Design.blank(1, 1), 0, 0, 1000, 1000).scale());
        assertEquals(1, Grid.fit(Design.blank(8, 3), 0, 0, 40, 20).scale());
    }

    @Test
    void pixelsCountUpFromTheBottomAndBack() {
        Grid grid = Grid.fit(Design.blank(2, 1), 10, 20, 300, 200);
        assertEquals(0, grid.pixelX(16), 1e-9);
        assertEquals(16, grid.pixelY(48), 1e-9, "the top of the screen's grid is the design's top");
        assertEquals(0, grid.pixelY(48 + 144), 1e-9);
        assertEquals(4, grid.pixelX(grid.screenX(4)), 1e-9);
        assertEquals(12, grid.pixelY(grid.screenY(12)), 1e-9);
    }

    @Test
    void aPlaceIsOnTheGridOrWithinItsMargin() {
        Grid grid = Grid.fit(Design.blank(2, 1), 10, 20, 300, 200);
        assertTrue(grid.contains(16, 48, 0));
        assertFalse(grid.contains(12, 48, 0));
        assertTrue(grid.contains(12, 48, 4));
        assertFalse(grid.contains(16, 48 + 144 + 5, 4));
    }
}
