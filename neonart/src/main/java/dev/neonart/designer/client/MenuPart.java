package dev.neonart.designer.client;

import dev.neonart.designer.rules.ButtonFace;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.ChromeIcons.Icon;
import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

/**
 * The designer's menus, one open at a time over the stage: a column of options opened from a button, under it or to
 * its left, or at a place, each a button among the screen's widgets while it is open, greyed where it would do
 * nothing. The keyboard's focus stays among its live options; a pick shuts it before the next frame, and so do a click
 * off it, a key doing something else, and another control opening.
 */
final class MenuPart {
    private final DesignerHost host;
    // The menu open, the button it opened from, its options among the widgets while it is, what they offer, and
    // whether one was picked, to shut it before the next frame, the click that picked it still being handled.
    @Nullable
    private Menu menu;
    @Nullable
    private Button menuButton;
    private List<NeonButton> menuOptions = List.of();
    private List<Option> menuOffers = List.of();
    private boolean menuPicked;
    // Whether the keyboard's focus was taken off the options to something else the menu offers, as an end of the
    // day's dial, so shutting gives it back to the menu's button as from an option.
    private boolean focusAside;

    /** The menus of a screen, none open. */
    MenuPart(DesignerHost host) {
        this.host = host;
    }

    /**
     * A setting a menu offers, or something it does: its label, the words its button shows, beside its icon where it
     * has one, what it does, said under the mouse, what picking it does, whether it holds, and whether it would do
     * anything, greyed where it wouldn't.
     */
    record Option(Component label, String words, @Nullable Icon icon, Component about, Runnable pick,
        BooleanSupplier holds, boolean live) {
        /** A setting, which always takes a pick. */
        Option(Component label, String words, @Nullable Icon icon, Component about, Runnable pick,
            BooleanSupplier holds) {
            this(label, words, icon, about, pick, holds, true);
        }
    }

    /** None open, as the screen lays its widgets out afresh and the options went with the rest. */
    void reset() {
        menu = null;
        menuButton = null;
        menuOptions = List.of();
        menuOffers = List.of();
        menuPicked = false;
        focusAside = false;
    }

    /** Whether a menu is open. */
    boolean isOpen() {
        return menu != null;
    }

    /** Whether a place on the screen lies on the open menu. */
    boolean contains(double x, double y) {
        return menu != null && menu.contains(x, y);
    }

    /** The open menu's frame as left, top, right, bottom; null while none is. */
    @Nullable
    int[] frame() {
        return menu == null ? null : menu.frame().corners();
    }

    /** Whether a widget is one of the open menu's options. */
    boolean holds(GuiEventListener widget) {
        return menuOptions.contains(widget);
    }

    /** The keyboard's focus on the first option offering what is asked, if any does. */
    void focus(Predicate<Option> asked) {
        for (int i = 0; i < menuOffers.size(); i++) {
            if (asked.test(menuOffers.get(i))) {
                host.focus(menuOptions.get(i));
                return;
            }
        }
    }

    /** The place among the open menu's options of the one with the keyboard's focus; -1 where none has it. */
    int focusedAt() {
        return host.focused() == null ? -1 : menuOptions.indexOf(host.focused());
    }

    /** The keyboard's focus on the open menu's option at a place among them. */
    void focusAt(int at) {
        focusAside = false;
        host.focus(menuOptions.get(at));
    }

    /**
     * The keyboard's focus taken off the options to something else the open menu offers, which keeps it itself, so
     * Enter presses no option; shutting the menu gives it back to the menu's button.
     */
    void focusAside() {
        focusAside = true;
        host.focus(null);
    }

    /** Something picked that the menu does, done: the menu shut before the next frame is drawn. */
    void shutAfterPick() {
        menuPicked = true;
    }

    /** Before each frame: a menu an option was picked from shut. */
    void beforeFrame() {
        if (menuPicked) {
            shut();
        }
    }

    /** The open menu over the stage: a popup round its options, their glow under them. */
    void draw(GuiGraphics graphics) {
        if (menu == null) {
            return;
        }
        Box frame = menu.frame();
        Paint.fill(graphics, Chrome.popup(frame.x(), frame.y(), frame.right(), frame.bottom()));
        menuOptions.forEach(option -> Paint.fill(graphics, option.glow()));
    }

    /**
     * A menu opened from its button, or shut where it is the one open: its options as wide as the widest's words and
     * any icons need, under the button or to its left, within the stage, the size picker and the panels shut; the
     * keyboard's focus on the option holding now while the keyboard was used last.
     */
    void toggle(Button button, List<Option> offers, boolean below) {
        toggle(button, offers, 0, (at, across) -> below ? Menu.below(at, across, offers.size(), host.controls().room())
            : Menu.beside(at, across, offers.size(), host.controls().room()));
    }

    /**
     * A menu opened under its button, as {@link #toggle(Button, List, boolean)} opens one, its options at least so
     * wide, with room kept at their left inside its frame, so many units across and up, for a picture of what they
     * set.
     */
    void toggle(Button button, List<Option> offers, int least, int roomAcross, int roomUp) {
        toggle(button, offers, least, (at, across) -> Menu.belowBeside(at, across, offers.size(), roomAcross, roomUp,
            host.controls().room()));
    }

