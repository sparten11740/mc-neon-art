package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.ChromeIcons.Icon;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Framing;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.shapes.rules.Frames;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * The frame round the whole sign (docs/backlog/23-sign-frames.md) as the designer's frame button shows it: the frame
 * the design has, found again only as the design changes; its menu of No frame and the styles, in columns as the
 * stage holds them, a style greyed where it doesn't fit and the hint saying why; and, where an edit by hand takes the
 * frame apart, the hint saying once that its tubes are ordinary tubes now.
 */
final class FramePart {
    private final DesignerHost host;
    private final MenuPart menus;
    // The design the frame was last found on, and the frame found there.
    @Nullable
    private Design seen;
    private Optional<Framing.Found> found = Optional.empty();
    // The designs the history held to redo when last seen, to tell a redo from a new change.
    private List<Design> redoable = List.of();

    /** The frame of a screen's design, picked through its menus. */
    FramePart(DesignerHost host, MenuPart menus) {
        this.host = host;
        this.menus = menus;
    }

    /** Everything picking a frame, or taking one apart, may say, for the room the hint may take. */
    static Stream<Component> hints() {
        Stream<Component> styles = Arrays.stream(Frames.Style.values()).flatMap(style -> Stream.of(
            Labels.said("frame.about", name(style)), Labels.said("frame.clashes", name(style)),
            Labels.said("frame.too_small", name(style)),
            Labels.said("frame.past_limits", name(style), Limits.MAX_TUBES, Limits.MAX_POINTS)));
        return Stream.concat(styles, Stream.of(Labels.of("frame.none.about"), Labels.of("frame.loosened")));
    }

    /**
     * The frame found again where the design changed since the last frame; where a new edit, not an undo or a redo,
     * took it apart by hand ({@link Framing#loosenedInto}), the hint says so once.
     */
    void refresh(Editor editor) {
        Design design = editor.design();
        if (design == seen) {
            return;
        }
        Optional<Framing.Found> frame = new Framing(design).found();
        boolean redone = !redoable.isEmpty() && redoable.get(redoable.size() - 1) == design;
        boolean made = !editor.history().canRedo() && !redone;
        if (seen != null && made && found.isPresent() && frame.isEmpty() && new Framing(seen).loosenedInto(design)) {
            host.tell(Labels.of("frame.loosened"));
        }
        seen = design;
        found = frame;
        redoable = editor.history().after();
    }

    /** Whether the design has a frame, as the button shows it lit. */
    boolean framed() {
        return found.isPresent();
    }

    /** The button's label, and its narration: the frame's style, or none. */
    Component label() {
        return found.map(frame -> Labels.said("frame.shown", name(frame.style()))).orElse(Labels.of("frame.off"));
    }

    /** The button's icon: the frame's outline, or the ring struck through for none. */
    Icon icon() {
        return found.map(frame -> ChromeIcons.of(frame.style())).orElse(Icon.NO_FRAME);
    }

    /**
     * No frame and the styles in a menu under the frame button, in columns as the stage holds them, the frame the
     * design has selected: a pick lays a style's frame in the next tube's look in place of any there, or takes it
     * away. A style that doesn't fit is greyed, its hint saying why.
     */
    void toggle(Button from) {
        Map<Frames.Style, Fit> fits = host.gestures().editor().frameFits();
        List<MenuPart.Option> offers = new ArrayList<>();
        offers.add(new MenuPart.Option(Labels.of("frame.none"), Labels.of("frame.none").getString(), Icon.NO_FRAME,
            Labels.of("frame.none.about"), () -> menus.picked(host.gestures().editor().unframed()),
            () -> found.isEmpty()));
        for (Frames.Style frame : Frames.Style.values()) {
            Fit fit = fits.get(frame);
            offers.add(new MenuPart.Option(name(frame), name(frame).getString(), ChromeIcons.of(frame),
                about(frame, fit), () -> menus.picked(host.gestures().editor().framed(frame)),
                () -> found.map(one -> one.style() == frame).orElse(false), fit == Fit.SET));
        }
        menus.toggleInColumns(from, offers);
    }

    /** The frame the design has, for the play tests: its style's name in lower case, or none. */
    String report() {
        return found.map(frame -> frame.style().name().toLowerCase(Locale.ROOT)).orElse("none");
    }

    // A style's name.
    private static Component name(Frames.Style frame) {
        return Labels.of("frame." + frame.name());
    }

    // What a style's option says under the mouse: what it lays, or why it doesn't fit.
    private static Component about(Frames.Style frame, Fit fit) {
        return switch (fit) {
            case SET -> Labels.said("frame.about", name(frame));
            case PAST_LIMITS -> Labels.said("frame.past_limits", name(frame), Limits.MAX_TUBES, Limits.MAX_POINTS);
            case EMPTY -> Labels.said("frame.too_small", name(frame));
            default -> Labels.said("frame.clashes", name(frame));
        };
    }
}
