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
 * its cells takes it whole. The cells a light crosses are those it runs through or along, as a light renderer counts
 * the blocks a light lies in, but not one its end only touches; cells giving off no light are passed over.
 */
public final class StandInShares {
    // How far each end of a light is drawn in before the cells it crosses are found, in pixels: so a light ending on a
    // cell's edge does not count the cell past it.
    private static final double END = 1e-3;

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

    /** Whether a light runs through or along a cell, its ends drawn in so one ending on an edge does not count. */
    static boolean crosses(Segment light, Cell cell) {
        double length = light.length();
        double inX = length > 2 * END ? (light.x2() - light.x1()) / length * END : 0;
        double inY = length > 2 * END ? (light.y2() - light.y1()) / length * END : 0;
        return SignCells.crosses(light.x1() + inX, light.y1() + inY, light.x2() - inX, light.y2() - inY,
            cell.col() * Limits.PIXELS, cell.row() * Limits.PIXELS, (cell.col() + 1) * Limits.PIXELS,
            (cell.row() + 1) * Limits.PIXELS);
    }
}
