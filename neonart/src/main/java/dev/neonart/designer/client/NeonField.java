package dev.neonart.designer.client;

import dev.neonart.designer.rules.Chrome;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * A designer's text field, drawn in the {@link Chrome}: a well sunk in ink, its border muted, or spark while it has the
 * keyboard, lit while its tool is in hand. It is still the game's field, typing, caret and narration the game's: only
 * the game's gray frame is left out, by answering that it has none, while the field it reads its text's inset from
 * still says it has, and the text is kept within the well. The field takes a unit above its well, so the game's text,
 * centered in that taller box, sits a unit high, as a button's label does, clear of the foot bar a lit field shows;
 * it sits there lit or not, so focus moves nothing. Only the method it draws in differs by version.
 */
final class NeonField extends EditBox implements Glowing {
    private BooleanSupplier lit = () -> false;

    // The unit the field takes above its well.
    private static final int ABOVE = 1;

    /** A field whose well stands at a box on the screen. */
    NeonField(Font font, int x, int y, int width, int height, Component label) {
        super(font, x, y - ABOVE, width, height + ABOVE, label);
        setTextColor(Chrome.TEXT);
    }

    /** The field shown lit while something holds, as the text tool while it is in hand. */
    NeonField litWhile(BooleanSupplier holds) {
        lit = holds;
        return this;
    }

    @Override
    public List<Chrome.Fill> glow() {
        return visible && lit.getAsBoolean() ? Chrome.glow(getX(), wellTop(), getWidth(), wellHeight()) : List.of();
    }

    /** A hint shown in the field while it is empty, muted. */
    void hinted(Component hint) {
        setHint(hint.copy().withColor(Chrome.MUTED & 0xFFFFFF));
    }

    /** No frame of the game's: the well is drawn in its place. */
    @Override
    public boolean isBordered() {
        return false;
    }

    /** The room for text, within the well's inset on both sides, as the game's frame leaves it. */
    @Override
    public int getInnerWidth() {
        return getWidth() - 8;
    }

    // The well, then the game's text and caret over it, kept within the well's border.
    private void paintWell(GuiGraphics graphics) {
        Paint.fill(graphics, Chrome.field(getX(), wellTop(), getWidth(), wellHeight(), isFocused(),
            lit.getAsBoolean()));
        graphics.enableScissor(getX() + 1, wellTop() + 1, getX() + getWidth() - 1, wellTop() + wellHeight() - 1);
    }

    // The well's top and height, under the unit the field takes above it.
    private int wellTop() {
        return getY() + ABOVE;
    }

    private int wellHeight() {
        return getHeight() - ABOVE;
    }

    //? if >=26.4 {
    /*@Override
    public void extractWidgetRenderState(GuiGraphics graphics) {
        paintWell(graphics);
        super.extractWidgetRenderState(graphics);
        graphics.disableScissor();
    }
    *///?} else if >=26.1 {
    /*@Override
    public void extractWidgetRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        paintWell(graphics);
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.disableScissor();
    }
    *///?} else {
    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        paintWell(graphics);
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        graphics.disableScissor();
    }
    //?}
}
