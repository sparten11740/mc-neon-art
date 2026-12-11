package dev.neonart.sign.client;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.tube.rules.MeshBudget;
import dev.neonart.tube.rules.TubeMesh;
import java.util.concurrent.Executor;
import javax.annotation.Nullable;

/**
 * A sign's mesh as the client holds it under the meshes' budget: built on an executor as it is first drawn, and again,
 * fine, as its design changes; held coarse at a quarter of its own fine quads where the budget turns it, and fine
 * again. What it was drawn with is kept until a new build lands. Its fine bytes and quads are measured only from a
 * landed fine mesh of its design, so the budget never weighs another design's or a guess, and a mesh not yet measured
 * is not built coarse. A design whose coarse mesh lands no smaller, its tubes straight or sampled as coarsely as they
 * can be already, is held fine from then on, its bytes weighed as they are, and never built coarse again.
 */
final class HeldMesh {
    private static final String WHAT = "build a neon sign's mesh";
    private final Executor executor;
    @Nullable
    private Building<TubeMesh> building;
    private boolean coarse;
    private long fineBytes;
    private int fineQuads;
    private boolean thins = true;
    private long drawnAt;

    HeldMesh(Executor executor) {
        this.executor = executor;
    }

    /** The mesh a design is drawn with now, or null before one lands, the mesh stamped drawn at a tick. */
    @Nullable
    TubeMesh drawn(Design design, long tick) {
        drawnAt = tick;
        if (building == null || !building.design().equals(design)) {
            coarse = false;
            fineBytes = 0;
            fineQuads = 0;
            thins = true;
        }
        building = Building.of(building, design, TubeMesh::of, executor, WHAT);
        return building.latest();
    }

    /**
     * The mesh as the budget weighs it: its fine bytes measured once a fine mesh of its design has landed, 0 until; a
     * coarse mesh landed no smaller held fine, as the fine one it is.
     */
    MeshBudget.Held budgeted() {
        TubeMesh landed = building == null ? null : building.landed();
        if (landed != null && coarse && landed.quads() >= fineQuads) {
            coarse = false;
            thins = false;
        }
        if (landed != null && !coarse) {
            fineBytes = landed.bytes();
            fineQuads = landed.quads();
        }
        return new MeshBudget.Held(drawnAt, coarse, fineBytes);
    }

    /**
     * The mesh held coarse or fine, as the budget turns it: built again where it turns, once it is measured, and never
     * coarse where its design does not thin.
     */
    void hold(boolean coarser) {
        if (coarser == coarse || building == null || fineQuads == 0 || coarser && !thins) {
            return;
        }
        coarse = coarser;
        Design design = building.design();
        int budget = coarser ? MeshBudget.coarseBudget(TubeMesh.budget(design), fineQuads) : TubeMesh.budget(design);
        building = Building.redo(building, each -> TubeMesh.of(each, budget), executor, WHAT);
    }

    /** The client tick it was last drawn in. */
    long drawnAt() {
        return drawnAt;
    }

    /** Whether it is held coarse. */
    boolean coarse() {
        return coarse;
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
