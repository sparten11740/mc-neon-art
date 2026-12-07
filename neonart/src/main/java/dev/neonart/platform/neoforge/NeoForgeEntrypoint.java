package dev.neonart.platform.neoforge;

import dev.neonart.NeonArt;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Starts Neon Art on NeoForge, which makes one of these as it loads the mod, on the client and on a server. */
@Mod(NeonArt.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus) {
        NeonArt.init(new NeoForgePlatform(modBus));
    }
}
