package dev.neonart.client;

import dev.neonart.sign.Signs;
import dev.neonart.sign.client.NeonSignRenderer;

/** Starts Neon Art's client half, on a client only, once its common half has started: how its signs are drawn. */
public final class NeonArtClient {
    private NeonArtClient() {
    }

    /** Hands the loader the client's drawing. */
    public static void init(ClientPlatform platform) {
        platform.blockEntityRenderer(Signs::blockEntityType, NeonSignRenderer::new);
    }
}
