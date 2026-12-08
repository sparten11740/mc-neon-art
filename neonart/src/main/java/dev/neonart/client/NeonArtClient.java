package dev.neonart.client;

import dev.neonart.light.SignLights;
import dev.neonart.sign.Signs;
import dev.neonart.sign.client.NeonSignRenderer;
import net.minecraft.client.Minecraft;

/**
 * Starts Neon Art's client half, on a client only, once its common half has started: how its signs are drawn, and
 * which level is the client's own, the only one whose signs cast light.
 */
public final class NeonArtClient {
    private NeonArtClient() {
    }

    /** Hands the loader the client's drawing. */
    public static void init(ClientPlatform platform) {
        platform.blockEntityRenderer(Signs::blockEntityType, NeonSignRenderer::new);
        SignLights.inLevel(() -> Minecraft.getInstance().level);
    }
}
