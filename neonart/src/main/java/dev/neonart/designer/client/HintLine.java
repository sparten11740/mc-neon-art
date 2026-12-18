package dev.neonart.designer.client;

import dev.neonart.design.rules.Limits;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Palette;
import dev.neonart.lettering.rules.Lettering;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The designer's status line under the grid: the hint, wrapped to the line's width beside Done, muted or in the
 * refusal's color; what a part said, shown a while; the hint of the tool in hand; and every hint any part may say, for
 * the room the layout keeps. Which hint shows is the screen's to choose, from what each part has to say.
 */
final class HintLine {
    // What was last said of the library, and until when it shows in the hint; null while nothing is.
    @Nullable
    private Component notice;
    private long noticeUntil;
    // Whether what was last said refuses something, as Done waiting on the bill does.
    private boolean noticeRefusing;
    // The hint's words as last drawn, for the play tests.
    private String hintSaid = "";
    private final DesignerHost host;

    /** The status line of a screen, saying nothing yet. */
    HintLine(DesignerHost host) {
        this.host = host;
    }

    /** Something said of the library or of the letters, shown in the hint a while. */
    void tell(Component said) {
        notice = said;
        noticeRefusing = false;
        noticeUntil = DesignerKeys.now() + LibraryPanel.SAID_MILLIS;
    }

    /** Something refused, shown in the hint a while in the refusal's off-white. */
    void refuse(Component said) {
        tell(said);
        noticeRefusing = true;
    }

    /** What was said let go, for the hint to say what is under the mouse again. */
    void hush() {
        notice = null;
    }

    /** Whether what is said now, while it still shows, refuses something. */
    boolean refusing() {
        return noticeRefusing && noticeNow().isPresent();
    }

    /** A hint drawn on the status line, muted or in the refusal's color. */
    void draw(GuiGraphics graphics, Component hint, boolean refusing) {
        hintSaid = hint.getString();
        List<FormattedCharSequence> lines = hintLines(hint);
        List<int[]> boxes = hintBoxes(lines);
        for (int i = 0; i < lines.size(); i++) {
            Paint.text(graphics, host.font(), lines.get(i), boxes.get(i)[0], boxes.get(i)[1],
                refusing ? Chrome.REFUSED : Chrome.MUTED);
        }
    }

    /** The hint's words as last drawn, for the play tests. */
    String said() {
        return hintSaid;
    }

    // A tool's hint, said under the grid: Edit's naming the shortcut modifier.
    private static Component toolHint(Tool tool) {
        return tool == Tool.EDIT ? Labels.said("hint.edit", Labels.SHORTCUT) : Labels.of("hint." + tool.name());
    }

    /**
     * The hint of the tool in hand: Edit's, once a tube is selected, of what can be done to it, or to the several
     * selected, not how to select one; or, where the tube selected keeps a color off the palette, that a swatch picked
     * changes it for good.
     */
    static Component toolHint(Editor editor) {
        boolean selected = editor.tool() == Tool.EDIT && editor.selected() != Editor.NONE;
        if (selected && !Palette.has(editor.color())) {
            return Labels.of("hint.edit.older");
        }
        return !selected ? toolHint(editor.tool())
            : Labels.said(editor.chosen().size() > 1 ? "hint.edit.several" : "hint.edit.selected", Labels.DELETE_KEY);
    }

