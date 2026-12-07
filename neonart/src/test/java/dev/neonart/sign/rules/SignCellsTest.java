package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.ExampleDesigns;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.sign.rules.SignCells.Side;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The cells a sign covers, the one on the block clicked, its lit cells and its neighbors in the sign. */
class SignCellsTest {
    private static final int PINK = 0xFF2D95;

    @Test
    void everyCellRowByRowAnchorFirst() {
        assertEquals(List.of(new Cell(0, 0), new Cell(1, 0), new Cell(0, 1), new Cell(1, 1)), SignCells.cells(2, 2));
        for (int width = 1; width <= Limits.MAX_WIDTH; width++) {
            for (int height = 1; height <= Limits.MAX_HEIGHT; height++) {
                assertEquals(width * height, SignCells.cells(width, height).size());
            }
        }
    }

    @Test
    void theClickedBlockIsTheMiddleOrLowerLeftOfIt() {
        assertEquals(new Cell(0, 0), SignCells.clicked(1, 1));
        assertEquals(new Cell(0, 0), SignCells.clicked(2, 1));
        assertEquals(new Cell(1, 0), SignCells.clicked(3, 1));
        assertEquals(new Cell(0, 0), SignCells.clicked(2, 2));
        assertEquals(new Cell(1, 1), SignCells.clicked(3, 3));
        assertEquals(new Cell(3, 2), SignCells.clicked(8, 6));
        assertEquals(new Cell(0, 2), SignCells.clicked(1, 6));
    }

    @Test
    void neighborsInTheSignStopAtItsEdges() {
        assertFalse(SignCells.inSign(new Cell(0, 0), Side.LEFT, 2, 2));
        assertTrue(SignCells.inSign(new Cell(0, 0), Side.RIGHT, 2, 2));
        assertTrue(SignCells.inSign(new Cell(0, 0), Side.UP, 2, 2));
        assertFalse(SignCells.inSign(new Cell(0, 0), Side.DOWN, 2, 2));
        assertFalse(SignCells.inSign(new Cell(1, 1), Side.RIGHT, 2, 2));
        assertFalse(SignCells.inSign(new Cell(1, 1), Side.UP, 2, 2));
        assertFalse(SignCells.inSign(new Cell(0, 0), Side.RIGHT, 1, 1));
        assertFalse(SignCells.inSign(new Cell(2, 0), Side.LEFT, 2, 1), "a cell off the grid has none");
    }

    @Test
    void aTubeLightsTheCellsItRunsThroughAndNoOthers() {
        Design design = Design.blank(3, 2).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8))));
        assertEquals(Set.of(new Cell(0, 0), new Cell(1, 0)), SignCells.lit(design));
    }

    @Test
    void aTubeOnAnEdgeLightsBothSides() {
        Design design = Design.blank(2, 2).withTube(Tube.open(PINK, List.of(Point.sharp(16, 4), Point.sharp(16, 12))));
        assertEquals(Set.of(new Cell(0, 0), new Cell(1, 0)), SignCells.lit(design));
    }

    @Test
    void aLoopLightsItsClosingPieceToo() {
        Design design = Design.blank(2, 1).withTube(Tube.loop(PINK,
            List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.sharp(28, 12))));
        Design open = Design.blank(2, 1).withTube(Tube.open(PINK,
            List.of(Point.sharp(28, 4), Point.sharp(28, 12), Point.sharp(4, 4))));
        assertEquals(SignCells.lit(open), SignCells.lit(design));
        assertEquals(Set.of(new Cell(0, 0), new Cell(1, 0)), SignCells.lit(design));
    }

    @Test
    void aBlankDesignLightsNothingAndTheFramedStarLightsEveryCell() {
        assertTrue(SignCells.lit(Design.blank(2, 2)).isEmpty());
        assertEquals(Set.copyOf(SignCells.cells(3, 2)), SignCells.lit(ExampleDesigns.FRAMED_STAR));
        assertEquals(Set.of(new Cell(0, 0)), SignCells.lit(ExampleDesigns.HEART));
    }
}
