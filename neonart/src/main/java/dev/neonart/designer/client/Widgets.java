package dev.neonart.designer.client;

import net.minecraft.client.gui.components.AbstractWidget;

/** Whether a widget is shown, asked and set through its methods from 26.4, where its field is the game's own. */
final class Widgets {
    private Widgets() {
    }

    /** Whether a widget is shown. */
    static boolean shown(AbstractWidget widget) {
        //? if >=26.4 {
        /*return widget.isVisible();
        *///?} else
        return widget.visible;
    }

    /** Shows a widget, or hides it. */
    static void show(AbstractWidget widget, boolean shown) {
        //? if >=26.4 {
        /*widget.setVisible(shown);
        *///?} else
        widget.visible = shown;
    }
}
