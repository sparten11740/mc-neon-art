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
 * the game's grey frame is left out, by answering that it has none, while the field it reads its text's inset from
 * still says it has, and the text is kept within the well. Only the method it draws in differs by version.
 */
final class NeonField extends EditBox implements Glowing {
    private BooleanSupplier lit = () -> false;

    NeonField(Font font, int x, int y, int width, int height, Component label) {
        super(font, x, y, width, height, label);
        setTextColor(Chrome.TEXT);
    }

    /** The field shown lit while something holds, as the text tool while it is in hand. */
    NeonField litWhile(BooleanSupplier holds) {
        lit = holds;
        return this;
    }

    @Override
    public List<Chrome.Fill> glow() {
        return visible && lit.getAsBoolean() ? Chrome.glow(getX(), getY(), getWidth(), getHeight()) : List.of();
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
        Paint.fill(graphics, Chrome.field(getX(), getY(), getWidth(), getHeight(), isFocused(), lit.getAsBoolean()));
        graphics.enableScissor(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + getHeight() - 1);
    }

    //? if >=26.1 {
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