    /**
     * A menu opened under its button, as {@link #toggle(Button, List, boolean)} opens one, in as few columns as keep it
     * within the stage ({@link Menu#belowInColumns}).
     */
    void toggleInColumns(Button button, List<Option> offers) {
        toggle(button, offers, 0, (at, across) -> Menu.belowInColumns(at, across, offers.size(),
            host.controls().room()));
    }

    // A menu opened from its button where a layout puts it, given the button's box and the options' width, its
    // options at least so wide, or shut.
    private void toggle(Button button, List<Option> offers, int least, BiFunction<Box, Integer, Menu> laid) {
        boolean again = menuButton == button;
        host.allShut();
        if (again) {
            return;
        }
        boolean icons = offers.stream().anyMatch(offer -> offer.icon() != null);
        int across = Math.max(Math.max(least, button.getWidth()), ButtonFace.width(icons, offers.stream()
            .mapToInt(offer -> host.font().width(offer.words())).max().orElse(0)));
        open(laid.apply(new Box(button.getX(), button.getY(), button.getWidth(), button.getHeight()), across), button,
            offers);
        if (host.keyboardLast()) {
            focus(offer -> offer.holds().getAsBoolean());
        }
    }

    /**
     * The open menu's options offered afresh, as what they say has changed: where they lie kept, and the keyboard's
     * focus on the same place among them.
     */
    void refresh(List<Option> offers) {
        if (menu == null) {
            return;
        }
        int focusedAt = focusedAt();
        boolean aside = focusAside;
        menuOptions.forEach(host::dropped);
        open(menu, menuButton, offers);
        focusAside = aside;
        if (focusedAt >= 0) {
            host.focus(menuOptions.get(focusedAt));
        }
    }

    /** Whether the menu open is the one a button opened. */
    boolean openFrom(Button button) {
        return menu != null && menuButton == button;
    }

    /**
     * The place among the open menu's options of the one under the mouse, or the one with the keyboard's focus while
     * the keyboard was used last; -1 where neither is.
     */
    int pointed() {
        boolean keyboard = host.keyboardLast();
        for (int i = 0; i < menuOptions.size(); i++) {
            NeonButton option = menuOptions.get(i);
            if (option.isHovered() || keyboard && option.isFocused()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * A menu opened where it lies, from its button or none: its options among the widgets, greyed where they would do
     * nothing.
     */
    void open(Menu opened, @Nullable Button from, List<Option> offers) {
        menu = opened;
        menuButton = from;
        menuOffers = offers;
        focusAside = false;
        List<NeonButton> options = new ArrayList<>();
        for (int i = 0; i < offers.size(); i++) {
            Option offer = offers.get(i);
            NeonButton option = NeonButton.of(offer.label(), offer.pick(), menu.options().get(i))
                .chosenWhile(offer.holds()).showing(offer::words);
            option.active = offer.live();
            options.add(host.added(offer.icon() == null ? option : option.icon(offer.icon(), host.icons())));
        }
        menuOptions = List.copyOf(options);
    }

    /**
     * A key while a menu is open: Up and Down, and Tab and Shift+Tab, step the keyboard's focus among its live options,
     * round the ends; Enter presses the one with the focus, the screen taking it, and nothing else; Left and Right do
     * nothing. The focus never leaves the menu for a button behind it, which Enter would press.
     */
    boolean keyed(String name, boolean shift) {
        GuiEventListener focused = host.focused();
        int at = focused == null ? -1 : menuOptions.indexOf(focused);
        if (name.equals("enter")) {
            return at < 0;
        }
        boolean sideways = name.equals("left") || name.equals("right");
        boolean back = name.equals("up") || name.equals("tab") && shift;
        int next = sideways ? -1
            : Menu.stepped(menuOptions.stream().map(option -> option.active).toList(), at, back);
        if (next >= 0) {
            focusAt(next);
        }
        return true;
    }

    /**
     * A setting picked from the menu: the design changed, and the menu shut before the next frame is drawn, as the
     * click that picked it is still being handled among the widgets.
     */
    void picked(Editor changed) {
        host.edit(changed);
        menuPicked = true;
    }

    /** The menu shut, its options taken off the screen, the keyboard's focus back on its button where it was on one. */
    void shut() {
        // List.of's lists refuse to look for null, which the focus is while nothing has it.
        boolean focused = focusAside || host.focused() != null && menuOptions.contains(host.focused());
        menuOptions.forEach(host::dropped);
        if (focused) {
            host.focus(host.keyboardLast() ? menuButton : null);
        }
        menu = null;
        menuButton = null;
        menuOptions = List.of();
        menuOffers = List.of();
        menuPicked = false;
        focusAside = false;
    }

    /** The open menu's options by their words, the one holding marked *, split by |, for the play tests. */
    String report() {
        return menuOffers.stream().map(offer -> offer.words() + (offer.holds().getAsBoolean() ? "*" : "")
            + (offer.live() ? "" : "~")).collect(Collectors.joining("|"));
    }

    /**
     * What the menu's option under the mouse does, or the one with the keyboard's focus while the keyboard was used
     * last.
     */
    Optional<Component> aboutUnderMouse() {
        int pointed = pointed();
        return pointed < 0 ? Optional.empty() : Optional.of(menuOffers.get(pointed).about());
    }
}
