package dev.neonart.tube.rules;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Which signs' meshes are built coarser, so the client's meshes together stay within a cap on their bytes: the most
 * lately drawn are kept fine while their fine meshes fit, and the rest are held to a quarter of their own fine quads.
 * Among signs drawn as lately, those fine already come first, so a steady view settles and no mesh is built again and
 * again.
 */
public final class MeshBudget {
    /** The bytes the client's fine meshes take at most. */
    public static final long MOST_BYTES = 64L << 20;
    /** How many times fewer quads than its fine mesh a coarse mesh is held to. */
    public static final int COARSER = 4;

    private MeshBudget() {
    }

    /** A sign's mesh as the budget sees it: the tick it was last drawn in, whether it is coarse, its bytes fine. */
    public record Held(long drawnAt, boolean coarse, long fineBytes) {
    }

    /** Which of the meshes held, by their places in the list, are to be coarse under a cap of so many bytes. */
    public static boolean[] coarse(List<Held> held, long mostBytes) {
        Comparator<Integer> lately = Comparator.comparingLong(place -> -held.get(place).drawnAt());
        List<Integer> order = IntStream.range(0, held.size()).boxed()
            .sorted(lately.thenComparing(place -> held.get(place).coarse())).toList();
        boolean[] coarse = new boolean[held.size()];
        long fine = 0;
        boolean full = false;
        for (int place : order) {
            full |= fine + held.get(place).fineBytes() > mostBytes;
            coarse[place] = full;
            fine += full ? 0 : held.get(place).fineBytes();
        }
        return coarse;
    }

    /**
     * The quads a coarse mesh is held to: a quarter of its fine mesh's, or of its design's budget where the fine mesh,
     * sampled as coarsely as it can be, passes even that; one at least.
     */
    public static int coarseBudget(int budget, int fineQuads) {
        return Math.max(1, Math.min(budget, fineQuads) / COARSER);
    }
}
