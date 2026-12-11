package dev.neonart.designer.client;

import dev.neonart.design.rules.Thickness;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.ShapeIcons;
import dev.neonart.designer.rules.ShapePicker;
import dev.neonart.shapes.rules.Shape;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The designer's shapes panel ({@link ShapePicker}), over the stage while it is open: each shape's picture painted by
 * {@link ShapeIcons} in the next tube's look, the shape in hand ringed, and a click on one taking it in hand for the
 * shape tool. A click anywhere shuts it.
 */
final class ShapesPart {
    // The largest side of a cell of the panel, in the screen's units.
    private static final int SHAPE_CELL = 24;
    private final DesignerHost host;
    private final DesignerTexture icons = new DesignerTexture("shapes");
    // The look the panel's pictures were painted in, uploaded; null until the panel first shows.
    @Nullable
    private Look iconsLook;
    // Whether the panel is open.
    private boolean open;

    /** A look the next tube is drawn in, as the panel's pictures show it. */
    private record Look(int color, Thickness thickness) {
    }

    /** The shapes panel of a screen, shut. */
    ShapesPart(DesignerHost host) {
        this.host = host;
    }

    /** Whether the panel is open. */
    boolean isOpen() {
        return open;
    }

    /** The panel opened, or shut where it is open. */
    void toggle() {
        open = !open;
    }

    /** The panel shut. */
    void close() {
        open = false;
    }

    /** A click while the panel is open: the shape under it taken in hand, if any, and the panel shut. */
    void pressed(double x, double y) {
        shown().flatMap(panel -> panel.shapeAt(x, y)).ifPresent(shape -> host.edit(host.gestures().editor()
            .holding(shape)));
        open = false;
    }

    /** The pictures' texture let go, as the screen closes. */
    void release() {
        icons.release();
        iconsLook = null;
    }

    /** Where the panel lies and its cells' side (left,top,cell) while it is open, for the play tests; else empty. */
    String report() {
        return shown().map(panel -> panel.left() + "," + panel.top() + "," + panel.cell()).orElse("");
    }

    // The shapes panel while it is open: on the stage against the inspector, within its bezel, as large as fits.
    Optional<ShapePicker> shown() {
        int[] room = host.controls().room().corners();
        int stage = DesignerHost.STAGE;
        return open ? Optional.of(ShapePicker.fit(room[0] + stage, room[1] + stage, room[2] - stage, room[3] - stage,
            SHAPE_CELL)) : Optional.empty();
    }

    // The shapes panel over the grid: each shape's picture in the next tube's look, painted again where the look
    // changed; the shape in hand ringed as a chosen swatch is while the shape tool is, the one under the mouse muted.
    void draw(GuiGraphics graphics, ShapePicker panel, Editor editor, @Nullable Shape hovered) {
        Look look = new Look(editor.color(), editor.thickness());
        if (!look.equals(iconsLook)) {
            icons.upload(ShapeIcons.of(look.color(), look.thickness()));
            iconsLook = look;
        }
        Paint.fill(graphics, Chrome.popup(panel.left() - 3, panel.top() - 3, panel.left() + panel.width() + 3,
            panel.top() + panel.height() + 3));
        Shape held = editor.tool() == Tool.SHAPE ? editor.shape() : null;
        for (Shape shape : Shape.values()) {
            int x = panel.cellLeft(shape);
            int y = panel.cellTop(shape);
            icons.draw(graphics, x + 1, y + 1, panel.cell() - 2, panel.cell() - 2, ShapeIcons.u(shape),
                ShapeIcons.v(shape), ShapeIcons.SIDE, ShapeIcons.SIDE);
            Paint.fill(graphics, cellRings(x, y, panel.cell(), shape == held, shape == hovered));
        }
    }

    // The rings round a picture's cell of a side at its top left: a chosen one's ink, spark and ink, inside the cell;
    // muted round one under the mouse; none round the rest.
    static List<Chrome.Fill> cellRings(int x, int y, int cell, boolean chosen, boolean hovered) {
        if (chosen) {
            return Chrome.rings(x + 2, y + 2, x + cell - 2, y + cell - 2, Chrome.INK, Chrome.SPARK, Chrome.INK);
        }
        return hovered ? Chrome.ring(x, y, x + cell, y + cell, Chrome.MUTED, false) : List.of();
    }
}
