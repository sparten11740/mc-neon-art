package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.SizePicker;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * The designer's size picker: a popup opened from the size button over the stage, unless the design's size is fixed,
 * as a placed sign's is, of a cell for every size up to the largest sign; a click on one makes the design that size,
 * and what that drops is said under the mouse before and in the hint after.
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
        return picker == null ? Optional.empty() : picker.sizeAt(x, y).flatMap(size -> drops(size, "size.drops", true));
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
        Optional<Component> dropped = drops(size, "size.dropped", false);
        host.edit(host.gestures().editor().resized(size.width(), size.height()));
        dropped.ifPresent(host::tell);
    }

    // What making the design a size drops, said under a key: the tubes that don't lie wholly on its grid, one or how
    // many, with the size where asked; none where every tube fits.
    private Optional<Component> drops(SizePicker.Size size, String key, boolean naming) {
        Design design = host.gestures().editor().design();
        int dropped = design.tubes().size() - design.resized(size.width(), size.height()).tubes().size();
        if (dropped == 0) {
            return Optional.empty();
        }
        Object[] args = naming ? new Object[] {size.width(), size.height(), dropped} : new Object[] {dropped};
        return Optional.of(Labels.said(key + (dropped == 1 ? ".one" : ".many"), args));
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
