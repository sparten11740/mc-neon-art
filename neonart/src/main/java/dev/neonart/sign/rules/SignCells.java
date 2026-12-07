package dev.neonart.sign.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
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
    /** How far either side of a tube's middle it lights a cell, in pixels: a little more than the boldest tube. */
    private static final double REACH = 1.0;
    /** The longest step between the points a tube's pieces are sampled at, in pixels. */
    private static final double STEP = 0.5;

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
     * The cells a design's tubes run through, or come within a pixel of, sampled along the straight pieces between
     * their points: a curve through smooth points bends little away from them.
     */
    public static Set<Cell> lit(Design design) {
        Set<Cell> lit = new LinkedHashSet<>();
        for (Tube tube : design.tubes()) {
            List<Point> points = tube.points();
            int pieces = tube.closed() ? points.size() : points.size() - 1;
            for (int i = 0; i < pieces; i++) {
                lightAlong(design, points.get(i), points.get((i + 1) % points.size()), lit);
            }
        }
        return lit;
    }

    private static void lightAlong(Design design, Point from, Point to, Set<Cell> lit) {
        double length = Math.hypot(to.x() - from.x(), to.y() - from.y());
        int steps = Math.max(1, (int) Math.ceil(length / STEP));
        for (int step = 0; step <= steps; step++) {
            double x = from.x() + (to.x() - from.x()) * (double) step / steps;
            double y = from.y() + (to.y() - from.y()) * (double) step / steps;
            lightAround(design, x, y, lit);
        }
    }

    /** Lights the cells of a place on a tube and of the places a reach away from it, straight and slantwise. */
    private static void lightAround(Design design, double x, double y, Set<Cell> lit) {
        for (double dx = -REACH; dx <= REACH; dx += REACH) {
            for (double dy = -REACH; dy <= REACH; dy += REACH) {
                lit.add(cellAt(design, x + dx, y + dy));
            }
        }
    }

    /** The cell a place on the grid lies in, a place past its edges taken to the cell at the edge. */
    private static Cell cellAt(Design design, double x, double y) {
        int col = Math.clamp((int) Math.floor(x / Limits.PIXELS), 0, design.width() - 1);
        int row = Math.clamp((int) Math.floor(y / Limits.PIXELS), 0, design.height() - 1);
        return new Cell(col, row);
    }
}
