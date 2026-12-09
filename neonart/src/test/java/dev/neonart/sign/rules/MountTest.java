package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.sign.rules.Mount.Hold;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Which cells each mount holds a sign by, and from where; saved by name; which mounts show both sides. */
class MountTest {
    /** The cells of a sign of a size its mount holds, each with where it is held from, row by row. */
    private static Map<Cell, Hold> held(Mount mount, int width, int height) {
        Map<Cell, Hold> held = new LinkedHashMap<>();
        for (Cell cell : SignCells.cells(width, height)) {
            Hold hold = mount.hold(cell, width, height);
            if (hold != null) {
                held.put(cell, hold);
            }
        }
        return held;
    }

    @Test
    void aWallHoldsEveryCellFromBehind() {
        Map<Cell, Hold> held = held(Mount.WALL, 3, 2);
        assertEquals(6, held.size());
        assertTrue(held.values().stream().allMatch(hold -> hold == Hold.BEHIND));
    }

    @Test
    void aBracketHoldsTheColumnAgainstItsWall() {
        assertEquals(Map.of(new Cell(0, 0), Hold.LEFT, new Cell(0, 1), Hold.LEFT, new Cell(0, 2), Hold.LEFT),
            held(Mount.BRACKET_LEFT, 4, 3));
        assertEquals(Map.of(new Cell(3, 0), Hold.RIGHT, new Cell(3, 1), Hold.RIGHT, new Cell(3, 2), Hold.RIGHT),
            held(Mount.BRACKET_RIGHT, 4, 3));
        assertEquals(Map.of(new Cell(0, 0), Hold.RIGHT), held(Mount.BRACKET_RIGHT, 1, 1), "one column, the wall's");
    }

    @Test
    void chainsHoldTheTwoTopCornersFromAbove() {
        assertEquals(Map.of(new Cell(0, 2), Hold.ABOVE, new Cell(3, 2), Hold.ABOVE), held(Mount.HANGING, 4, 3));
        assertEquals(Map.of(new Cell(0, 0), Hold.ABOVE), held(Mount.HANGING, 1, 1), "a one-block sign by itself");
    }

    @Test
    void aPostOrBaseHoldsTheBottomMiddleCellFromBelow() {
        assertEquals(Map.of(new Cell(2, 0), Hold.BELOW), held(Mount.POST, 5, 2));
        assertEquals(Map.of(new Cell(3, 0), Hold.BELOW), held(Mount.BASE, 8, 6), "the clicked cell's column");
        assertEquals(Map.of(new Cell(0, 0), Hold.BELOW), held(Mount.BASE, 2, 1), "lower left of an even middle");
    }

    @Test
    void wallsHoldByAWholeFaceTheBlocksOverAndUnderByTheirMiddle() {
        assertFalse(Hold.BEHIND.middle());
        assertFalse(Hold.LEFT.middle());
        assertFalse(Hold.RIGHT.middle());
        assertTrue(Hold.ABOVE.middle());
        assertTrue(Hold.BELOW.middle());
    }

    @Test
    void savedByNameAndAnUnknownNameLoadsAsTheWall() {
        for (Mount mount : Mount.values()) {
            assertEquals(mount, Mount.byId(mount.id()));
        }
        assertEquals(Mount.WALL, Mount.byId(null), "a sign saved before mounts");
        assertEquals(Mount.WALL, Mount.byId("rooftop"), "a mount from a later version");
    }

    @Test
    void onlyTheWallShowsOneSide() {
        for (Mount mount : Mount.values()) {
            assertEquals(mount != Mount.WALL, mount.twoSided(), mount.id());
        }
    }
}
