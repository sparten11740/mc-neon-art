package dev.neonart.designer.client;

import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Grid;
import dev.neonart.designer.rules.Hits;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The marks the designer draws on its board over the design: the grid's block and snapping lines, the points of the
 * tube being drawn and where a click would lay the next, the handles or brackets of the tubes selected, and the box
 * dragged round tubes. The design itself is the board's texture, drawn under them.
 */
final class BoardView {
    private final DesignerHost host;
    // The tube a click would select with Edit in hand, under the mouse as last drawn; none else.
    private int hoveredTube = Editor.NONE;
    // How the tube selected showed as last drawn: dragged, handles, brackets, or empty for none.
    private String marked = "";

    /** The board's marks on a screen. */
    BoardView(DesignerHost host) {
        this.host = host;
    }

    /**
     * The board's lines and its marks drawn over the design, with the mouse where it is, and whether a click would lay
     * nothing for the tube being drawn, its glass pressing into a tube's.
     */
    void draw(GuiGraphics graphics, Grid grid, Editor editor, double mouseX, double mouseY, boolean drawRefused) {
        drawLines(graphics, grid);
        drawPoints(graphics, grid, editor, mouseX, mouseY, drawRefused);
    }

    /** The tube a click would select with Edit in hand, under the mouse as last drawn; none else. */
    int hoveredTube() {
        return hoveredTube;
    }

    /** How the tube selected showed as last drawn: dragged, carried, handles, brackets, or empty for none. */
    String marked() {
        return marked;
    }

    // The blocks' edges, and every snapping line, over the picture: each a unit wide on the grid, the right and foot
    // edges' a unit in, as the left and top edges' are, so the bezel frames them alike on every side.
    private static void drawLines(GuiGraphics graphics, Grid grid) {
        int bottom = grid.top() + grid.height();
        int right = grid.left() + grid.width();
        for (int x = 0; x <= grid.pixelsAcross(); x += Editor.SNAP) {
            int at = Math.min(grid.screenX(x), right - 1);
            graphics.fill(at, grid.top(), at + 1, bottom, line(x));
        }
        for (int y = 0; y <= grid.pixelsUp(); y += Editor.SNAP) {
            int at = Math.min(grid.screenY(y), bottom - 1);
            graphics.fill(grid.left(), at, right, at + 1, line(y));
        }
    }

    // The line at a pixel's edge: a block's, or a snapping line.
    private static int line(int pixel) {
        return pixel % Limits.PIXELS == 0 ? Chrome.BLOCK_LINE : Chrome.SNAP_LINE;
    }

