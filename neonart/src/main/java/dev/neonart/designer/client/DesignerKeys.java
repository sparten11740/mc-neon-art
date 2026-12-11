package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
//? if <26.3
import org.lwjgl.glfw.GLFW;
//? if >=1.21.11 {
/*import net.minecraft.client.input.KeyEvent;
*///?}

/**
 * The designer's keys as the version names them, the adapter between the game's key codes and the names {@link
 * dev.neonart.designer.rules.Gestures#keyOf} takes: GLFW's codes before 26.3, SDL's from it, and the letter a key's
 * layout types; whether the game runs on a Mac; and the steady clock the designer's asking and blinking go by.
 */
final class DesignerKeys {
    // Whether the game runs on a Mac, where Cmd is the shortcut modifier and a Ctrl+click a right click.
    static final boolean MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");
    // The keys a menu's options take, by Gestures.keyOf's names, while one is open.
    static final Set<String> MENU_KEYS = Set.of("up", "down", "left", "right", "enter", "tab");
    // The Menu key's code: SDL's scancode for it from 26.3, GLFW's key before.
    //? if >=26.3 {
    /*private static final int KEY_MENU = 101;
    *///?} else {
    private static final int KEY_MENU = GLFW.GLFW_KEY_MENU;
    //?}

    private DesignerKeys() {
    }

    /** The name Gestures.keyOf takes for a key, by the version's own key codes (SDL's from 26.3, GLFW's before). */
    static String named(int key) {
        return switch (key) {
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> "enter";
            case InputConstants.KEY_ESCAPE -> "escape";
            case InputConstants.KEY_DELETE -> "delete";
            case InputConstants.KEY_BACKSPACE -> "backspace";
            case InputConstants.KEY_Z -> "z";
            case InputConstants.KEY_Y -> "y";
            case InputConstants.KEY_A -> "a";
            case InputConstants.KEY_C -> "c";
            case InputConstants.KEY_X -> "x";
            case InputConstants.KEY_V -> "v";
            case InputConstants.KEY_D -> "d";
            case InputConstants.KEY_F10 -> "f10";
            case KEY_MENU -> "menu";
            case InputConstants.KEY_LEFT -> "left";
            case InputConstants.KEY_RIGHT -> "right";
            case InputConstants.KEY_UP -> "up";
            case InputConstants.KEY_HOME -> "home";
            case InputConstants.KEY_END -> "end";
            case InputConstants.KEY_DOWN -> "down";
            case InputConstants.KEY_TAB -> "tab";
            default -> "";
        };
    }

    //? if >=26.3 {
    /*// The letter a key's layout types: from 26.3, SDL's keycode for it, the character it types unshifted.
    @Nullable
    static String typed(KeyEvent event) {
        return Character.isValidCodePoint(event.keycode()) ? Character.toString(event.keycode()) : null;
    }
    *///?} else if >=1.21.11 {
    /*// The letter a key's layout types, as GLFW names it, as the game names keys.
    @Nullable
    static String typed(KeyEvent event) {
        return GLFW.glfwGetKeyName(event.key(), -1);
    }
    *///?}

    /** The moment, in milliseconds, for Escape's asking: a steady clock, not the wall's. */
    static long now() {
        return System.nanoTime() / 1_000_000L;
    }
}
