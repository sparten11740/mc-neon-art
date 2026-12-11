package dev.neonart.designer.client;

import dev.neonart.NeonArt;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * The designer's words in the player's language, by their names under the designer's keys (written from
 * tools/resources/designer.mjs): a label by its name, words filled in with what they tell, and the names of the keys
 * the hints and menus give.
 */
final class Labels {
    private static final String KEY = NeonArt.MOD_ID + ".designer.";
    // The shortcut modifier's name, as the hints say it and the keyboard labels it: Cmd on a Mac; elsewhere Ctrl, Strg
    // in German.
    static final Component SHORTCUT = of(DesignerKeys.MAC ? "shortcut.mac" : "shortcut.other");
    // The Delete key's name as the keyboard labels it: a Mac's is the one left of its Backspace.
    static final Component DELETE_KEY = of(DesignerKeys.MAC ? "key.delete.mac" : "key.delete.other");

    private Labels() {
    }

    /** A label by its name, lowercased, as an enum constant's name may be given. */
    static Component of(String name) {
        return Component.translatable(KEY + name.toLowerCase(Locale.ROOT));
    }

    /** Words by their name, as it is, filled in with what they tell. */
    static Component said(String name, Object... args) {
        return Component.translatable(KEY + name, args);
    }
}
