package dev.neonart.designer.client;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Switching;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.ChromeIcons.Icon;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Key;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * The designer's toolbar: along the top, the sign's size, its board, its frame, how it answers redstone, the hours it
 * is lit, undo, redo and the library; down the rail, the tools, the shapes panel and Clear. Each frame the top row's
 * faces follow the design.
 */
final class ToolbarPart {
    private final DesignerHost host;
    private final SizePickerPart sizes;
    private final SettingMenus settings;
    private final FramePart frames;
    private final DayDialPart dial;
    private final ShapesPart shapes;
    private final LibraryPanel library;
    private final MenuPart menus;
    // Whether the design's size is fixed, as a placed sign's is: the size button is then shown, not pressed.
    private final boolean sizeFixed;
    private Button sizeButton;
    private Button undoButton;
    private Button redoButton;
    private Button boardButton;
    private Button frameButton;
    private Button switchingButton;
    private Button hoursButton;

    /**
     * The toolbar of a screen, opening its size picker, frame menu, switching menu, day's dial, shapes panel and
     * library panel.
     */
    ToolbarPart(DesignerHost host, SizePickerPart sizes, SettingMenus settings, FramePart frames, DayDialPart dial,
        ShapesPart shapes, LibraryPanel library, MenuPart menus, boolean sizeFixed) {
        this.host = host;
        this.sizes = sizes;
        this.settings = settings;
        this.frames = frames;
        this.dial = dial;
        this.shapes = shapes;
        this.library = library;
        this.menus = menus;
        this.sizeFixed = sizeFixed;
    }

    /** The toolbar's buttons added to the screen where the layout puts them, the top row's first, then the rail's. */
    void add(DesignerLayout at) {
        sizeButton = host.added(NeonButton.of(sizeLabel(), () -> sizes.toggle(sizeButton), at.size()));
        sizeButton.active = !sizeFixed;
        boardButton = host.added(worded(NeonButton.of(boardLabel(), this::toggleBoard, at.board())
            .icon(Icon.BOARD, host.icons()).onWhile(() -> host.gestures().editor().design().backing() == Backing.BOARD),
            at.board(), () -> Labels.of("board").getString()));
        frameButton = host.added(worded(NeonButton.of(frames.label(), () -> frames.toggle(frameButton), at.frame())
            .icon(frames::icon, host.icons()).onWhile(frames::framed), at.frame(),
            () -> Labels.of("frame").getString()));
        switchingButton = host.added(worded(NeonButton.of(switchingLabel(),
            () -> settings.switching(switchingButton), at.redstone())
            .icon(() -> ChromeIcons.of(host.gestures().editor().design().switching()), host.icons())
            .onWhile(() -> host.gestures().editor().design().switching() != Switching.ALWAYS_ON), at.redstone(),
            () -> switchingLabel().getString()));
        hoursButton = host.added(worded(NeonButton.of(hoursLabel(), () -> dial.toggle(hoursButton), at.hours())
            .icon(Icon.CLOCK, host.icons())
            .onWhile(() -> !host.gestures().editor().design().litHours().allDay()), at.hours(),
            () -> DayDialPart.words(host.gestures().editor().design().litHours()).getString()));
        undoButton = host.added(NeonButton.of(Labels.of("undo"), () -> host.keyGesture(Key.UNDO), at.undo())
            .icon(Icon.UNDO, host.icons()));
        redoButton = host.added(NeonButton.of(Labels.of("redo"), () -> host.keyGesture(Key.REDO), at.redo())
            .icon(Icon.REDO, host.icons()));
        host.added(NeonButton.of(Labels.of("open"), this::toggleLibrary, at.library())
            .icon(Icon.LIBRARY, host.icons()).onWhile(library::isOpen));
        host.added(railButton(Labels.of(Tool.DRAW.name()), () -> take(Tool.DRAW), at.tools().get(0), Icon.DRAW)
            .chosenWhile(() -> !shapes.isOpen() && host.gestures().editor().tool() == Tool.DRAW));
        host.added(railButton(Labels.of(Tool.EDIT.name()), () -> take(Tool.EDIT), at.tools().get(1), Icon.EDIT)
            .chosenWhile(() -> !shapes.isOpen() && host.gestures().editor().tool() == Tool.EDIT));
        host.added(railButton(Labels.of("shapes"), this::toggleShapes, at.tools().get(2), Icon.SHAPES)
            .chosenWhile(() -> shapes.isOpen() || host.gestures().editor().tool() == Tool.SHAPE));
        host.added(railButton(Labels.of("text"), () -> take(Tool.TEXT), at.tools().get(3), Icon.TEXT)
            .chosenWhile(() -> !shapes.isOpen() && host.gestures().editor().tool() == Tool.TEXT));
        host.added(railButton(Labels.of("clear"), () -> host.edit(host.gestures().editor().cleared()), at.clear(),
            Icon.CLEAR));
    }

