package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Floating;
import dev.neonart.designer.rules.Grid;
import dev.neonart.designer.rules.Raster;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * The designer's canvas: the picture of the design on the grid, painted into a raster and uploaded as a texture only
 * where the design shown changed or the game's clock moved on to a tick a tube in it looks otherwise at. The design
 * shown is the editor's, with the text typed on the board, the tubes floating to be pasted, or the tube being drawn
 * reaching where a click would lay its next point.
 */
final class CanvasPart {
    private final DesignerHost host;
    private final TypingPart typing;
    private final ClipPart clip;
    private final Raster raster;
    private final DesignerTexture texture = new DesignerTexture("designer");
    // The design the picture shows, uploaded; null until the first frame uploads it.
    private Design shown;

    /** The canvas of a screen on the design opened, showing the text typed and the tubes floating as those parts do. */
    CanvasPart(DesignerHost host, Design opened, TypingPart typing, ClipPart clip) {
        this.host = host;
        this.typing = typing;
        this.clip = clip;
        this.raster = Raster.canvas(opened);
    }

    // The design the picture shows: the editor's, with the text typed on the board where it stands, or the tube being
    // drawn in it, reaching where a click would lay its next point, unless a click there would lay none.
    private Design shownNow(@Nullable Point drawingTo, boolean drawRefused) {
        Editor editor = host.gestures().editor();
        Optional<Point> typingAt = host.gestures().typingAt();
        if (typingAt.isPresent()) {
            return typing.shown(editor, typingAt.get());
        }
        Optional<Floating> floating = host.gestures().floating();
        if (floating.isPresent()) {
            return clip.shown(editor, floating.get());
        }
        return drawingTo != null && !drawRefused ? editor.shownReaching(drawingTo) : editor.shown();
    }

    /**
     * Where a click would lay the next point of the tube being drawn: the point snapped under the mouse, finely with
     * Shift, while a tube is being drawn and nothing lies over the grid; null otherwise.
     */
    @Nullable
    Point drawingTo(Grid grid, double mouseX, double mouseY) {
        Editor editor = host.gestures().editor();
        boolean over = editor.tool() == Tool.DRAW && editor.isDrawing() && host.stageClear()
            && grid.contains(mouseX, mouseY, DesignerHost.REACH);
        return over ? Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), host.hasShift()) : null;
    }

    /**
     * Paints and uploads the picture again where the design shown changed, or the game's clock moved on to a tick a
     * tube in it looks otherwise at; only then.
     */
    void refresh(@Nullable Point drawingTo, boolean drawRefused) {
        Design now = shownNow(drawingTo, drawRefused);
        boolean changed = shown == null || !shown.equals(now);
        if (changed) {
            raster.paint(now);
            shown = now;
        }
        boolean moved = !raster.steady() && raster.at(gameTicks()) > 0;
        if (changed || moved) {
            texture.upload(raster);
        }
    }

    // The game's clock, in ticks, as the level the designer is opened in keeps it; 0 in none.
    private static long gameTicks() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    /** The picture drawn over the grid. */
    void draw(GuiGraphics graphics, Grid grid) {
        texture.draw(graphics, grid.left(), grid.top(), grid.width(), grid.height());
    }

    /** The picture's texture let go, as the screen is removed. */
    void release() {
        texture.release();
    }

    /** The moment the picture last showed, in ticks, for the play tests. */
    long moment() {
        return (long) raster.moment();
    }

    /** How many points the design the picture shows holds, for the play tests; 0 before the first frame. */
    int shownPoints() {
        return shown == null ? 0 : shown.pointCount();
    }
}
