package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.tube.rules.MeshBudget.Held;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The client's meshes stay within their cap: the most lately drawn fine, the rest coarse, a steady view settled. */
class MeshBudgetTest {
    /** Meshes that fit the cap together are all kept fine. */
    @Test
    void meshesWithinTheCapStayFine() {
        List<Held> held = List.of(new Held(5, false, 30), new Held(3, false, 30), new Held(9, false, 30));
        assertArrayEquals(new boolean[] {false, false, false}, MeshBudget.coarse(held, 100));
    }

    /** Past the cap, the least lately drawn are built coarse, however small, the most lately drawn kept fine. */
    @Test
    void theLeastLatelyDrawnGoCoarseFirst() {
        List<Held> held = List.of(new Held(5, false, 40), new Held(3, false, 10), new Held(9, false, 40),
            new Held(7, false, 40));
        assertArrayEquals(new boolean[] {true, true, false, false}, MeshBudget.coarse(held, 100));
    }

    /** Among meshes drawn in the same tick, the coarse stay coarse and the fine fine, so nothing is built again. */
    @Test
    void aSteadyViewSettles() {
        List<Held> held = List.of(new Held(9, true, 40), new Held(9, false, 40), new Held(9, false, 40),
            new Held(9, true, 40));
        assertArrayEquals(new boolean[] {true, false, false, true}, MeshBudget.coarse(held, 100));
    }

    /**
     * A coarse mesh is held to a quarter of its own fine quads, however far under its design's budget they are, or of
     * the budget where they pass it; to one at least.
     */
    @Test
    void aCoarseMeshTakesAQuarterOfItsOwn() {
        assertEquals(50, MeshBudget.coarseBudget(2_048, 200));
        assertEquals(512, MeshBudget.coarseBudget(2_048, 3_000));
        assertEquals(1, MeshBudget.coarseBudget(2_048, 3));
    }
}
