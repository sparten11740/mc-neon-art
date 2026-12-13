package dev.neonart.designer.client;

import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.Words;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;

/**
 * The designer's chrome drawn: {@link Chrome}'s fills, and text with an ink shadow in place of the game's, which
 * darkens the text's own color to a gray on plum. Only {@code fill} and {@code drawString} reach the game, the same on
 * every version but for the names the build's renames swap from 26.1.
 */
final class Paint {
    private Paint() {
    }

    /** Fills drawn in order, each over those before. */
    static void fill(GuiGraphics graphics, List<Chrome.Fill> fills) {
        for (Chrome.Fill fill : fills) {
            graphics.fill(fill.x0(), fill.y0(), fill.x1(), fill.y1(), fill.argb());
        }
    }

    /**
     * Fills drawn in order as one batch where the game would draw each alone, as before 1.21.2: so many, as a dial's,
     * cost one draw.
     */
    static void fillAll(GuiGraphics graphics, List<Chrome.Fill> fills) {
        //? if >=1.21.2 {
        /*fill(graphics, fills);
        *///?} else
        graphics.drawManaged(() -> fill(graphics, fills));
    }

    /** Text with its top left at a place, an ink shadow a unit down and right under it. */
    static void text(GuiGraphics graphics, Font font, String text, int x, int y, int argb) {
        graphics.drawString(font, text, x + 1, y + 1, Chrome.INK, false);
        graphics.drawString(font, text, x, y, argb, false);
    }

    /** A line of text with its top left at a place, an ink shadow under it. */
    static void text(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int argb) {
        graphics.drawString(font, text, x + 1, y + 1, Chrome.INK, false);
        graphics.drawString(font, text, x, y, argb, false);
    }

    /** Text as wide as a room at most, cut short with an ellipsis where it is wider. */
    static String fitted(Font font, String text, int room) {
        return Words.fitted(text, room, font::width);
    }
}