    /**
     * While the hours button is shown and pointed at, or has the keyboard's focus where the keyboard was used last,
     * whether the design's hours light it now and when that turns; nothing all day, so an icon alone is named instead.
     */
    Optional<Component> hoursHint() {
        boolean pointed = hoursButton.isHovered() || host.keyboardLast() && hoursButton.isFocused();
        return Widgets.shown(hoursButton) && pointed ? dial.now() : Optional.empty();
    }

    /** The top row's faces as the editor is now: undo and redo pressable while there is a change to undo or redo. */
    void refresh(Editor editor) {
        undoButton.active = editor.history().canUndo();
        redoButton.active = editor.history().canRedo();
        sizeButton.setMessage(sizeLabel());
        boardButton.setMessage(boardLabel());
        frames.refresh(editor);
        frameButton.setMessage(frames.label());
        switchingButton.setMessage(switchingLabel());
        hoursButton.setMessage(hoursLabel());
    }

    // A button of the rail: its icon, and its name beside it where the layout gave the rail room for names.
    private NeonButton railButton(Component label, Runnable pressed, Box box, Icon icon) {
        return worded(NeonButton.of(label, pressed, box).icon(icon, host.icons()), box, label::getString);
    }

    // A button with an icon showing words beside it where the layout gave it their room, the icon alone elsewhere.
    private static NeonButton worded(NeonButton button, Box box, Supplier<String> words) {
        return box.width() > DesignerLayout.BUTTON ? button.showing(words) : button;
    }

    private Component sizeLabel() {
        Design design = host.gestures().editor().design();
        return Labels.said("size", design.width(), design.height());
    }

    private Component boardLabel() {
        return Labels.of(host.gestures().editor().design().backing() == Backing.BOARD ? "board.on" : "board.off");
    }

    // How the design answers redstone, which the switching button shows.
    private Component switchingLabel() {
        return Labels.of("switching." + host.gestures().editor().design().switching().name());
    }

    // The hours the design is lit, which the hours button says.
    private Component hoursLabel() {
        return Labels.said("hours", DayDialPart.words(host.gestures().editor().design().litHours()));
    }

    // A tool taken up from the rail, to work on the grid: the panels shut off it. Taking up another than the text tool
    // sets what was typed on the board.
    private void take(Tool tool) {
        host.panelsShut();
        host.edit(host.gestures().editor().using(tool));
    }

    private void toggleShapes() {
        shapes.toggle();
        library.close();
        sizes.close();
        menus.shut();
    }

    // The library panel opened, read afresh, or shut; the shapes panel, the size picker and the menu shut, and what was
    // said of the library let go, for the hint to name the design under the mouse.
    private void toggleLibrary() {
        shapes.close();
        sizes.close();
        menus.shut();
        host.hush();
        library.toggle();
    }

    private void toggleBoard() {
        Backing now = host.gestures().editor().design().backing();
        host.edit(host.gestures().editor().backed(now == Backing.BOARD ? Backing.NONE : Backing.BOARD));
    }
}
