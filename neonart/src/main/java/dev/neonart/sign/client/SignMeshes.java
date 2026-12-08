package dev.neonart.sign.client;

import dev.neonart.design.Building;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.tube.rules.TubeMesh;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.Util;

/**
 * The mesh each sign on the client is drawn with, built off the render thread when it is first drawn and again only
 * once its design changes, so no frame waits on one: a chunk of large signs takes some milliseconds each. Built on the
 * game's own background workers, a few named threads however many signs ask at once. Until its new mesh is built, a
 * sign is drawn as it was, or not yet at all. Kept by the sign, for as long as the client holds it.
 */
public final class SignMeshes {
    private static final Map<SignBlockEntity, Building<TubeMesh>> DRAWN = new WeakHashMap<>();

    private SignMeshes() {
    }

    /** The mesh a sign is drawn with, or null where it carries no design or none is built yet. Render thread only. */
    @Nullable
    public static TubeMesh of(SignBlockEntity sign) {
        Design design = sign.design();
        if (design == null) {
            return null;
        }
        Building<TubeMesh> drawn = Building.of(DRAWN.get(sign), design, TubeMesh::of, Util.backgroundExecutor(),
            "build a neon sign's mesh");
        DRAWN.put(sign, drawn);
        return drawn.latest();
    }
}
