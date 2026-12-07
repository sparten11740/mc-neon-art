package dev.neonart.sign.client;

import dev.neonart.NeonArt;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.tube.rules.TubeMesh;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;

/**
 * The mesh each sign on the client is drawn with, built off the render thread when it is first drawn and again only
 * once its design changes, so no frame waits on one: a chunk of large signs takes some milliseconds each. Until its
 * new mesh is built, a sign is drawn as it was, or not yet at all. Kept by the sign, for as long as the client holds
 * it.
 */
public final class SignMeshes {
    private static final Map<SignBlockEntity, Drawn> DRAWN = new WeakHashMap<>();

    /** A sign's design as last asked for, its mesh being built, and the mesh it was drawn with before. */
    private record Drawn(Design design, CompletableFuture<TubeMesh> building, @Nullable TubeMesh before) {
        @Nullable
        TubeMesh latest() {
            TubeMesh built = building.getNow(null);
            return built != null ? built : before;
        }
    }

    private SignMeshes() {
    }

    /** The mesh a sign is drawn with, or null where it carries no design or none is built yet. Render thread only. */
    @Nullable
    public static TubeMesh of(SignBlockEntity sign) {
        Design design = sign.design();
        if (design == null) {
            return null;
        }
        Drawn drawn = DRAWN.get(sign);
        if (drawn == null || drawn.design() != design) {
            CompletableFuture<TubeMesh> building = CompletableFuture.supplyAsync(() -> TubeMesh.of(design))
                .exceptionally(SignMeshes::noMesh);
            drawn = new Drawn(design, building, drawn == null ? null : drawn.latest());
            DRAWN.put(sign, drawn);
        }
        return drawn.latest();
    }

    @Nullable
    private static TubeMesh noMesh(Throwable failure) {
        NeonArt.LOG.error("Could not build a neon sign's mesh", failure);
        return null;
    }
}
