package dev.neonart.designer.client;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Switching;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.Editor;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Line;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.Button;

/**
 * The settings the designer's buttons open as menus: the next tube's effect, the text tool's font, what stands behind
 * the design's tubes and how it answers redstone, the one in force marked; a pick sets it, and the selected tube's
 * while editing.
 */
final class SettingMenus {
    // The backings as the menu lists them: the board, which most signs take, first, none last.
    private static final List<Backing> BACKINGS = List.of(Backing.BOARD, Backing.ACRYLIC, Backing.NONE);
    private final DesignerHost host;
    private final MenuPart menus;

    /** The settings' menus on a screen, opened through its menus. */
    SettingMenus(DesignerHost host, MenuPart menus) {
        this.host = host;
        this.menus = menus;
    }

    // The editor as the gestures hold it now.
    private Editor editor() {
        return host.gestures().editor();
    }

    /**
     * The effects in a menu to the effect button's left, the next tube's selected: a pick sets the next tube's, and the
     * selected tube's while editing.
     */
    void effect(Button from) {
        menus.toggle(from, Arrays.stream(Effect.values()).map(effect -> new MenuPart.Option(
            Labels.of("effect." + effect.name()), SettingWords.effect(effect), ChromeIcons.of(effect),
            Labels.of("effect." + effect.name() + ".about"), () -> menus.picked(editor().animated(effect)),
            () -> editor().effect() == effect)).toList(), false);
    }

    /**
     * The fonts in a menu to the font button's left, the text tool's selected: a pick takes up the text tool in it,
     * text typed on the board taking it at once; where that raises the letters to the font's smallest height, the hint
     * says so a while.
     */
    void font(Button from) {
        menus.toggle(from, Arrays.stream(Lettering.Style.values()).map(style -> new MenuPart.Option(
            Labels.of("font." + style.name()), SettingWords.font(style), ChromeIcons.of(style),
            Labels.said("font." + style.name().toLowerCase(Locale.ROOT) + ".about", style.smallest()),
            () -> pickFont(style), () -> editor().line().style() == style)).toList(), false);
    }

    // A font picked from the font menu, as font tells.
    private void pickFont(Lettering.Style style) {
        Editor changed = editor().inStyle(style);
        menus.picked(changed);
        Line line = changed.line();
        if (line.height() > line.asked()) {
            host.tell(Labels.said("font.raised", SettingWords.font(style), line.height()));
        }
    }

    /**
     * The backings in a menu under the backing button, board first, the design's selected: a pick sets it
     * (docs/backlog/28-acrylic-and-wire-frame.md).
     */
    void backing(Button from) {
        menus.toggle(from, BACKINGS.stream().map(backing -> new MenuPart.Option(
            Labels.of("backing." + backing.name()), Labels.of("backing." + backing.name()).getString(),
            ChromeIcons.of(backing), Labels.of("backing." + backing.name() + ".about"),
            () -> menus.picked(editor().backed(backing)), () -> editor().design().backing() == backing))
            .toList(), true);
    }

    /** The ways of answering redstone in a menu under the redstone button, the design's selected: a pick sets it. */
    void switching(Button from) {
        menus.toggle(from, Arrays.stream(Switching.values()).map(switching -> new MenuPart.Option(
            Labels.of("switching." + switching.name()), Labels.of("switching." + switching.name()).getString(),
            ChromeIcons.of(switching), Labels.of("switching." + switching.name() + ".about"),
            () -> menus.picked(editor().switched(switching)), () -> editor().design().switching() == switching))
            .toList(), true);
    }
}
