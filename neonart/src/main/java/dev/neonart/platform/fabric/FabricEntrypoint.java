package dev.neonart.platform.fabric;

import dev.neonart.NeonArt;
import net.fabricmc.api.ModInitializer;

/** Starts Neon Art on Fabric, on the client and on a dedicated server (fabric.mod.json's main entry point). */
public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        NeonArt.init(new FabricPlatform());
    }
}
