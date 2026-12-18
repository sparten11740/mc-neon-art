package dev.neonart.designer.client;

import dev.neonart.designer.rules.ButtonFace;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.DesignerLayout;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A designer's button, drawn in the {@link Chrome}: still the game's button, so its label, narration, focus, keys and
 * click sound stay the game's, and play tests find it by its label as before. Its face shows whether it is chosen, as
 * the tool in hand is, on, as a toggle, under the mouse or disabled; the keyboard's focus rings it only while the
 * keyboard was used last, so a click leaves no ring. It shows its label, or an icon ({@link ChromeIcons}) with the
 * label kept for narration and the play tests, or an icon and words of its own beside it, as the effect's name alone,
 * each where its face puts it ({@link ButtonFace}), the same inset from its edges on every button. Its words stand a
 * unit above its middle, as a field's text does, clear of the foot bar a chosen or on button shows, so they sit at one
 * height whatever its state; the primary's, as Done's, are the title's pink. Only the method it draws in differs by
 * version.
 */
final class NeonButton extends Button implements Glowing {
    private BooleanSupplier chosen = () -> false;
    private BooleanSupplier on = () -> false;
    private boolean primary;
    @Nullable
    private Supplier<ChromeIcons.Icon> icon;
    @Nullable
    private DesignerTexture icons;
    @Nullable
    private Supplier<String> words;

    NeonButton(Component label, Runnable pressed, int x, int y, int width, int height) {
        super(x, y, width, height, label, button -> pressed.run(), DEFAULT_NARRATION);
    }

    /** A button in a box of the designer's layout, saying a label, doing something pressed. */
    static NeonButton of(Component label, Runnable pressed, DesignerLayout.Box box) {
        return new NeonButton(label, pressed, box.x(), box.y(), box.width(), box.height());
    }

    /** The button shown chosen while something holds, as a tool while it is in hand: picked of several. */
    NeonButton chosenWhile(BooleanSupplier holds) {
        chosen = holds;
        return this;
    }

    /** The button shown as the screen's primary, as Done: its words in the title's accent. */
    NeonButton primary() {
        primary = true;
        return this;
    }

    /** The button shown on while something holds, as a toggle: lit along its foot. */
    NeonButton onWhile(BooleanSupplier holds) {
        on = holds;
        return this;
    }

    @Override
    public List<Chrome.Fill> glow() {
        return visible && active && chosen.getAsBoolean() ? Chrome.glow(getX(), getY(), getWidth(), getHeight())
            : List.of();
    }

    /** The button showing an icon from the chrome's icons' texture in place of its label. */
    NeonButton icon(ChromeIcons.Icon shown, DesignerTexture texture) {
        return icon(() -> shown, texture);
    }

    /** The button showing whichever icon from the chrome's icons' texture is now so, as the effect in hand's. */
    NeonButton icon(Supplier<ChromeIcons.Icon> shown, DesignerTexture texture) {
        icon = shown;
        icons = texture;
        return this;
    }

    /** The button showing words of its own, beside its icon if it has one, its label kept for narration. */
    NeonButton showing(Supplier<String> shown) {
        words = shown;
        return this;
    }

    /**
     * What the button's face shows, for the play tests to measure it: its box (x,y,width,height), whether it shows an
     * icon, words or both, and its words, its label where it shows none of its own; split by commas.
     */
    String face() {
        String shows = icon == null ? "words" : iconOnly() ? "icon" : "both";
        return getX() + "," + getY() + "," + getWidth() + "," + getHeight() + "," + shows + ","
            + (words == null ? getMessage().getString() : words.get());
    }

    /** Whether the button shows an icon alone, so the status line names it under the mouse. */
    boolean iconOnly() {
        return icon != null && words == null;
    }

    // The face for the state, then the icon centered, or beside the words, or the label centered, cut short with an
    // ellipsis where it is wider than the room.
    private void paint(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean ringed = isFocused() && minecraft.getLastInputType().isKeyboard();
        Chrome.State state = Chrome.state(active, chosen.getAsBoolean(), isHovered());
        Paint.fill(graphics, Chrome.button(getX(), getY(), getWidth(), getHeight(), state, on.getAsBoolean(), ringed));
        int iconTop = ButtonFace.iconTop(getY(), getHeight());
        if (iconOnly()) {
            drawIcon(graphics, ButtonFace.iconLeft(getX(), getWidth(), false), iconTop, state);
            return;
        }
        boolean withIcon = icon != null;
        if (withIcon) {
            drawIcon(graphics, ButtonFace.iconLeft(getX(), getWidth(), true), iconTop, state);
        }
        Font font = minecraft.font;
        // The message's plain words: from 1.21.11 an inactive button's message carries the game's gray over any color.
        String label = Paint.fitted(font, words == null ? getMessage().getString() : words.get(),
            ButtonFace.room(getWidth(), withIcon));
        Paint.text(graphics, font, label, ButtonFace.wordsLeft(getX(), getWidth(), withIcon, font.width(label)),
            Chrome.textTop(getY(), getHeight(), font.lineHeight), Chrome.label(state, primary));
    }

    // The icon shown now at a place, tinted for the state.
    private void drawIcon(GuiGraphics graphics, int x, int y, Chrome.State state) {
        icons.draw(graphics, x, y, ChromeIcons.CELL, ChromeIcons.CELL, ChromeIcons.u(icon.get()), ChromeIcons.v(state),
            ChromeIcons.CELL, ChromeIcons.CELL);
    }

    //? if >=26.4 {
    /*@Override
    protected void extractContents(GuiGraphics graphics) {
        paint(graphics);
    }
    *///?} else if >=26.1 {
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
