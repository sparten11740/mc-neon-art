package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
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

    /** The cell placed in front of the face clicked is one its mount holds, so the support clicked holds it. */
    @Test
    void theCellInFrontOfTheFaceClickedIsHeldByWhatWasClicked() {
        assertEquals(new Cell(1, 1), Mount.WALL.clicked(4, 3), "a wall's: the middle");
        assertEquals(new Cell(0, 1), Mount.BRACKET_LEFT.clicked(4, 3));
        assertEquals(new Cell(3, 1), Mount.BRACKET_RIGHT.clicked(4, 3));
        assertEquals(new Cell(1, 2), Mount.HANGING.clicked(4, 3), "the top row's");
        assertEquals(new Cell(1, 0), Mount.POST.clicked(4, 3), "the bottom row's");
        assertEquals(new Cell(1, 0), Mount.BASE.clicked(4, 3));
        assertEquals(new Cell(1, 1), Mount.GLASS.clicked(4, 3), "in glass: the middle, in the glass clicked");
        assertEquals(new Cell(1, 1), Mount.ON_PANE.clicked(4, 3), "against a pane: the middle");
        assertEquals(new Cell(1, 1), Mount.BEHIND_PANE.clicked(4, 3), "the middle, behind the pane clicked");
        for (Mount mount : Mount.values()) {
            if (mount != Mount.HANGING && mount != Mount.GLASS) {
                assertTrue(mount.hold(mount.clicked(4, 3), 4, 3) != null, mount + " holds the cell clicked");
            }
        }
    }

    /** A pane holds every cell of the sign against it, from behind before it, from the front behind it. */
    @Test
    void aPaneHoldsEveryCellFromItsSideOfTheSign() {
        Map<Cell, Hold> before = held(Mount.ON_PANE, 4, 2);
        assertEquals(8, before.size());
        assertTrue(before.values().stream().allMatch(hold -> hold == Hold.PANE_BEHIND));
        Map<Cell, Hold> behind = held(Mount.BEHIND_PANE, 4, 2);
        assertEquals(8, behind.size());
        assertTrue(behind.values().stream().allMatch(hold -> hold == Hold.PANE_BEFORE));
    }

    /**
     * Against a pane, whose face lies seven pixels past the sign's own blocks, a sign's slab touches the glass; any
     * other sign is drawn where its blocks are. How one against a pane is drawn, SignDrawingTest measures.
     */
    @Test
    void againstAPaneASignsSlabTouchesTheGlassAndAnyOtherIsDrawnInItsBlocks() {
        assertEquals(new Slab(-7, -1), Mount.ON_PANE.slab());
        assertEquals(new Slab(17, 23), Mount.BEHIND_PANE.slab());
        for (Mount mount : Mount.values()) {
            for (Backing backing : Backing.values()) {
                assertTrue(mount == Mount.ON_PANE || mount == Mount.BEHIND_PANE || mount.shift(backing) == 0,
                    mount + " " + backing);
            }
        }
    }

    /** Mobs walk past a sign on a wall or against a pane, never through one across its blocks' middle. */
    @Test
    void onlyAWallsOrAPanesSignLeavesItsBlocksMiddleFree() {
        for (Mount mount : Mount.values()) {
            boolean past = mount == Mount.WALL || mount == Mount.ON_PANE || mount == Mount.BEHIND_PANE;
            assertEquals(!past, mount.slab().acrossMiddle(), mount.id());
        }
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

    /** A sign inside glass is held by none of its cells: each stands where the glass stood. */
    @Test
    void glassHoldsNoCellFromAnywhere() {
        assertEquals(Map.of(), held(Mount.GLASS, 4, 3));
        assertTrue(Mount.GLASS.twoSided(), "seen from both sides");
    }
}
