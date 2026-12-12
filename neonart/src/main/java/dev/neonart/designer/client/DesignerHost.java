package dev.neonart.designer.client;

import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Gestures;
import dev.neonart.designer.rules.Grid;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;

/**
 * What a part of the designer asks of the screen it is on: the gestures on the design, where the grid and the controls
 * lie, the font, a change to the design, and something said, in the hint or by the narrator. A part knows the screen,
 * and no other part, only through this, so any one part can be taken out without the others noticing.
 */
interface DesignerHost {
    /** How near the grid, in the screen's units, the mouse counts as on it. */
    double REACH = 6;
    /** How far the canvas, and a panel over the stage, keep within the stage, its bezel between, in screen units. */
    int STAGE = 4;

    /** The gestures on the design, which hold the editor. */
    Gestures gestures();

    /** Where the design's grid lies now. */
    Grid grid();

    /** Where the controls lie, by the screen's size, as last laid out. */
    DesignerLayout controls();

    /** The font the designer's words are drawn in. */
    Font font();

    /** A change made by a control rather than on the grid. */
    void edit(Editor changed);

    /** Something said in the hint a while. */
    void tell(Component said);

    /** Something refused, said in the hint a while in the refusal's color. */
    void refuse(Component said);

    /** What was said in the hint a while let go, for the hint to say what is under the mouse again. */
    void hush();

    /** Something read out by the narrator. */
    void say(Component said);

    /** Whether nothing lies over the stage: no size picker, menu or panel, which a click there would shut. */
    boolean stageClear();

    /** Whether Shift is held. */
    boolean hasShift();

    /** Whether the keyboard was used last, as Tab moves the focus, rather than the mouse. */
    boolean keyboardLast();

    /** The shapes panel, the library panel and any menu shut, as another control opens. */
    void panelsShut();

    /** A key's gesture done, as by its key or a button: whether the designer took it. */
    boolean keyGesture(Gestures.Key gesture);

    /** The size picker shut too, with the panels and any menu, as a menu opens. */
    void allShut();

    /** The chrome's icons, uploaded, for a button to show one. */
    DesignerTexture icons();

    /** A widget added among the screen's, as a menu's options are while it is open. */
    <T extends GuiEventListener & Renderable & NarratableEntry> T added(T widget);

    /** A widget taken off the screen. */
    void dropped(GuiEventListener widget);

    /** The widget with the keyboard's focus; null for none. */
    @Nullable
    GuiEventListener focused();

    /** The keyboard's focus given to a widget, or taken from every one. */
    void focus(@Nullable GuiEventListener widget);
}
