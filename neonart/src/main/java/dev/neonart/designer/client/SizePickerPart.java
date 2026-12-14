package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Framing;
import dev.neonart.designer.rules.SizePicker;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * The designer's size picker: a popup opened from the size button over the stage, unless the design's size is fixed,
 * as a placed sign's is, of a cell for every size up to the largest sign; a click on one makes the design that size,
 * and what that drops, its tubes and its frame, is said under the mouse before and in the hint after.
 */
final class SizePickerPart {
    // The size picker's cells, and how near a point a click finds it, in the screen's units.
    private static final int PICKER_CELL = 12;
    // How far the size picker's cells stand in from its frame's outer edge.
    private static final int PICKER_INSET = 2;
    private final DesignerHost host;
    // Whether the design's size is fixed, as a placed sign's is: the picker never opens.
    private final boolean sizeFixed;
    // The picker while it is open; null while it is shut.
    @Nullable
    private SizePicker picker;
    // What each size the mouse has rested on would drop, worked out once a size for the design it was worked out
    // for, as the frame's trial costs traces of the design: not again each frame, nor as the mouse comes back.
    @Nullable
    private Design hovered;
    private final Map<SizePicker.Size, Optional<Component>> drops = new HashMap<>();

    /** The picker, shut, on a screen, for a design whose size is fixed or not. */
    SizePickerPart(DesignerHost host, boolean sizeFixed) {
        this.host = host;
        this.sizeFixed = sizeFixed;
    }

    /** Whether the picker is open. */
    boolean isOpen() {
        return picker != null;
    }

    /** The picker shut. */
    void close() {
        picker = null;
    }

    /** A press while the picker is open: the size under it picked, if any, and the picker shut; taken either way. */
    boolean pressed(double x, double y) {
        picker.sizeAt(x, y).ifPresent(this::sized);
        picker = null;
        return true;
    }

    /** What the size under the mouse would drop, said while the picker is open; none elsewhere, or where none drop. */
    Optional<Component> dropping(double x, double y) {
        return picker == null ? Optional.empty() : picker.sizeAt(x, y).flatMap(this::dropping);
    }

    /** Everything a resize may say it drops, for the room the hint may take: the widest size, the most tubes. */
    static Stream<Component> hints() {
        SizePicker.Size widest = new SizePicker.Size(Limits.MAX_WIDTH, Limits.MAX_HEIGHT);
        return Stream.of(true, false).flatMap(frame -> Stream.of(true, false).flatMap(naming -> Stream.of(0, 1,
            Limits.MAX_TUBES).filter(dropped -> frame || dropped > 0)
            .map(dropped -> said(widest, frame, dropped, naming ? "size.drops" : "size.dropped", naming))));
    }

    // What a size under the mouse would drop, worked out once a size while the design stays the same.
    private Optional<Component> dropping(SizePicker.Size size) {
        Design design = host.gestures().editor().design();
        if (design != hovered) {
            drops.clear();
            hovered = design;
        }
        return drops.computeIfAbsent(size, each -> trial(design, each));
    }

    // What resizing a design to a size would drop, said with the size, its frame tried at the new size.
    private Optional<Component> trial(Design design, SizePicker.Size size) {
        Framing framing = new Framing(design);
        boolean frame = framing.found().isPresent() && !sameSize(design, size)
            && framing.resized(size.width(), size.height()).frameDropped();
        return drops(size, frame, "size.drops", true);
    }

    /** The picker's top left and cell (x,y,cell) while it is open, for the play tests; empty while it is shut. */
    String report() {
        return picker == null ? "" : picker.left() + "," + picker.top() + "," + picker.cell();
    }

    /** The picker opened under the size button, the panels and menus shut, or shut where it was open. */
    void toggle(Button sizeButton) {
        host.panelsShut();
        picker = picker != null || sizeFixed ? null
            : new SizePicker(DesignerLayout.PAD - DesignerLayout.TRAY + PICKER_INSET, sizeButton.getY()
                + sizeButton.getHeight() + DesignerLayout.TRAY - 1 + PICKER_INSET, PICKER_CELL);
    }

    // A size picked: the design made that size, and where tubes didn't fit it and were dropped, the hint says so a
    // while, and that Undo brings them back.
    private void sized(SizePicker.Size size) {
        Editor before = host.gestures().editor();
        Editor after = before.resized(size.width(), size.height());
        boolean frame = before.frame().isPresent() && after.frame().isEmpty();
        Optional<Component> dropped = drops(size, frame, "size.dropped", false);
        host.edit(after);
        dropped.ifPresent(host::tell);
    }

    // Whether a design is a size already.
    private static boolean sameSize(Design design, SizePicker.Size size) {
        return design.width() == size.width() && design.height() == size.height();
    }

