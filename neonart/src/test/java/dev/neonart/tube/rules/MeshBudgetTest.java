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

    /** A coarse mesh is held to a quarter of the quads its design is held to fine. */
    @Test
    void aCoarseMeshTakesAQuarter() {
        assertEquals(4_096, MeshBudget.budget(16_384, true));
        assertEquals(16_384, MeshBudget.budget(16_384, false));
    }
}
