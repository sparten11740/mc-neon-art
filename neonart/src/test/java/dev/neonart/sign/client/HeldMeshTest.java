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
import dev.neonart.tube.rules.MeshBudget;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Detail;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A sign's mesh under the budget and for how large it shows: measured only from its own fine mesh, coarse at a quarter
 * of it, plainer as it shows small, both at once, fine anew.
 */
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
        HeldMesh held = new HeldMesh(later, false);
        assertNull(held.drawn(BAR, 1));
        assertEquals(0, held.budgeted().fineBytes(), "nothing landed to measure");
        later.runAll();
        assertEquals(TubeMesh.of(BAR).bytes(), held.budgeted().fineBytes());
        assertEquals(1, held.budgeted().drawnAt());
    }

    /** In pixels, its fine mesh is; once its sign shows small, it is as plain as any, and in pixels again up close. */
    @Test
    void inPixelsOnlyItsFineMeshIs() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, true);
        held.drawn(BAR, 1);
        later.runAll();
        assertEquals(TubeMesh.inPixels(BAR).quads(), held.drawn(BAR, 2).quads());
        long builds = HeldMesh.builds();
        held.hold(true);
        assertEquals(builds, HeldMesh.builds(), "no coarser one built for the budget");
        held.hold(false);
        held.seen(Detail.PLAIN);
        held.hold(false);
        later.runAll();
        assertEquals(TubeMesh.of(BAR, TubeMesh.budget(BAR), Detail.PLAIN).quads(), held.drawn(BAR, 3).quads());
        held.seen(Detail.FINE);
        later.runAll();
        assertEquals(TubeMesh.inPixels(BAR).quads(), held.drawn(BAR, 4).quads());
    }

    /** Turned to pixels or back, it is drawn as it was until its mesh in the new look lands. */
    @Test
    void turnedToPixelsItIsDrawnAsItWasUntilBuilt() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(BAR, 1);
        later.runAll();
        held.look(true);
        assertEquals(TubeMesh.of(BAR).quads(), held.drawn(BAR, 2).quads());
        later.runAll();
        assertEquals(TubeMesh.inPixels(BAR).quads(), held.drawn(BAR, 3).quads());
        assertEquals(TubeMesh.inPixels(BAR).bytes(), held.budgeted().fineBytes());
        held.look(false);
        later.runAll();
        assertEquals(TubeMesh.of(BAR).quads(), held.drawn(BAR, 4).quads());
    }

    /**
     * It has landed once the mesh last asked for has: not while it builds its first, an edited design's, or a coarser
     * one, though an older mesh is drawn meanwhile.
     */
    @Test
    void itHasLandedOnceTheMeshLastAskedForHas() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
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
        HeldMesh held = new HeldMesh(later, false);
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

    /**
     * Seen small through a sweep, it is drawn as plainly as it shows, once measured, as it was until that lands: flat,
     * in an eighth of its fine quads or fewer; fine again at once as it shows large.
     */
    @Test
    void seenSmallItIsDrawnPlainer() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(curls(), 1);
        held.seen(Detail.FLAT);
        held.hold(false);
        assertFalse(held.coarse(), "not yet measured");
        later.runAll();
        TubeMesh fine = held.drawn(curls(), 2);
        held.seen(Detail.FLAT);
        assertFalse(held.coarse(), "plainer only at the sweep");
        held.hold(false);
        assertTrue(held.coarse(), "measured as it is seen");
        assertEquals(Detail.FLAT, held.viewDetail());
        assertSame(fine, held.drawn(curls(), 3), "the fine one until the flat one lands");
        later.runAll();
        TubeMesh flat = held.drawn(curls(), 4);
        assertEquals(TubeMesh.of(curls(), TubeMesh.budget(curls()), Detail.FLAT).quads(), flat.quads());
        assertTrue(flat.quads() * 8 <= fine.quads(), flat.quads() + " of " + fine.quads() + " quads");
        held.seen(Detail.FINE);
        later.runAll();
        assertEquals(fine.quads(), held.drawn(curls(), 5).quads());
    }

    /** Held coarse by the budget and seen small, it is built both at once: a quarter of its quads, drawn plainly. */
    @Test
    void itIsBuiltCoarseForTheBudgetAndPlainForTheViewAtOnce() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(curls(), 1);
        later.runAll();
        int fine = held.drawn(curls(), 2).quads();
        held.budgeted();
        held.seen(Detail.PLAIN);
        held.hold(true);
        later.runAll();
        int quarter = MeshBudget.coarseBudget(TubeMesh.budget(curls()), fine);
        assertEquals(TubeMesh.of(curls(), quarter, Detail.PLAIN).quads(), held.drawn(curls(), 3).quads());
        held.seen(Detail.FINE);
        later.runAll();
        assertEquals(TubeMesh.of(curls(), quarter).quads(), held.drawn(curls(), 4).quads(), "the budget's quarter");
        held.hold(false);
        later.runAll();
        assertEquals(fine, held.drawn(curls(), 5).quads());
    }

    /**
     * Seen small by one draw and large by another within a sweep, as from a portal and the camera, it stays fine; a
     * sweep none drew in leaves it as it was.
     */
    @Test
    void itTurnsPlainerOnlyWhereEveryDrawOfASweepAsks() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(curls(), 1);
        later.runAll();
        held.drawn(curls(), 2);
        held.seen(Detail.FLAT);
        held.seen(Detail.FINE);
        held.hold(false);
        assertFalse(held.coarse(), "one draw asked for it fine");
        held.seen(Detail.PLAIN);
        held.seen(Detail.FLAT);
        held.hold(false);
        assertEquals(Detail.PLAIN, held.viewDetail(), "the finest asked");
        held.hold(false);
        assertEquals(Detail.PLAIN, held.viewDetail(), "none drew");
        assertTrue(held.coarse());
    }

    /** A new design on a sign seen small is built fine, measured, then plain as its sign shows. */
    @Test
    void aNewDesignSeenSmallIsBuiltFineThenPlain() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(curls(), 1);
        later.runAll();
        held.seen(Detail.FLAT);
        held.hold(false);
        later.runAll();
        held.drawn(BAR, 2);
        assertFalse(held.coarse(), "built fine");
        later.runAll();
        assertEquals(TubeMesh.of(BAR).quads(), held.drawn(BAR, 3).quads());
        held.budgeted();
        held.hold(false);
        later.runAll();
        assertEquals(TubeMesh.of(BAR, TubeMesh.budget(BAR), Detail.FLAT).quads(), held.drawn(BAR, 4).quads());
    }

    /** It counts each mesh it starts building, a design's fine one and each other detail's, not each draw. */
    @Test
    void itCountsTheMeshesItStartsBuilding() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        long before = HeldMesh.builds();
        held.drawn(curls(), 1);
        held.drawn(curls(), 2);
        later.runAll();
        held.drawn(curls(), 3);
        assertEquals(1, HeldMesh.builds() - before, "the fine one");
        held.seen(Detail.FLAT);
        held.hold(false);
        held.seen(Detail.FINE);
        assertEquals(3, HeldMesh.builds() - before, "flat, then fine again");
    }

    /** Drawn plainly as it shows small, the budget weighs its fine bytes as many times fewer as it draws it. */
    @Test
    void theBudgetWeighsAPlainerMeshAtItsShare() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(curls(), 1);
        later.runAll();
        held.seen(Detail.FLAT);
        held.hold(false);
        assertEquals(TubeMesh.of(curls()).bytes() / Detail.FLAT.share(), held.budgeted().fineBytes());
    }

    /** A new design is built fine and measured afresh, though the old one was held coarse. */
    @Test
    void aNewDesignIsBuiltFineAndMeasuredAfresh() {
        Later later = new Later();
        HeldMesh held = new HeldMesh(later, false);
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
        HeldMesh held = new HeldMesh(later, false);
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
        HeldMesh held = new HeldMesh(later, false);
        held.drawn(curls(), 1);
        later.runAll();
        held.hold(true);
        assertFalse(held.coarse());
    }
}
