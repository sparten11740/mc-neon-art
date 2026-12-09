package dev.neonart.sign.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The blocks a sign covers, as cells of its grid counted from its lower left as seen from the front, {@code col} across
 * and {@code row} up: which cell lands on the block clicked, which cells its tubes run through, and which of a cell's
 * neighbors are in the sign. The world's directions are the caller's: across is to the viewer's right, up is up.
 */
public final class SignCells {
    /**
     * How deep a cell's shape is, in pixels: out from its wall, or each side of a free sign's blocks' middle; as deep
     * as its tubes may stand ({@link TubeMesh#DEPTH}).
     */
    public static final double DEPTH = TubeMesh.DEPTH;
    /** How far either side of a tube's middle it lights a cell, in pixels: a little more than the boldest tube. */
    private static final double REACH = 1.0;

    private SignCells() {
    }

    /** A cell of a sign's grid. */
    public record Cell(int col, int row) {
        /** The cell beside this one on a side. */
        public Cell beside(Side side) {
            return new Cell(col + side.across, row + side.up);
        }

        /** Whether the cell lies on a grid so many cells across and up. */
        public boolean within(int width, int height) {
            return col >= 0 && row >= 0 && col < width && row < height;
        }
    }

    /** A side of a cell, as seen from the front. */
    public enum Side {
        LEFT(-1, 0),
        RIGHT(1, 0),
        DOWN(0, -1),
        UP(0, 1);

        private final int across;
        private final int up;

        Side(int across, int up) {
            this.across = across;
            this.up = up;
        }
    }

    /** Every cell of a grid, row by row from the lower left, so the anchor comes first. */
    public static List<Cell> cells(int width, int height) {
        List<Cell> cells = new ArrayList<>(width * height);
        for (int row = 0; row < height; row++) {
            for (int col = 0; col < width; col++) {
                cells.add(new Cell(col, row));
            }
        }
        return cells;
    }

    /**
     * The cell that lands on the block clicked: the middle one, or where the grid has no middle cell, the one to the
     * lower left of its middle.
     */
    public static Cell clicked(int width, int height) {
        return new Cell((width - 1) / 2, (height - 1) / 2);
    }

    /** Whether the neighbor of a cell on a side is in a sign of a size. */
    public static boolean inSign(Cell cell, Side side, int width, int height) {
        return cell.within(width, height) && cell.beside(side).within(width, height);
    }

    /**
     * The cells a design's tubes run through, or come within a pixel of, across or up, along the straight pieces
     * between their points (a curve through smooth points bends little away from them), row by row from the lower
     * left. Each piece is tested against each cell's square grown by that pixel, so the work grows with the pieces and
     * the cells, never with how long a piece is.
     */
    public static Set<Cell> lit(Design design) {
        boolean[] lit = new boolean[design.width() * design.height()];
        for (Tube tube : design.tubes()) {
            List<Point> points = tube.points();
            int pieces = tube.closed() ? points.size() : points.size() - 1;
            for (int i = 0; i < pieces; i++) {
                lightAlong(design, points.get(i), points.get((i + 1) % points.size()), lit);
            }
        }
        Set<Cell> cells = new LinkedHashSet<>();
        for (Cell cell : cells(design.width(), design.height())) {
            if (lit[cell.row() * design.width() + cell.col()]) {
                cells.add(cell);
            }
        }
        return cells;
    }

    /** Marks the cells a straight piece of a tube passes through or within a reach of, by their place row by row. */
    private static void lightAlong(Design design, Point from, Point to, boolean[] lit) {
        for (int row = 0; row < design.height(); row++) {
            for (int col = 0; col < design.width(); col++) {
                lit[row * design.width() + col] |= crosses(from, to, col * Limits.PIXELS - REACH,
                    row * Limits.PIXELS - REACH, (col + 1) * Limits.PIXELS + REACH, (row + 1) * Limits.PIXELS + REACH);
            }
        }
    }

    /** Whether a straight piece between two points meets a box, its edges included. */
    private static boolean crosses(Point from, Point to, double minX, double minY, double maxX, double maxY) {
        return crosses(from.x(), from.y(), to.x(), to.y(), minX, minY, maxX, maxY);
    }

    /**
     * Whether a straight piece from one place to another meets a box, its edges included, as Liang and Barsky clip a
     * line: the part of the piece within each of the box's four sides in turn, as a range of its length from 0 to 1,
     * until none is left.
     */
    public static boolean crosses(double x1, double y1, double x2, double y2, double minX, double minY, double maxX,
        double maxY) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double[] range = {0, 1};
        return within(-dx, x1 - minX, range) && within(dx, maxX - x1, range)
            && within(-dy, y1 - minY, range) && within(dy, maxY - y1, range);
    }

    /**
     * Narrows a piece's range to one side of a box, the side's edge {@code q} ahead of the piece's start along its
     * outward normal and the piece running {@code p} toward it; whether any of the piece is left.
     */
    private static boolean within(double p, double q, double[] range) {
        if (p == 0) {
            return q >= 0;
        }
        double t = q / p;
        if (p < 0) {
            range[0] = Math.max(range[0], t);
        } else {
            range[1] = Math.min(range[1], t);
        }
        return range[0] <= range[1];
    }
}
