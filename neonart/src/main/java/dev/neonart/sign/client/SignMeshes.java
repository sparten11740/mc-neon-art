package dev.neonart.sign.client;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.tube.rules.MeshBudget;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.Util;

/**
 * The mesh each sign on the client is drawn with, built off the render thread when it is first drawn and again only
 * once its design changes, so no frame waits on one: a chunk of large signs takes some milliseconds each. Built on the
 * game's own background workers, a few named threads however many signs ask at once. Until its new mesh is built, a
 * sign is drawn as it was, or not yet at all. Held to a budget: a mesh its renderer has not asked for in 5 seconds is
 * dropped, swept once a second, and built again when next drawn (NeoForge asks only for the signs in view, the other
 * loaders for every sign within the view distance); and past {@link MeshBudget#MOST_BYTES} of fine meshes, the signs
 * drawn least lately are built coarser ({@link MeshBudget}). Render thread only, which is the client's main thread.
 */
public final class SignMeshes {
    // Client ticks between two sweeps, and how long a mesh no frame drew is held.
    private static final int SWEEP_EVERY = 20;
    private static final int HELD_UNDRAWN = 100;
    private static final Map<SignBlockEntity, Held> HELD = new WeakHashMap<>();
    private static long ticks;

    /** A sign's mesh as held: what builds it, whether it is coarse, its bytes when last fine, the tick last drawn. */
    private static final class Held {
        @Nullable
        private Building<TubeMesh> building;
        private boolean coarse;
        private long fineBytes;
        private long drawnAt;

        // The mesh as the budget sees it, a coarse one's fine bytes taken from its own where it never was fine.
        MeshBudget.Held budgeted() {
            TubeMesh mesh = building == null ? null : building.latest();
            long bytes = mesh == null ? 0 : mesh.bytes();
            fineBytes = coarse ? (fineBytes > 0 ? fineBytes : bytes * MeshBudget.COARSER) : bytes;
            return new MeshBudget.Held(drawnAt, coarse, fineBytes);
        }
    }

    /** What the client's meshes hold: how many, their bytes, and how many are coarse. */
    public record Holding(int meshes, long bytes, int coarse) {
    }

    private SignMeshes() {
    }

    /** The mesh a sign is drawn with, or null where it carries no design or none is built yet; marked drawn. */
    @Nullable
    public static TubeMesh of(SignBlockEntity sign) {
        Design design = sign.design();
        if (design == null) {
            return null;
        }
        Held held = HELD.computeIfAbsent(sign, any -> new Held());
        held.drawnAt = ticks;
        int budget = MeshBudget.budget(TubeMesh.budget(design), held.coarse);
        held.building = Building.of(held.building, design, each -> TubeMesh.of(each, budget),
            Util.backgroundExecutor(), "build a neon sign's mesh");
        return held.building.latest();
    }

    /**
     * After each client tick: once a second, the meshes no frame drew in 5 seconds dropped, and each held one built
     * coarse or fine again as the budget has it.
     */
    public static void clientTick() {
        ticks++;
        if (ticks % SWEEP_EVERY != 0) {
            return;
        }
        HELD.values().removeIf(held -> ticks - held.drawnAt > HELD_UNDRAWN);
        List<Held> held = new ArrayList<>(HELD.values());
        boolean[] coarse = MeshBudget.coarse(held.stream().map(Held::budgeted).toList(), MeshBudget.MOST_BYTES);
        for (int place = 0; place < coarse.length; place++) {
            rebuilt(held.get(place), coarse[place]);
        }
    }

    /** What the client's meshes hold now. */
    public static Holding holding() {
        long bytes = 0;
        int coarse = 0;
        for (Held held : HELD.values()) {
            TubeMesh mesh = held.building == null ? null : held.building.latest();
            bytes += mesh == null ? 0 : mesh.bytes();
            coarse += held.coarse ? 1 : 0;
        }
        return new Holding(HELD.size(), bytes, coarse);
    }

    // A held mesh built again coarse or fine, where the budget turns it; what it was drawn with kept until it lands.
    private static void rebuilt(Held held, boolean coarse) {
        if (held.coarse == coarse || held.building == null) {
            return;
        }
        held.coarse = coarse;
        int budget = MeshBudget.budget(TubeMesh.budget(held.building.design()), coarse);
        held.building = Building.redo(held.building, each -> TubeMesh.of(each, budget), Util.backgroundExecutor(),
            "build a neon sign's mesh");
    }
}
