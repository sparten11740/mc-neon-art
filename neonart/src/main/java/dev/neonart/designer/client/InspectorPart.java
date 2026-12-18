package dev.neonart.designer.client;

import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.ChromeIcons.Icon;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.TimingWords;
import dev.neonart.effects.rules.Effects;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Line;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * The designer's inspector, the column of controls beside the stage: the next tube's stroke, its effect and the
 * effect's delay and speed, which set the selected tubes' too while editing, and the text tool's font and its letters'
 * height between the buttons stepping it. The effect and font open their menus ({@link SettingMenus}).
 */
final class InspectorPart {
    private final DesignerHost host;
    private final SettingMenus settings;
    private Button effectButton;
    private NeonButton delayButton;
    private NeonButton speedButton;
    private Button fontButton;
    // The buttons stepping the letters' height down and up.
    private Button smaller;
    private Button larger;

    /** The inspector of a screen, its effect and font opening their menus. */
    InspectorPart(DesignerHost host, SettingMenus settings) {
        this.host = host;
        this.settings = settings;
    }

    /** The inspector's controls added where the layout puts them, in the order the keyboard's focus steps. */
    void add(DesignerLayout at) {
        List<Icon> strokes = List.of(Icon.THIN, Icon.REGULAR, Icon.BOLD);
        for (Thickness thickness : Thickness.values()) {
            host.added(NeonButton.of(Labels.of(thickness.name()),
                () -> host.edit(host.gestures().editor().thickened(thickness)), at.strokes().get(thickness.ordinal()))
                .icon(strokes.get(thickness.ordinal()), host.icons())
                .chosenWhile(() -> host.gestures().editor().thickness() == thickness));
        }
        NeonButton effect = NeonButton.of(effectLabel(), () -> settings.effect(effectButton), at.effect())
            .icon(() -> ChromeIcons.of(host.gestures().editor().effect()), host.icons());
        // The effect named beside its icon where the column gives it its width, its icon alone beside its delay and
        // speed elsewhere, named in the status line under the mouse as they are.
        effectButton = host.added(at.effectNamed() ? effect.showing(() -> SettingWords.effect(
            host.gestures().editor().effect())) : effect);
        delayButton = host.added(NeonButton.of(delayLabel(), this::stepDelay, at.timing().get(0))
            .icon(() -> ChromeIcons.delay(host.gestures().editor().timing().delay()), host.icons()));
        speedButton = host.added(NeonButton.of(speedLabel(), this::stepSpeed, at.timing().get(1))
            .icon(() -> ChromeIcons.of(host.gestures().editor().timing().speed()), host.icons()));
        fontButton = host.added(NeonButton.of(fontLabel(), () -> settings.font(fontButton), at.font())
            .icon(() -> ChromeIcons.of(host.gestures().editor().line().style()), host.icons())
            .showing(() -> SettingWords.font(host.gestures().editor().line().style())));
        smaller = host.added(NeonButton.of(Labels.of("letters.smaller"), () -> stepLetters(-1), at.smaller())
            .icon(Icon.SMALLER, host.icons()));
        larger = host.added(NeonButton.of(Labels.of("letters.larger"), () -> stepLetters(1), at.larger())
            .icon(Icon.LARGER, host.icons()));
    }

    /** Before each frame: each control's words and whether it can be used, as the editor is now. */
    void refresh(Editor editor) {
        smaller.active = editor.line().height() > editor.line().style().smallest();
        larger.active = editor.line().height() < Lettering.HEIGHTS.get(Lettering.HEIGHTS.size() - 1);
        effectButton.setMessage(effectLabel());
        delayButton.setMessage(delayLabel());
        delayButton.active = editor.shows(Effects::takesDelay);
        speedButton.setMessage(speedLabel());
        speedButton.active = editor.shows(Effects::takesSpeed);
        fontButton.setMessage(fontLabel());
    }

    // The font the text tool sets its lines in, which the font button shows.
    private Component fontLabel() {
        return Labels.of("font." + host.gestures().editor().line().style().name());
    }

    // The effect of the next tube, and of the selected one while editing, which the effect button shows.
    private Component effectLabel() {
        return Labels.of("effect." + host.gestures().editor().effect().name());
    }

    // The next tube's delay, and the selected tube's while editing, which the delay button's dial shows: in words, for
    // the status line under the mouse and narration.
    private Component delayLabel() {
        int delay = host.gestures().editor().timing().delay();
        return delay == 0 ? Labels.of("delay.none") : Labels.said("delay", TimingWords.share(delay));
    }

    // The next tube's speed, as the delay button its delay.
    private Component speedLabel() {
        Speed speed = host.gestures().editor().timing().speed();
        return Labels.of("speed." + speed.name());
    }

    // The delay button pressed: the next twelfth of the cycle, or the one before with Shift, round from the last to
    // none, for the next tube and every selected one, as the game's cycle buttons step.
    private void stepDelay() {
        int step = host.hasShift() ? Timing.STEPS - 1 : 1;
        host.edit(host.gestures().editor().delayed((host.gestures().editor().timing().delay() + step) % Timing.STEPS));
    }

    // The speed button pressed: the next speed, or the one before with Shift, as the delay button steps.
    private void stepSpeed() {
        Speed[] speeds = Speed.values();
        int step = host.hasShift() ? speeds.length - 1 : 1;
        host.edit(host.gestures().editor().sped(speeds[(host.gestures().editor().timing().speed().ordinal() + step)
            % speeds.length]));
    }

    // The letters a step smaller or larger, through Lettering's heights, taking up the text tool; text typed on the
    // board takes the new height at once.
    private void stepLetters(int steps) {
        host.panelsShut();
        Line line = host.gestures().editor().line();
        host.edit(host.gestures().editor().lettersHigh(Lettering.stepped(line.style(), line.height(), steps)));
    }

    /** The line's letters' height, between the buttons stepping it, while they show. */
    void drawLetters(GuiGraphics graphics, Editor editor) {
        if (!Widgets.shown(smaller)) {
            return;
        }
        Component letters = Labels.said("letters", editor.line().height());
        int middle = (smaller.getX() + smaller.getWidth() + larger.getX()) / 2;
        Paint.text(graphics, host.font(), letters.getString(), middle - host.font().width(letters) / 2,
            Chrome.textTop(smaller.getY(), smaller.getHeight(), host.font().lineHeight), Chrome.TEXT);
    }
}
