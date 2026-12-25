package dev.neonart.sign.client;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.rules.MeshDetail;
import dev.neonart.tube.rules.MeshBudget;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Detail;
import java.util.concurrent.Executor;
import javax.annotation.Nullable;

/**
 * A sign's mesh as the client holds it under the meshes' budget and for how large it shows: built on an executor as it
 * is first drawn, and again, fine, as its design changes; held coarse at a quarter of its own fine quads where the
 * budget turns it, plainer as it shows small ({@link MeshDetail}), both at once where both turn it, and fine again.
 * What it was drawn with is kept until a new build lands. Its fine bytes and quads are measured only from a landed fine
 * mesh of its design, so the budget never weighs another design's or a guess, and a mesh not yet measured is built
 * neither coarse nor plainer. A design whose coarse mesh lands no smaller, its tubes straight or sampled as coarsely as
 * they can be already, is held fine from then on, its bytes weighed as they are, and never built coarse again; plainer
 * still as it shows small. In a look of the game's own pixels ({@link TubeMesh#inPixels}), its fine mesh is that, which
 * has no coarser, so the budget leaves it; plainer, as it shows small, it is drawn as any sign, as no pixel shows then.
 */
final class HeldMesh {
    private static final String WHAT = "build a neon sign's mesh";
    // How many meshes have been started building, render thread only.
    private static long builds;
    private final Executor executor;
    private boolean pixels;
    @Nullable
    private Building<TubeMesh> building;
    // Whether it is built coarse for the budget, and how plainly; whether the budget would have it coarse, and how
    // plainly its view would; and the finest its draws asked for since the last sweep, null where none drew.
    private boolean coarse;
    private Detail detail = Detail.FINE;
    private boolean budgetCoarse;
    private Detail viewDetail = Detail.FINE;
    @Nullable
    private Detail finestAsked;
    private long fineBytes;
    private int fineQuads;
    private boolean thins = true;
    private long drawnAt;

    HeldMesh(Executor executor, boolean pixels) {
        this.executor = executor;
        this.pixels = pixels;
    }

    /** Drawn in the game's own pixels from now on, or no longer: its fine mesh is built again. */
    void look(boolean inPixels) {
        pixels = inPixels;
        thins = true;
        if (building != null && detail == Detail.FINE) {
            coarse = false;
            fineBytes = 0;
            fineQuads = 0;
            rebuild();
        }
    }

    /** The mesh a design is drawn with now, or null before one lands, the mesh stamped drawn at a tick. */
    @Nullable
    TubeMesh drawn(Design design, long tick) {
        drawnAt = tick;
        if (building == null || !building.design().equals(design)) {
            coarse = false;
            detail = Detail.FINE;
            budgetCoarse = false;
            fineBytes = 0;
            fineQuads = 0;
            thins = true;
        }
        Building<TubeMesh> was = building;
        building = Building.of(building, design, pixels ? TubeMesh::inPixels : TubeMesh::of, executor, WHAT);
        builds += was != null && building.work() == was.work() ? 0 : 1;
        return building.latest();
    }

    /**
     * The mesh as the budget weighs it: its fine bytes measured once a fine mesh of its design has landed, 0 until, as
     * many times fewer as its view draws it plainer; a coarse mesh landed no smaller held fine, as the fine one it is.
     */
    MeshBudget.Held budgeted() {
        measure();
        return new MeshBudget.Held(drawnAt, coarse, fineBytes / viewDetail.share());
    }

    /**
     * Once a sweep, the mesh held coarse or fine as the budget turns it, and plainer as it shows small where every draw
     * since the last sweep asked for plainer ({@link #seen}): built again where either turns, once it is measured, and
     * never coarse where its design does not thin.
     */
    void hold(boolean coarser) {
        budgetCoarse = coarser;
        if (finestAsked != null && finestAsked.compareTo(viewDetail) > 0) {
            viewDetail = finestAsked;
        }
        finestAsked = null;
        build();
    }

    /**
     * A draw asking for the mesh as plainly as its sign shows small ({@link MeshDetail#of}): finer at once, built again
     * once it is measured; plainer only once every draw of a sweep asks ({@link #hold}), so passes drawn from
     * elsewhere, a portal's or a camera's, never turn it back and forth.
     */
    void seen(Detail asked) {
        measure();
        finestAsked = finestAsked == null || asked.compareTo(finestAsked) < 0 ? asked : finestAsked;
        if (asked.compareTo(viewDetail) < 0) {
            viewDetail = asked;
            build();
        }
    }

    /** How plainly it is drawn as it shows now, as last seen. */
    Detail viewDetail() {
        return viewDetail;
    }

    // Its fine bytes and quads measured from its fine mesh once landed; a coarse one landed no smaller held fine.
    private void measure() {
        TubeMesh landed = building == null ? null : building.landed();
        if (landed == null || detail != Detail.FINE) {
            return;
        }
        if (coarse && landed.quads() >= fineQuads) {
            coarse = false;
            thins = false;
        }
        if (!coarse) {
            fineBytes = landed.bytes();
            fineQuads = landed.quads();
        }
    }

    // Built again where the budget's turn or the view's detail changes, once measured; coarse only where it thins, as
    // a mesh in pixels does not.
    private void build() {
        boolean coarser = budgetCoarse && thins && !(pixels && viewDetail == Detail.FINE);
        if (coarser == coarse && viewDetail == detail || building == null || fineQuads == 0) {
            return;
        }
        coarse = coarser;
        detail = viewDetail;
        rebuild();
    }

    private void rebuild() {
        Design design = building.design();
        int budget = coarse ? MeshBudget.coarseBudget(TubeMesh.budget(design), fineQuads) : TubeMesh.budget(design);
        Detail plainly = detail;
        boolean inPixels = pixels && detail == Detail.FINE;
        building = Building.redo(building, each -> inPixels ? TubeMesh.inPixels(each)
            : TubeMesh.of(each, budget, plainly), executor, WHAT);
        builds++;
    }

    /** How many meshes have been started building since the client started, each design's and each detail's. */
    static long builds() {
        return builds;
    }

    /** How plainly the mesh last asked for is built. */
    Detail detail() {
        return detail;
    }

    /** The client tick it was last drawn in. */
    long drawnAt() {
        return drawnAt;
    }

    /** Whether it is held coarse, for the budget, or plainer as it shows small. */
    boolean coarse() {
        return coarse || detail != Detail.FINE;
    }

    /**
     * Whether the mesh it was last asked for has landed: of its design as last drawn, coarse or fine as last held;
     * not while one for an older design, or at another detail, stands in for it.
     */
    boolean landed() {
        return building != null && building.landed() != null;
    }

    /** The bytes the mesh it is drawn with now takes; 0 before one lands. */
    long bytes() {
        TubeMesh mesh = building == null ? null : building.latest();
        return mesh == null ? 0 : mesh.bytes();
    }
}
