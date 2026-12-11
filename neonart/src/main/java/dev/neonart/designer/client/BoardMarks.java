package dev.neonart.designer.client;

import dev.neonart.designer.rules.Chrome;
import net.minecraft.client.gui.GuiGraphics;

/** The marks the designer draws on its board: where a click would act, and an outline round what it would place. */
final class BoardMarks {
    private BoardMarks() {
    }

    /**
     * Where a click lays a point or sets a line, centered on a place: a spark ring in ink, or a dashed one where it is
     * refused.
     */
    static void marker(GuiGraphics graphics, int x, int y, boolean taken) {
        Paint.fill(graphics, taken ? Chrome.rings(x - 3, y - 3, x + 3, y + 3, Chrome.SPARK, Chrome.INK)
            : Chrome.refusedMark(x - 4, y - 4, x + 4, y + 4));
    }

    /**
     * An outline kept within a box, each as x0, y0, x1, y1, a side past it drawn along its edge: in spark, or dashed
     * where it is refused.
     */
    static void outlineWithin(GuiGraphics graphics, int[] box, int[] outline, boolean taken) {
        int x0 = Math.max(box[0], outline[0]);
        int y0 = Math.max(box[1], outline[1]);
        int x1 = Math.min(box[2], outline[2]);
        int y1 = Math.min(box[3], outline[3]);
        Paint.fill(graphics, taken ? Chrome.ring(x0, y0, x1, y1, Chrome.SPARK, false)
            : Chrome.dashed(x0, y0, x1, y1, Chrome.REFUSED));
    }
}
