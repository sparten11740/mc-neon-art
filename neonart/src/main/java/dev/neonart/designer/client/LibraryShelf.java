package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.neonart.design.DesignLibrary;
import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.LibraryPicker;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * The library's shelf on the designer's screen, round its panel ({@link LibraryPanel}): the Templates and Saved tabs
 * along its top, and on Saved the name to save the design under and Save, shown while the panel is open; where the
 * panel lies; and what a click on it does: a design opened, or one asked about and deleted.
 */
final class LibraryShelf {
    private final DesignerHost host;
    private final LibraryPanel library;
    // Whether the design's size is fixed, as a placed sign's is: a design of another size isn't opened.
    private final boolean sizeFixed;
    // The library's tabs, and on Saved the name to save the design under, typed, and Save.
    private Button templatesTab;
    private Button savedTab;
    private NeonField nameBox;
    private Button saveButton;

    /** The shelf round a screen's library panel, the design's size fixed or not. */
    LibraryShelf(DesignerHost host, LibraryPanel library, boolean sizeFixed) {
        this.host = host;
        this.library = library;
        this.sizeFixed = sizeFixed;
    }

    /** The shelf's tabs, name and Save added where the layout puts them, shown while the panel is. */
    void add(DesignerLayout at) {
        templatesTab = host.added(tabButton(Labels.of("library.tab.templates"), LibraryPanel.Tab.TEMPLATES,
            at.templates()));
        savedTab = host.added(tabButton(Labels.of("library.tab.saved"), LibraryPanel.Tab.SAVED, at.saved()));
        nameBox = host.added(field(at.name(), Labels.of("name")));
        nameBox.setMaxLength(DesignLibrary.LONGEST_NAME);
        nameBox.hinted(Labels.of("name.hint"));
        saveButton = host.added(NeonButton.of(Labels.of("save"), this::save, at.save()));
        shelved();
    }

    /** Whether the name field has the keyboard, which takes every key but Enter, which saves, and Escape. */
    boolean naming() {
        return nameBox.isFocused();
    }

    /** The designs in the library by name, a template's marked *, joined by |, for the play tests. */
    String entriesReport() {
        return library.entries().stream().map(entry -> entry.name() + (entry.template() ? "*" : ""))
            .collect(Collectors.joining("|"));
    }

    /**
     * Where the panel lies while it is open, its cards' side, how far it is scrolled, its rows shown and cards across,
     * and a card's step across and down, for the play tests; else empty.
     */
    String panelReport() {
        return shown().map(panel -> panel.left() + "," + panel.top() + "," + panel.card() + "," + panel.scroll() + ","
            + panel.rowsShown() + "," + panel.across() + "," + (panel.card() + LibraryPicker.GAP) + ","
            + (panel.cardHeight() + LibraryPicker.GAP)).orElse("");
    }

    /** The tab the panel shows while it is open, for the play tests; else empty. */
    String tabReport() {
        return library.isOpen() ? library.tab().name().toLowerCase(Locale.ROOT) : "";
    }

    // A tab of the library: picking it, chosen while the panel shows it.
    private NeonButton tabButton(Component label, LibraryPanel.Tab tab, Box box) {
        return NeonButton.of(label, () -> showTab(tab), box).chosenWhile(() -> library.tab() == tab);
    }

    private NeonField field(Box box, Component label) {
        return new NeonField(host.font(), box.x(), box.y(), box.width(), box.height(), label);
    }

    /**
     * The library's tabs shown while its panel is open, its name field and Save while it shows Saved, and the keyboard
     * taken from those as they hide.
     */
    void shelved() {
        boolean open = library.isOpen();
        Widgets.show(templatesTab, open);
        Widgets.show(savedTab, open);
        open = open && library.tab() == LibraryPanel.Tab.SAVED;
        Widgets.show(nameBox, open);
        Widgets.show(saveButton, open);
        if (!open && (host.focused() == nameBox || host.focused() == saveButton)) {
            host.focus(null);
        }
    }

    /** Everything said of the library in the hint, of the widest name it shows, for the room it may take. */
    static Stream<Component> hints() {
        String name = "W".repeat(DesignLibrary.LONGEST_NAME);
        return Stream.of("saved", "replace", "replaced", "not_saved", "no_name", "no_library", "deleted", "not_deleted",
            "template_kept", "hint.template", "hint.template.on_while_powered", "hint.template.off_while_powered",
            "hint.saved", "hint.asking", "hint.tab.templates", "hint.tab.saved", "opened", "wrong_size")
            .map(said -> LibraryPanel.said(said, name, 8, 6, 8, 6));
    }

    // A tab of the library picked, and what was said of the library let go, for the hint to name the design under the
    // mouse.
    private void showTab(LibraryPanel.Tab tab) {
        host.hush();
        library.show(tab);
        shelved();
    }

    /** The design saved in the library under the name typed, what came of it said in the hint. */
    void save() {
        host.tell(library.save(nameBox.getValue(), host.gestures().editor().finished().design(), DesignerKeys.now()));
    }

    /** The library panel while it is open, on the stage under its tabs, and on Saved under its name and Save. */
    Optional<LibraryPicker> shown() {
        DesignerLayout at = host.controls();
        int[] shelf = (library.tab() == LibraryPanel.Tab.SAVED ? at.shelf() : at.templateShelf()).corners();
        return library.shown(new int[] {shelf[0] + DesignerLayout.TRAY, shelf[1], shelf[2] - DesignerLayout.TRAY,
            shelf[3] - DesignerLayout.TRAY});
    }

    /**
     * A click on the library panel: a design opened, in place of the one in the designer as one change, the panel
     * shut, unless the size is fixed and the design's another; a right click on one asking to delete it, or deleting
     * it; a click off them shutting the panel.
     */
    void pressed(LibraryPicker panel, double x, double y, int button) {
        Optional<LibraryPanel.Entry> entry = library.entryAt(panel, x, y);
        if (entry.isEmpty()) {
            library.close();
            return;
        }
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            library.rightClicked(entry.get()).ifPresent(host::tell);
            return;
        }
        Design design = entry.get().design();
        Design now = host.gestures().editor().design();
        if (sizeFixed && (design.width() != now.width() || design.height() != now.height())) {
            host.tell(LibraryPanel.said("wrong_size", entry.get().name(), design.width(), design.height(), now.width(),
                now.height()));
            return;
        }
        host.edit(host.gestures().editor().replaced(design));
        library.opened(entry.get());
        library.close();
        host.tell(LibraryPanel.said("opened", entry.get().name()));
    }
}
