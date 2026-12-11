package dev.neonart.sign.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.Later;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A sign's mesh under the budget: measured only from its own fine mesh, coarse at a quarter of it, fine anew. */
class HeldMeshTest {
    private static final int PINK = 0xFF2D95;
    private static final Design BAR = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
        Point.sharp(28, 8))));

    /** A long smooth wave across a 4×2 board, sampled finely in many more quads than at its coarsest. */
    private static Design curls() {
        List<Point> points = List.of(Point.smooth(2, 2), Point.smooth(16, 30), Point.smooth(32, 2),
            Point.smooth(48, 30), Point.smooth(62, 2));
        return Design.blank(4, 2).withTube(new Tube(points, false, PINK, Thickness.BOLD, Effect.STEADY, Timing.NONE));
    }

    /**
     * Short straight tubes crowding one block, as many as a design holds, each flickering, so each glows on a grid of
     * its own: drawn at its coarsest already, its glow's points as far apart as they go, as anything finer would pass
     * a block's budget.
     */
    private static Design crowded() {
        List<Tube> tubes = new ArrayList<>();
        for (int i = 0; i < Limits.MAX_TUBES; i++) {
            int x = i % 8 * 2;
            int y = i / 8 % 8 * 2;
            tubes.add(Tube.open(PINK, List.of(Point.sharp(x, y), Point.sharp(x + 1, y + 1)))
                .withEffect(Effect.FLICKER));
        }
        return Design.blank(1, 1).withTubes(tubes);
    }

    /** Its fine bytes are none until its fine mesh lands, then that mesh's own. */
    @Test
    void itsFineBytesAreItsLandedFineMeshs() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later);
        assertNull(held.drawn(BAR, 1));
        assertEquals(0, held.budgeted().fineBytes(), "nothing landed to measure");
        later.runAll();
        assertEquals(TubeMesh.of(BAR).bytes(), held.budgeted().fineBytes());
        assertEquals(1, held.budgeted().drawnAt());
    }

    /**
     * It has landed once the mesh last asked for has: not while it builds its first, an edited design's, or a coarser
     * one, though an older mesh is drawn meanwhile.
     */
    @Test
    void itHasLandedOnceTheMeshLastAskedForHas() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later);
        held.drawn(curls(), 1);
        assertFalse(held.landed(), "its first building");
        later.runAll();
        assertTrue(held.landed());
        held.drawn(curls(), 2);
        held.budgeted();
        held.hold(true);
        assertFalse(held.landed(), "a coarser one building, the fine one drawn meanwhile");
        later.runAll();
        assertTrue(held.landed());
        held.drawn(BAR, 3);
        assertFalse(held.landed(), "an edited design's building");
        later.runAll();
        assertTrue(held.landed());
    }

    /**
     * Held coarse, it is built at a quarter of its own fine quads, drawn as it was until that lands, and weighed by its
     * fine bytes still; fine again, as it was.
     */
    @Test
    void heldCoarseItTakesAQuarterOfItsOwnQuads() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later);
        held.drawn(curls(), 1);
        later.runAll();
        TubeMesh fine = held.drawn(curls(), 2);
        long fineBytes = held.budgeted().fineBytes();
        held.hold(true);
        assertSame(fine, held.drawn(curls(), 3), "the fine one until the coarse lands");
        later.runAll();
        TubeMesh coarse = held.drawn(curls(), 4);
        assertTrue(coarse.quads() <= fine.quads() / 4, coarse.quads() + " of " + fine.quads() + " quads");
        assertEquals(fineBytes, held.budgeted().fineBytes(), "weighed by its fine bytes");
        held.hold(false);
        later.runAll();
        assertEquals(fine.quads(), held.drawn(curls(), 5).quads());
    }

    /** A new design is built fine and measured afresh, though the old one was held coarse. */
    @Test
    void aNewDesignIsBuiltFineAndMeasuredAfresh() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later);
        held.drawn(curls(), 1);
        later.runAll();
        held.budgeted();
        held.hold(true);
        later.runAll();
        held.drawn(BAR, 2);
        assertFalse(held.coarse(), "built fine");
        assertEquals(0, held.budgeted().fineBytes(), "not the curls' bytes");
        later.runAll();
        assertEquals(TubeMesh.of(BAR).bytes(), held.budgeted().fineBytes());
    }

    /**
     * Tubes drawn as coarsely as they can be already, sampled no coarser and their glow through its fewest rings, are
     * held fine once their coarse mesh lands no smaller, weighed by their bytes, and never built coarse again.
     */
    @Test
    void aDesignThatDoesNotThinIsHeldFine() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later);
        held.drawn(crowded(), 1);
        later.runAll();
        held.budgeted();
        held.hold(true);
        later.runAll();
        assertEquals(TubeMesh.of(crowded()).bytes(), held.budgeted().fineBytes());
        assertFalse(held.coarse(), "held fine, as the fine one it is");
        held.hold(true);
        assertFalse(held.coarse(), "never built coarse again");
    }

    /** A mesh not yet measured is not built coarse. */
    @Test
    void aMeshNotYetMeasuredStaysFine() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later);
        held.drawn(curls(), 1);
        later.runAll();
        held.hold(true);
        assertFalse(held.coarse());
    }
}
