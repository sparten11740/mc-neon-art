package dev.neonart.platform.fabric;

import dev.neonart.NeonArt;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.Signs;
import net.fabricmc.api.ModInitializer;
//? if >=26.1 {
/*import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
*///?} else
import net.fabricmc.fabric.api.registry.LandPathNodeTypesRegistry;

/** Starts Neon Art on Fabric, on the client and on a dedicated server (fabric.mod.json's main entry point). */
public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        NeonArt.init(new FabricPlatform());
        // How mobs find their way through a sign's cells, as NeoForge asks the block; neighbors as the game finds them.
        //? if >=26.1 {
        /*LandPathTypeRegistry.registerDynamic(Signs.block(), (state, level, pos, neighbor) ->
            neighbor ? null : SignBlock.pathType(state, level, pos));
        *///?} else {
        LandPathNodeTypesRegistry.registerDynamic(Signs.block(), (state, level, pos, neighbor) ->
            neighbor ? null : SignBlock.pathType(state, level, pos));
        //?}
    }
}
