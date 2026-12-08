package dev.neonart.light.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Each of a sign's lights' share of the game light of the cells it stands in for, for a light renderer whose lights
 * stand in for their blocks' light ({@code standInShare} in Luminel's): the lights crossing a lit cell share its light
 * by length, so together they light as that cell's own light does, not each as strongly. A light lying in several
 * cells takes its smallest share among them, so no cell's lights add up to more than its light; a light alone in all
 * its cells takes it whole. The cells a light lies in are those it passes within, each shrunk by a sixty-fourth of a
 * block, as Luminel counts the blocks a light stands in for: a light only touching a cell, or lying along its edge, is
 * in neither (which {@link LightFit} keeps its lights off). Cells giving off no light are passed over.
 */
public final class StandInShares {
    /** How far inside a cell a light must pass to lie in it, in pixels: a sixty-fourth of a block, as Luminel's. */
    public static final double IN_CELL = Limits.PIXELS / 64.0;

    private StandInShares() {
    }

    /** A design's lights, each with its share of the game light of the lit cells it crosses. */
    public static List<Segment> shared(Design design, List<Segment> lights) {
        double[] shares = new double[lights.size()];
        Arrays.fill(shares, 1);
        for (Cell cell : SignCells.lit(design)) {
            shareOut(cell, lights, shares);
        }
        return IntStream.range(0, lights.size()).mapToObj(i -> lights.get(i).withShare((float) shares[i])).toList();
    }

    // Narrows each light crossing a cell to its share by length of the cell's light, where that is smaller.
    private static void shareOut(Cell cell, List<Segment> lights, double[] shares) {
        int[] crossing = IntStream.range(0, lights.size()).filter(i -> crosses(lights.get(i), cell)).toArray();
        double total = Arrays.stream(crossing).mapToDouble(i -> lights.get(i).length()).sum();
        if (total <= 0) {
            return;
        }
        for (int i : crossing) {
            shares[i] = Math.min(shares[i], lights.get(i).length() / total);
        }
    }

    /** Whether a light lies in a cell: passes within it shrunk by {@link #IN_CELL}, its edges included. */
    static boolean crosses(Segment light, Cell cell) {
        return SignCells.crosses(light.x1(), light.y1(), light.x2(), light.y2(), cell.col() * Limits.PIXELS + IN_CELL,
            cell.row() * Limits.PIXELS + IN_CELL, (cell.col() + 1) * Limits.PIXELS - IN_CELL,
            (cell.row() + 1) * Limits.PIXELS - IN_CELL);
    }
}
