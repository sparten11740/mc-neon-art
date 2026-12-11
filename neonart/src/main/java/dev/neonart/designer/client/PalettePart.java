package dev.neonart.designer.client;

import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.Palette;
import dev.neonart.designer.rules.Palette.Swatch;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The designer's palette under the stage: its fifteen swatches drawn, the color in hand ringed, and a click on one
 * coloring the next tube drawn, and the tubes selected.
 */
final class PalettePart {
    private final DesignerHost host;

    /** The palette of a screen. */
    PalettePart(DesignerHost host) {
        this.host = host;
    }

    /** A click at a place: whether it fell on a swatch, its color taken, the keyboard's focus off every widget. */
    boolean pressed(double x, double y) {
        for (int i = 0; i < Palette.SWATCHES.size(); i++) {
            if (host.controls().swatchBox(i).contains(x, y)) {
                host.focus(null);
                color(Palette.SWATCHES.get(i).rgb());
                return true;
            }
        }
        return false;
    }

    /**
     * The palette's swatches in ink, the color chosen ringed in ink, spark and ink, the one under the mouse muted
     * round; the swatch under the mouse, if any.
     */
    @Nullable
    Swatch draw(GuiGraphics graphics, int color, int mouseX, int mouseY) {
        Swatch hovered = null;
        for (int i = 0; i < Palette.SWATCHES.size(); i++) {
            Swatch swatch = Palette.SWATCHES.get(i);
            Box at = host.controls().swatchBox(i);
            int[] box = at.corners();
            boolean over = at.contains(mouseX, mouseY);
            Paint.fill(graphics, swatch(box, swatch.rgb(), swatch.rgb() == color, over));
            hovered = over ? swatch : hovered;
        }
        return hovered;
    }

    // A swatch's fills in its box, as x0, y0, x1, y1: its color in ink, ringed in ink, spark and ink where it is
    // chosen, muted round where it is under the mouse.
    private static List<Chrome.Fill> swatch(int[] box, int rgb, boolean chosen, boolean hovered) {
        List<Chrome.Fill> fills = new ArrayList<>();
        fills.add(new Chrome.Fill(box[0], box[1], box[2], box[3], 0xFF000000 | rgb));
        if (chosen) {
            fills.addAll(Chrome.rings(box[0] + 1, box[1] + 1, box[2] - 1, box[3] - 1, Chrome.INK, Chrome.SPARK,
                Chrome.INK));
        } else {
            fills.addAll(Chrome.ring(box[0], box[1], box[2], box[3], Chrome.INK, false));
        }
        if (hovered && !chosen) {
            fills.addAll(Chrome.ring(box[0] - 1, box[1] - 1, box[2] + 1, box[3] + 1, Chrome.MUTED, false));
        }
        return fills;
    }

    private void color(int rgb) {
        host.edit(host.gestures().editor().colored(rgb));
    }
}
