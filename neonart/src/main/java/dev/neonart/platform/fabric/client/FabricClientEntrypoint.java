package dev.neonart.platform.fabric.client;

import dev.neonart.client.NeonArtClient;
import net.fabricmc.api.ClientModInitializer;

/** Starts Neon Art's client half on Fabric (fabric.mod.json's client entry point), after its main entry point. */
public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        NeonArtClient.init(new FabricClientPlatform());
    }
}
