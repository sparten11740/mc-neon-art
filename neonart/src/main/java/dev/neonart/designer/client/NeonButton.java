package dev.neonart.designer.client;

import dev.neonart.designer.rules.Chrome;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A designer's button, drawn in the {@link Chrome}: still the game's button, so its label, narration, focus, keys and
 * click sound stay the game's, and play tests find it by its label as before. Its face shows whether it is chosen, as
 * the tool in hand is, under the mouse or disabled; the keyboard's focus rings it only while the keyboard was used
 * last, so a click leaves no ring. Only the method it draws in differs by version.
 */
final class NeonButton extends Button {
    // How far a label keeps from the button's sides, at least.
    private static final int LABEL_INSET = 3;
    private BooleanSupplier chosen = () -> false;

    NeonButton(Component label, Runnable pressed, int x, int y, int width, int height) {
        super(x, y, width, height, label, button -> pressed.run(), DEFAULT_NARRATION);
    }

    /** The button shown chosen while something holds, as a tool while it is in hand. */
    NeonButton chosenWhile(BooleanSupplier holds) {
        chosen = holds;
        return this;
    }

    // The face for the state, and the label centered on it, cut short with an ellipsis where it is wider than the face.
    private void paint(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean ringed = isFocused() && minecraft.getLastInputType().isKeyboard();
        Chrome.State state = Chrome.state(active, chosen.getAsBoolean(), isHovered());
        Paint.fill(graphics, Chrome.button(getX(), getY(), getWidth(), getHeight(), state, ringed));
        Font font = minecraft.font;
        // The message's plain words: from 1.21.11 an inactive button's message carries the game's grey over any color.
        String label = Paint.fitted(font, getMessage().getString(), getWidth() - 2 * LABEL_INSET);
        int x = getX() + (getWidth() - font.width(label)) / 2;
        int y = getY() + (getHeight() - font.lineHeight) / 2 + 1;
        Paint.text(graphics, font, label, x, y, Chrome.label(state));
    }

    //? if >=26.1 {
    /*@Override
    protected void extractContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        paint(graphics);
    }
    *///?} else if >=1.21.11 {
    /*@Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        paint(graphics);
    }
    *///?} else {
    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        paint(graphics);
    }
    //?}
}
