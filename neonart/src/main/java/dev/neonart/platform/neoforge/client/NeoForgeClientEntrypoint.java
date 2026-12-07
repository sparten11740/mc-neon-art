package dev.neonart.platform.neoforge.client;

import dev.neonart.NeonArt;
import dev.neonart.client.NeonArtClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Starts Neon Art's client half on NeoForge, which makes one of these on a client only, beside its entry point. */
@Mod(value = NeonArt.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntrypoint {
    public NeoForgeClientEntrypoint(IEventBus modBus) {
        NeonArtClient.init(new NeoForgeClientPlatform(modBus));
    }
}
