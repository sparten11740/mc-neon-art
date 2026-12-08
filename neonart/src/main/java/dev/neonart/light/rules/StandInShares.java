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
 * its cells takes it whole. The cells a light stands in for are counted as Luminel counts the blocks of a light
 * standing in: those it passes within a sixty-fourth of a block of, so a light along the edge between two cells counts
 * in both, its ends drawn in by twice that first, so one ending on a cell's edge skips the cell past it. Cells giving
 * off no light are passed over.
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
        double[] shares = new double[lights.size()];
        Arrays.fill(shares, 1);
        for (Cell cell : SignCells.lit(design)) {
            shareOut(cell, lights, shares);
        }
        return IntStream.range(0, lights.size()).mapToObj(i -> lights.get(i).withShare((float) shares[i])).toList();
    }

    /**
     * Whether lights leave none of a design's lit cells to the game light: each crossed by one of them at least, as
     * Luminel counts a light's blocks ({@link #crosses}).
     */
    public static boolean coverEveryLitCell(Design design, List<Segment> lights) {
        return SignCells.lit(design).stream().allMatch(cell -> lights.stream().anyMatch(light -> crosses(light, cell)));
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
