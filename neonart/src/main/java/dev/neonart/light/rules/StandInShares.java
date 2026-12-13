package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import javax.annotation.Nullable;

/**
 * Each of a sign's lights' share of the game light of the cells it stands in for, for a light renderer whose lights
 * stand in for their blocks' light ({@code standInShare} in Luminel's): the lights crossing a lit cell share its light
 * by length, so together they light as that cell's own light does, not each as strongly. A light lying in several
 * cells takes its smallest share among them, so no cell's lights add up to more than its light; a light alone in all
 * its cells takes it whole. The cells a light stands in for are counted as Luminel counts the blocks of a light
 * standing in: those it passes within a sixty-fourth of a block of, so a light along the edge between two cells counts
 * in both, its ends drawn in by twice that first, so one ending on a cell's edge skips the cell past it. Cells giving
 * off no light are passed over. A lit cell no light crosses is handed to the light lying nearest it, which stands in
 * for it by a box of its own ({@link #boxes}), and shares every cell its box holds as one it crosses. Luminel advises
 * all of a sign's lights the same box, as a share counts in every block of a box; each light's own, shared so, keeps
 * every cell's lights within its light, and lights each as brightly as its own cells, where the sign's box would share
 * one cell's light among them all.
 */
public final class StandInShares {
    // How near a cell a light must pass to count in it, in pixels: a sixty-fourth of a block, as Luminel's.
    private static final double TOUCH = Limits.PIXELS / 64.0;
    // How far each end of a light is drawn in before its cells are found, in pixels, as Luminel's.
    private static final double END_INSET = 2 * TOUCH;

    private StandInShares() {
    }

    /** A design's lights, each with its share of the game light of the lit cells it crosses. */
    public static List<Segment> shared(Design design, List<Segment> lights) {
        return shared(design, lights, Collections.nCopies(lights.size(), null));
    }

    /**
     * A design's lights, each with its share of the game light of the lit cells it stands in for: those it crosses and
     * those its box holds, a box for each light, null for none.
     */
    public static List<Segment> shared(Design design, List<Segment> lights, List<CellBox> boxes) {
        double[] shares = new double[lights.size()];
        Arrays.fill(shares, 1);
        for (Cell cell : SignCells.lit(design)) {
            shareOut(cell, lights, boxes, shares);
        }
        return IntStream.range(0, lights.size()).mapToObj(i -> lights.get(i).withShare((float) shares[i])).toList();
    }

    /**
     * Each light's box, null for none: none where the lights cross every lit cell of a design; else each lit cell no
     * light crosses handed to the light lying nearest it, by its middle, the first where two lie as near, whose box
     * spans the cells handed it, grown to the cell it crosses nearest where none it crosses touches it, a block's
     * touch across or corner to corner, so it holds or touches a block the light lies in, as Luminel asks of a box. A
     * light crossing no cell is handed none.
     */
    public static List<CellBox> boxes(Design design, List<Segment> lights) {
        List<CellBox> boxes = new ArrayList<>(Collections.nCopies(lights.size(), null));
        List<Cell> grid = SignCells.cells(design.width(), design.height());
        List<List<Cell>> crossed = lights.stream()
            .map(light -> grid.stream().filter(cell -> crosses(light, cell)).toList()).toList();
        for (Cell cell : SignCells.lit(design)) {
            if (crossed.stream().anyMatch(cells -> cells.contains(cell))) {
                continue;
            }
            IntStream.range(0, lights.size()).filter(i -> !crossed.get(i).isEmpty()).boxed()
                .min(Comparator.comparingDouble(i -> lights.get(i).distanceTo((cell.col() + 0.5) * Limits.PIXELS,
                    (cell.row() + 0.5) * Limits.PIXELS)))
                .ifPresent(i -> boxes.set(i, CellBox.spanning(boxes.get(i), cell)));
        }
        for (int i = 0; i < boxes.size(); i++) {
            CellBox box = boxes.get(i);
            if (box != null && crossed.get(i).stream().noneMatch(box::touches)) {
                boxes.set(i, CellBox.spanning(box, crossed.get(i).stream()
                    .min(Comparator.comparingInt(box::apart)).orElseThrow()));
            }
        }
        return Collections.unmodifiableList(boxes);
    }

    /** A light's stand-in box on its sign's grid: the cells from one corner to the other, both held. */
    public record CellBox(int minCol, int minRow, int maxCol, int maxRow) {
        /** Whether the box holds a cell. */
        public boolean holds(Cell cell) {
            return apart(cell) == 0;
        }

        /** Whether the box holds a cell or touches it, across or corner to corner, as Luminel counts a touch. */
        public boolean touches(Cell cell) {
            return apart(cell) <= 1;
        }

        // How many cells a cell lies out from the box, across or up, whichever is more: none for one it holds.
        private int apart(Cell cell) {
            return Math.max(Math.max(minCol - cell.col(), cell.col() - maxCol),
                Math.max(Math.max(minRow - cell.row(), cell.row() - maxRow), 0));
        }

        // A box, or none, grown to hold a cell.
        private static CellBox spanning(@Nullable CellBox box, Cell cell) {
            return box == null ? new CellBox(cell.col(), cell.row(), cell.col(), cell.row())
                : new CellBox(Math.min(box.minCol, cell.col()), Math.min(box.minRow, cell.row()),
                    Math.max(box.maxCol, cell.col()), Math.max(box.maxRow, cell.row()));
        }
    }

    /**
     * Lights each standing in for every lit cell of their sign, as a light given its sign's box does, each with its
     * share by length of the light of them all, so every cell's lights add up to its light; alike where none has a
     * length.
     */
    public static List<Segment> boxed(List<Segment> lights) {
        double total = lights.stream().mapToDouble(Segment::length).sum();
        return lights.stream()
            .map(light -> light.withShare((float) (total > 0 ? light.length() / total : 1.0 / lights.size())))
            .toList();
    }

    // Narrows each light standing in for a cell, crossing it or holding it in its box, to its share by length of the
    // cell's light, where that is smaller.
    private static void shareOut(Cell cell, List<Segment> lights, List<CellBox> boxes, double[] shares) {
        int[] crossing = IntStream.range(0, lights.size())
            .filter(i -> crosses(lights.get(i), cell) || boxes.get(i) != null && boxes.get(i).holds(cell)).toArray();
        double total = Arrays.stream(crossing).mapToDouble(i -> lights.get(i).length()).sum();
        if (total <= 0) {
            return;
        }
        for (int i : crossing) {
            shares[i] = Math.min(shares[i], lights.get(i).length() / total);
        }
    }

    /**
     * Whether a light counts in a cell: passes within {@link #TOUCH} of it, its ends drawn in by {@link #END_INSET}
     * each, or both to its middle where it is shorter than that.
     */
    static boolean crosses(Segment light, Cell cell) {
        double length = light.length();
        double in = length > 2 * END_INSET ? END_INSET / length : 0.5;
        double dx = (light.x2() - light.x1()) * in;
        double dy = (light.y2() - light.y1()) * in;
        return SignCells.crosses(light.x1() + dx, light.y1() + dy, light.x2() - dx, light.y2() - dy,
            cell.col() * Limits.PIXELS - TOUCH, cell.row() * Limits.PIXELS - TOUCH,
            (cell.col() + 1) * Limits.PIXELS + TOUCH, (cell.row() + 1) * Limits.PIXELS + TOUCH);
    }
}
