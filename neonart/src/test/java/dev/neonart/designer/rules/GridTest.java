package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The designer's grid on the screen: the largest whole scale that fits, however large, one at the least, centered;
 * the design's pixels counted up from its bottom and the screen's down from its top, each found from the other.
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

    /** A mark held inside the grid stays where it is within it, and stops so far inside its sides past them. */
    @Test
    void aPlaceIsHeldSoFarInsideTheGrid() {
        Grid grid = Grid.fit(Design.blank(2, 1), 10, 20, 300, 200);
        assertEquals(List.of(19, 100, 301), List.of(grid.heldAcross(0, 3), grid.heldAcross(100, 3),
            grid.heldAcross(400, 3)), "16 to 304 across, held 3 inside");
        assertEquals(List.of(51, 100, 189), List.of(grid.heldDown(0, 3), grid.heldDown(100, 3), grid.heldDown(400, 3)),
            "48 to 192 down, held 3 inside");
    }

    @Test
    void theScaleFillsAWideRoomAndIsOneAtTheLeast() {
        Grid wide = Grid.fit(Design.blank(2, 1), 71, 35, 682, 410);
        assertEquals(21, wide.scale(), "682 / 32 across, the stage at GUI scale 2, not held to 12");
        assertEquals(672, wide.width(), "the stage's width filled but for its odd units");
        assertEquals(62, Grid.fit(Design.blank(1, 1), 0, 0, 1000, 1000).scale(), "a block in a large room");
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
