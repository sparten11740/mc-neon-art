package dev.neonart.client;

import dev.neonart.NeonArt;
import dev.neonart.compat.Compat;
import dev.neonart.design.DesignLibrary;
import dev.neonart.designer.client.DesignerScreen;
import dev.neonart.effects.SignBuzz;
import dev.neonart.net.DesignPackets.EditRefused;
import dev.neonart.net.DesignPackets.OpenPlacedSign;
import dev.neonart.light.SignLights;
import dev.neonart.light.client.OverLight;
import dev.neonart.light.client.SignHalos;
import dev.neonart.sign.SignDesigns;
import dev.neonart.sign.SignItem;
import dev.neonart.sign.Signs;
import dev.neonart.sign.client.AfterPack;
import dev.neonart.sign.client.NeonSignRenderer;
import dev.neonart.sign.client.PixelPack;
import dev.neonart.sign.client.SignMeshes;
import dev.neonart.sign.client.SignPreview;
import dev.neonart.sign.client.SignView;
import dev.neonart.survival.SignCosts;
import net.minecraft.client.Minecraft;

/**
 * Starts Neon Art's client half, on a client only, once its common half has started: how its signs are drawn, which
 * level is the client's own, the only one whose signs cast light, and the integrations of the mods loaded beside it.
 */
public final class NeonArtClient {
    /**
     * The switch a sign's item model turns on, before 1.21.4, where it carries a design: its blank icon off, its lit
     * one on (tools/resources/sign.mjs writes both).
     */
    public static final String DESIGNED = "designed";

    private NeonArtClient() {
    }

    /** Hands the loader the client's drawing. */
    public static void init(ClientPlatform platform) {
        platform.blockEntityRenderer(Signs::blockEntityType, NeonSignRenderer::new);
        //? if <1.21.4
        platform.itemSwitch(Signs::item, DESIGNED, SignDesigns::carried);
        platform.resourcePack(PixelPack.NAME, PixelPack.TITLE);
        platform.replaceBlockOutline(SignPreview::outline);
        SignLights.inLevel(() -> Minecraft.getInstance().level);
        SignLights.seenThrough(new SignView());
        platform.everyTick(SignLights::clientTick);
        platform.everyTick(SignMeshes::clientTick);
        SignBuzz.heardBy(() -> Minecraft.getInstance().player);
        OverLight.writing(SignHalos::write);
        platform.afterLevel((view, camera) -> {
            if (OverLight.levelDrawn()) {
                AfterPack.draw(view, camera);
            }
        });
        SignItem.designedWith((hand, design) -> DesignerScreen.open(hand, design, platform::sendToServer));
        DesignerScreen.keptIn(DesignLibrary.in(platform.configDir().resolve(NeonArt.MOD_ID).resolve("designs")));
        platform.receive(OpenPlacedSign.TYPE,
            open -> DesignerScreen.openPlaced(open.anchor(), open.design(), platform::sendToServer));
        platform.receive(EditRefused.TYPE, refused -> DesignerScreen.refused());
        platform.everyTick(DesignerScreen::clientTick);
        platform.receive(SignCosts.FreeSigns.TYPE, told -> DesignerScreen.toldFree(told.free()));
        Compat.initClient(platform, platform::modVersion);
    }
}
