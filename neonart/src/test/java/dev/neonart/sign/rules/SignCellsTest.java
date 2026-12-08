package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.examples.rules.ExampleDesigns;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.sign.rules.SignCells.Side;
import java.util.ArrayList;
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
    void aTubeLightsACellItPassesWithinAPixelOf() {
        Design near = Design.blank(1, 2).withTube(Tube.open(PINK, List.of(Point.sharp(2, 15), Point.sharp(14, 15))));
        Design apart = Design.blank(1, 2).withTube(Tube.open(PINK, List.of(Point.sharp(2, 14), Point.sharp(14, 14))));
        assertEquals(Set.of(new Cell(0, 0), new Cell(0, 1)), SignCells.lit(near));
        assertEquals(Set.of(new Cell(0, 0)), SignCells.lit(apart));
    }

    /**
     * As many points as a design holds, each piece running the width of an 8-block row and back, lights that row alone:
     * the design that took longest to light while it was sampled along each piece.
     */
    @Test
    void longPiecesZigzaggingAlongARowLightThatRowAlone() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_POINTS / Limits.MAX_TUBE_POINTS; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < Limits.MAX_TUBE_POINTS; i++) {
                points.add(Point.sharp(i % 2 == 0 ? 1 : 126, 2 + (i / 2 + tube) % 12));
            }
            tubes.add(Tube.loop(PINK, points));
        }
        Design zigzag = Design.blank(Limits.MAX_WIDTH, 3).withTubes(tubes);
        assertEquals(Set.copyOf(SignCells.cells(Limits.MAX_WIDTH, 1)), SignCells.lit(zigzag));
    }

    @Test
    void aBlankDesignLightsNothingAndTheFramedStarLightsEveryCell() {
        assertTrue(SignCells.lit(Design.blank(2, 2)).isEmpty());
        assertEquals(Set.copyOf(SignCells.cells(3, 2)), SignCells.lit(ExampleDesigns.FRAMED_STAR));
        assertEquals(Set.of(new Cell(0, 0)), SignCells.lit(ExampleDesigns.HEART));
    }
}