    /**
     * Every hint said under the grid but a shape's or a swatch's name, which the grid leaves room for: each tool's,
     * Edit's with a tube selected, why text typed isn't set, each way, typed or waiting, Escape's and Done's asking,
     * and each font's raising the letters.
     */
    static List<Component> hints() {
        return Stream.concat(Stream.concat(Arrays.stream(Tool.values()).map(HintLine::toolHint),
            TypingPart.hints()),
            Stream.concat(Stream.concat(Stream.of(Labels.of("hint.discard"), Labels.of("hint.done.unplaced"),
                Labels.of("hint.done.floating"), Labels.of("brought_back"),
                Labels.said("hint.edit.selected", Labels.DELETE_KEY),
                Labels.said("hint.edit.several", Labels.DELETE_KEY), Labels.of("hint.edit.older"),
                Labels.of("hint.draw.clashes"), Labels.said("size.at_most", Limits.MAX_AREA)),
                Stream.concat(Stream.concat(raisings(), LibraryShelf.hints()),
                    Stream.concat(Stream.concat(ClipPart.hints(), DayDialPart.hints()),
                        Stream.concat(FramePart.hints(), SizePickerPart.hints())))),
                BillRow.hints())).toList();
    }

    // What picking each font says where it raises the letters to its smallest, for the room it may take.
    private static Stream<Component> raisings() {
        return Arrays.stream(Lettering.Style.values()).map(style -> Labels.said("font.raised", SettingWords.font(style),
            style.smallest()));
    }

    // A hint's lines, wrapped to the status line's width, so it never runs under Done.
    private List<FormattedCharSequence> hintLines(Component hint) {
        return host.font().split(hint, host.controls().status().width());
    }

    // Where a hint's lines are drawn, each as left, top, right, bottom: from the status line's left, the last on its
    // last row, beside Done.
    private List<int[]> hintBoxes(List<FormattedCharSequence> lines) {
        Box status = host.controls().status();
        List<int[]> boxes = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            int top = hintTop(lines.size()) + i * DesignerLayout.HINT;
            boxes.add(new int[] {status.x(), top, status.x() + host.font().width(lines.get(i)),
                top + host.font().lineHeight});
        }
        return boxes;
    }

    // The top of a hint's first line, of so many: centered on Done, as the layout places it.
    private int hintTop(int lines) {
        return host.controls().hintTop(lines);
    }

    /** The hint's rows, widest line and top, as the tool's hint is drawn now, for the play tests. */
    String report() {
        List<FormattedCharSequence> lines = hintLines(toolHint(host.gestures().editor().tool()));
        int widest = lines.stream().mapToInt(host.font()::width).max().orElse(0);
        return lines.size() + "," + widest + "," + hintTop(lines.size());
    }

    /**
     * The labels of the widgets shown that any hint's lines would be drawn over, for the play tests: none where every
     * hint keeps clear of the buttons and fields.
     */
    String crowdedReport(List<? extends GuiEventListener> children) {
        Set<String> crowded = new TreeSet<>();
        for (Component hint : hints()) {
            for (int[] box : hintBoxes(hintLines(hint))) {
                crowded.addAll(widgetsUnder(children, box));
            }
        }
        return String.join(",", crowded);
    }

    // The labels of the widgets shown that a box, as left, top, right, bottom, lies over.
    private static List<String> widgetsUnder(List<? extends GuiEventListener> children, int[] box) {
        return children.stream().filter(child -> child instanceof AbstractWidget widget && Widgets.shown(widget)
            && widget.getX() < box[2] && box[0] < widget.getX() + widget.getWidth() && widget.getY() < box[3]
            && box[1] < widget.getY() + widget.getHeight())
            .map(child -> ((AbstractWidget) child).getMessage().getString()).toList();
    }

    /** What was said of the library, while it still shows. */
    Optional<Component> noticeNow() {
        return notice != null && DesignerKeys.now() < noticeUntil ? Optional.of(notice) : Optional.empty();
    }

    /**
     * The name of the icon button under the mouse, or with the keyboard's focus while the keyboard was used last: it
     * shows no words of its own.
     */
    Optional<Component> namedUnder(List<? extends GuiEventListener> children) {
        boolean keyboard = host.keyboardLast();
        return children.stream().filter(child -> child instanceof NeonButton button && Widgets.shown(button)
            && button.iconOnly() && (button.isHovered() || keyboard && button.isFocused()))
            .map(child -> ((NeonButton) child).getMessage()).findFirst();
    }
}