    // What making the design a size drops, said under a key: the tubes that don't lie wholly on its grid, one or how
    // many, a frame's aside, laid again round the new size; and the frame, where it has no room there; with the size
    // where asked; none where everything fits.
    private Optional<Component> drops(SizePicker.Size size, boolean frame, String key, boolean naming) {
        int dropped = new Framing(host.gestures().editor().design()).droppedResizing(size.width(), size.height());
        return dropped == 0 && !frame ? Optional.empty() : Optional.of(said(size, frame, dropped, key, naming));
    }

    // What a resize to a size says it drops under a key: so many tubes, one or more, and the frame or not; with the
    // size where asked.
    private static Component said(SizePicker.Size size, boolean frame, int dropped, String key, boolean naming) {
        String which = key + (frame ? ".frame" : "") + (dropped == 0 ? "" : dropped == 1 ? ".one" : ".many");
        Object[] args = naming ? new Object[] {size.width(), size.height(), dropped} : new Object[] {dropped};
        return Labels.said(which, args);
    }

    /** Over a cell of the size picker too large for a sign, the most blocks a sign may have; nothing elsewhere. */
    Optional<Component> tooLarge(double x, double y) {
        return picker != null && picker.contains(x, y) && picker.sizeAt(x, y).isEmpty()
            ? Optional.of(Labels.said("size.at_most", Limits.MAX_AREA)) : Optional.empty();
    }

    /**
     * The size picker's frame, round its cells and the size it names under them, as x0, y0, x1, y1: its left and top
     * borders on the lines of the trays it opens over, the rail's left and the top tray's foot, as a menu's frame
     * shares the stage's.
     */
    int[] frame() {
        return new int[] {picker.left() - PICKER_INSET, picker.top() - PICKER_INSET, picker.left() + picker.width()
            + PICKER_INSET, picker.top() + picker.height() + 14};
    }

    /**
     * The size picker over the grid, a popup: the design's current size lit, its cells in the pool on ink and one
     * light rim round them; the size under the mouse, which a click would pick, in the hovered button's tones with a
     * muted outline, as a hovered card, a mark of what a click does taking no light; the current size over it where
     * both cover a cell; the rest a raised face lit along its top, those too large only outlined, so they read apart
     * by their shape. Under the cells, the size under the mouse, or else the current one, in blocks.
     */
    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        if (picker == null) {
            return;
        }
        Optional<SizePicker.Size> hovered = picker.sizeAt(mouseX, mouseY);
        Design design = host.gestures().editor().design();
        SizePicker.Size current = new SizePicker.Size(design.width(), design.height());
        int[] frame = frame();
        Paint.fill(graphics, Chrome.popup(frame[0], frame[1], frame[2], frame[3]));
        hovered.ifPresent(size -> Paint.fill(graphics, Chrome.ring(picker.left(), picker.top(), pickerRight(size),
            pickerBottom(size), Chrome.MUTED, false)));
        graphics.fill(picker.left(), picker.top(), pickerRight(current), pickerBottom(current), Chrome.INK);
        Paint.fill(graphics, Chrome.ring(picker.left(), picker.top(), pickerRight(current), pickerBottom(current),
            Chrome.LIGHT, false));
        for (int row = 0; row < Limits.MAX_HEIGHT; row++) {
            for (int col = 0; col < Limits.MAX_WIDTH; col++) {
                int x = picker.left() + col * PICKER_CELL;
                int y = picker.top() + row * PICKER_CELL;
                Paint.fill(graphics, sizeCell(x + 1, y + 1, x + PICKER_CELL - 1, y + PICKER_CELL - 1,
                    SizePicker.look(col, row, current, hovered)));
            }
        }
        SizePicker.Size named = hovered.orElse(current);
        Paint.text(graphics, host.font(), Labels.said("size.blocks", named.width(), named.height())
            .getString(), picker.left() + 1, picker.top() + picker.height() + 3, Chrome.TEXT);
    }

    // The right and bottom edges of the size picker's cells up to a size, on the screen.
    private int pickerRight(SizePicker.Size size) {
        return picker.left() + size.width() * PICKER_CELL;
    }

    private int pickerBottom(SizePicker.Size size) {
        return picker.top() + size.height() * PICKER_CELL;
    }

    // A size picker's cell, from its top left up to its bottom right, as it looks: the current size's in the pool, the
    // hovered size's in the hovered button's tones, an open one raised, one too large an outline in the rule's color.
    private static List<Chrome.Fill> sizeCell(int x0, int y0, int x1, int y1, SizePicker.Look look) {
        return switch (look) {
            case CURRENT -> List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.POOL));
            case HOVERED -> List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.HOVER),
                new Chrome.Fill(x0, y0, x1, y0 + 1, Chrome.RULE_LIT));
            case OPEN -> List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.RAISED),
                new Chrome.Fill(x0, y0, x1, y0 + 1, Chrome.RULE));
            case TOO_LARGE -> Chrome.ring(x0, y0, x1, y1, Chrome.RULE, false);
        };
    }
}
