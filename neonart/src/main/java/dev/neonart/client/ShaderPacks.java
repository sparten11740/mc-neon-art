package dev.neonart.client;

import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;

/**
 * Whether a shader pack draws the world now, as the mod that loads packs says, where there is one. A pack puts
 * programs of its own in place of the game's shaders, which may drop faint texels or change colors.
 */
public final class ShaderPacks {
    @Nullable
    private static volatile BooleanSupplier asked;

    private ShaderPacks() {
    }

    /** Whether a mod that loads packs is here, which draws the world its own way even with no pack on. */
    public static boolean loadable() {
        return asked != null;
    }

    /** Whether a pack is on now. */
    public static boolean inUse() {
        BooleanSupplier mod = asked;
        return mod != null && mod.getAsBoolean();
    }

    /** Has the mod that loads packs say whether one is on, from now on. */
    public static void askedOf(BooleanSupplier mod) {
        asked = mod;
    }
}
