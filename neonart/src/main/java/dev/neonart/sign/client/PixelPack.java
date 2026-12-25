package dev.neonart.sign.client;

import dev.neonart.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The resource pack in the jar that has every sign drawn in the game's own pixels
 * ({@link dev.neonart.tube.rules.TubeMesh#inPixels}), off until the player picks it: signs are while any pack in use
 * holds its one file, so other packs may ask for it too.
 */
public final class PixelPack {
    /** The folder the jar holds it in, under {@code resourcepacks/}. */
    public static final String NAME = "pixels";
    /** Its name among the game's resource packs. */
    public static final Component TITLE = Component.translatable("pack.neonart.pixels");
    private static final ResourceLocation ASKS = Mc.id("pixel_signs.json");

    private PixelPack() {
    }

    /** Whether a resource pack in use asks for signs in pixels. */
    static boolean on() {
        return Minecraft.getInstance().getResourceManager().getResource(ASKS).isPresent();
    }
}