    // The selected tube marked while editing, and muted, the points of the tube a click would select under the mouse;
    // the drawn tube's while drawing and, there, where a click would lay one: where it would lay none, as the tube
    // would press into one, a dashed line reaching there in place of the tube, under the points laid.
    private void drawPoints(GuiGraphics graphics, Grid grid, Editor editor, double mouseX, double mouseY,
        boolean drawRefused) {
        hoveredTube = editTubeAt(grid, editor, mouseX, mouseY);
        if (hoveredTube != Editor.NONE && hoveredTube != editor.selected()) {
            drawPoints(graphics, grid, editor.design().tubes().get(hoveredTube).points(), Chrome.MUTED);
        }
        marked = drawSelection(graphics, grid, editor, mouseX, mouseY);
        if (editor.tool() != Tool.DRAW) {
            return;
        }
        boolean over = grid.contains(mouseX, mouseY, DesignerHost.REACH);
        Point next = Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), host.hasShift());
        Point last = editor.drawing().isEmpty() ? next : editor.drawing().get(editor.drawing().size() - 1);
        Paint.fill(graphics, !over || !drawRefused ? List.of() : Chrome.dashedLine(grid.screenX(last.x()),
            grid.screenY(last.y()), grid.screenX(next.x()), grid.screenY(next.y()), Chrome.REFUSED));
        drawPoints(graphics, grid, editor.drawing(), Chrome.LIGHT);
        if (over) {
            BoardMarks.marker(graphics, grid.screenX(next.x()), grid.screenY(next.y()), !drawRefused);
        }
    }

    // The tubes selected in Edit marked, and a box being dragged round tubes drawn. The others selected with the one
    // selected show brackets. The one selected: while a point of it is dragged, by that point's handle alone, the rest
    // of the tube showing as it is shaped; while it is carried whole, by brackets that move with it; by its handles
    // while the mouse is on the stage with nothing over it, so they are there to grab; elsewhere, as at the inspector,
    // by brackets that leave the whole tube showing. How it is marked: dragged, carried, handles, brackets, or empty
    // for none.
    private String drawSelection(GuiGraphics graphics, Grid grid, Editor editor, double mouseX, double mouseY) {
        if (editor.tool() != Tool.EDIT) {
            return "";
        }
        host.gestures().boxingTubes().ifPresent(box -> drawBoxing(graphics, grid, box));
        if (editor.selected() == Editor.NONE) {
            return "";
        }
        for (int other : editor.also()) {
            Paint.fill(graphics, brackets(grid, editor.design().tubes().get(other)));
        }
        Optional<Point> dragged = host.gestures().draggedPoint()
            .map(hit -> editor.design().tubes().get(hit.tube()).points().get(hit.point()));
        if (dragged.isPresent()) {
            drawPoints(graphics, grid, List.of(dragged.get()), Chrome.SPARK);
            return "dragged";
        }
        Tube tube = editor.design().tubes().get(editor.selected());
        if (host.gestures().isCarrying()) {
            Paint.fill(graphics, brackets(grid, tube));
            return "carried";
        }
        if (host.stageClear() && host.controls().room().contains(mouseX, mouseY)) {
            drawPoints(graphics, grid, tube.points(), Chrome.SPARK);
            return "handles";
        }
        Paint.fill(graphics, brackets(grid, tube));
        return "brackets";
    }

    // The box being dragged round tubes, from the corner pressed to the mouse: a ring in the accent over a faint wash.
    private static void drawBoxing(GuiGraphics graphics, Grid grid, double[] box) {
        int x0 = grid.screenX(Math.min(box[0], box[2]));
        int x1 = grid.screenX(Math.max(box[0], box[2]));
        int y0 = grid.screenY(Math.max(box[1], box[3]));
        int y1 = grid.screenY(Math.min(box[1], box[3]));
        graphics.fill(x0, y0, x1, y1, Chrome.BLOCK_LINE);
        Paint.fill(graphics, Chrome.ring(x0, y0, x1, y1, Chrome.ACCENT, false));
    }

    // Brackets round a tube's box and its reach beyond its points, on the screen, held as far inside the grid as they
    // stand outside their box, so a tube along the grid's edge keeps its brackets on the canvas.
    private static List<Chrome.Fill> brackets(Grid grid, Tube tube) {
        int reach = tube.thickness().reach();
        int out = Chrome.BRACKET_OUT;
        IntSummaryStatistics across = tube.points().stream().mapToInt(Point::x).summaryStatistics();
        IntSummaryStatistics down = tube.points().stream().mapToInt(Point::y).summaryStatistics();
        return Chrome.brackets(grid.heldAcross(grid.screenX(across.getMin() - reach), out),
            grid.heldDown(grid.screenY(down.getMin() - reach), out),
            grid.heldAcross(grid.screenX(across.getMax() + reach), out),
            grid.heldDown(grid.screenY(down.getMax() + reach), out));
    }

    // The tube a click would select with Edit in hand, under the mouse while nothing lies over the grid and nothing
    // is dragged; none else.
    private int editTubeAt(Grid grid, Editor editor, double mouseX, double mouseY) {
        boolean over = editor.tool() == Tool.EDIT && host.stageClear() && !host.gestures().isDragging()
            && grid.contains(mouseX, mouseY, DesignerHost.REACH);
        return over ? Hits.selected(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY),
            DesignerHost.REACH / grid.scale()) : Editor.NONE;
    }

    // Points as handles of a color, a corner's a solid square, a smooth point's a rounded window onto the tube.
    private static void drawPoints(GuiGraphics graphics, Grid grid, List<Point> points, int argb) {
        for (Point point : points) {
            Paint.fill(graphics, Chrome.handle(grid.screenX(point.x()), grid.screenY(point.y()), argb, point.sharp()));
        }
    }
}
