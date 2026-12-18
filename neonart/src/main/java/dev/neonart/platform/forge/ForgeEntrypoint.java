package dev.neonart.platform.forge;

import dev.neonart.NeonArt;
import dev.neonart.client.NeonArtClient;
import dev.neonart.platform.forge.client.ForgeClientPlatform;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Starts Neon Art on Forge 1.20.1, which makes one of these as it loads the mod, on the client and on a server. Its
 * constructor takes nothing: NeoForge 47.1, which also loads this jar, cannot fill the constructor parameters later
 * releases of Forge can, and crashes on them.
 */
@Mod(NeonArt.MOD_ID)
public final class ForgeEntrypoint {
    public ForgeEntrypoint() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        // The server list shows a server as one to join by the protocol, as the packets' channel does, not the version.
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class, () ->
            new IExtensionPoint.DisplayTest(() -> NeonArt.PROTOCOL,
                (theirs, server) -> NeonArt.PROTOCOL.equals(theirs)));
        NeonArt.init(new ForgePlatform(modBus));
        if (FMLEnvironment.dist.isClient()) {
            NeonArtClient.init(new ForgeClientPlatform(modBus));
        }
    }
}
