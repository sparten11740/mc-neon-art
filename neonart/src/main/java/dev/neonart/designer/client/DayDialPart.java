package dev.neonart.designer.client;

import dev.neonart.design.rules.LitHours;
import dev.neonart.designer.rules.ButtonFace;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.DayDial;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Menu;
import dev.neonart.sign.SignBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * The hours a sign is lit, set on the day's dial ({@link DayDial}): a menu under the hours button of the presets, then
 * the arc's two ends, each stepped an hour by Left and Right, three with Shift; the dial at its left, where a press on
 * an end's ring drags it, one inside the arc dragged slides it whole, and one elsewhere on the track draws a new arc
 * from the hour pressed. The dial shows the hours of the preset under the mouse or with the keyboard's focus, without
 * the ends to drag, else the design's; while dragged, it and the options show the hours as letting go sets them: a
 * drag is one change, undone as one.
 */
final class DayDialPart {
    // The room the dial takes beside the menu's options: its square and a section's gap.
    private static final int ROOM = DayDial.SIZE + DesignerLayout.SECTION;
    // The widest hour the words show, for their room, and what stands between two hours, or for none all day.
    private static final int WIDEST_HOUR = 23;
    private static final String DASH = "\u2013";
    // How far round the track, in hours, a press must be dragged before it begins an arc, the way it went.
    private static final double BEGIN = 0.5;
    // The lines of the words in the dial's middle, from its middle: what they say, and the hours, under it.
    private static final int LINE = 10;
    private final DesignerHost host;
    private final MenuPart menus;
    // The hours button the dial was last opened from; null until it first is.
    @Nullable
    private Button opener;
    // The end a drag holds and the hours as they stand while it does, set as it lets go; null while none does.
    @Nullable
    private DayDial.End held;
    @Nullable
    private LitHours dragged;
    // Where on the track a press off the ends lies, in hours, until it is let go or dragged far enough to begin an arc;
    // null while none does. Whether it lies inside the lit arc, so a drag slides the arc rather than beginning one.
    @Nullable
    private Double pressedAt;
    private boolean pressedInArc;
    // Where on the track a press inside the arc took it, in hours, while a drag slides the arc whole; null while none
    // does.
    @Nullable
    private Double grabbedAt;
    // The dial's fills last drawn, and what they were drawn for: where it stood, the hours and the end marked.
    private List<Chrome.Fill> drawn = List.of();
    @Nullable
    private Object drawnFor;

    /** The dial of a screen, opened through its menus. */
    DayDialPart(DesignerHost host, MenuPart menus) {
        this.host = host;
        this.menus = menus;
    }

    /** The menu and its dial opened under the hours button, or shut where they are open. */
    void toggle(Button button) {
        opener = button;
        dropDrag();
        int least = ButtonFace.width(false, List.of(DayDial.End.values()).stream()
            .mapToInt(end -> host.font().width(Labels.said(endKey(end), hour(WIDEST_HOUR)))).max().orElse(0));
        menus.toggle(button, options(), least, ROOM, DayDial.SIZE);
    }

    /** Whether the dial is open. */
    boolean isOpen() {
        return opener != null && menus.openFrom(opener);
    }

    /**
     * A press while the dial is open: with the left button, on an end's ring, the end held to drag, and elsewhere on
     * the track kept, dragged to slide the arc where it lies inside it and else to begin an arc, or let go to set an
     * end there; any press on the dial's square taken, the menu kept open. None taken off the dial. A drag whose
     * release went astray, as the window lost the mouse, ends here, the options saying the design's hours again.
     */
    boolean pressed(double x, double y, boolean left) {
        if (left) {
            boolean shown = dragged != null;
            dropDrag();
            if (shown && isOpen()) {
                menus.refresh(options());
            }
        }
        Optional<DayDial> dial = dial();
        if (dial.isEmpty() || !dial.get().contains(x, y)) {
            return false;
        }
        if (!left) {
            return true;
        }
        LitHours now = hours();
        Optional<DayDial.End> end = dial.get().endAt(now, x, y);
        if (end.isPresent()) {
            held = end.get();
            dragged = now;
        } else if (dial.get().onTrack(x, y)) {
            pressedAt = dial.get().hourOf(x, y);
            pressedInArc = !now.allDay() && now.litAt(dial.get().hourUnder(x, y));
        }
        return true;
    }

    /** Whether a drag holds an end of the open dial or its arc, or a press on its track. */
    boolean isDragging() {
        return (held != null || pressedAt != null || grabbedAt != null) && isOpen();
    }

    /**
     * The end held pulled toward the hour nearest a place, the shorter way round, short of the other end; the arc
     * grabbed slid round the whole hours the drag has gone. A press on the track dragged half an hour round takes the
     * arc where it lies inside it, and elsewhere begins an arc of an hour from the hour nearest it the way the drag
     * went, holding that way's end. The options say the hours as they go.
     */
    void dragged(double x, double y) {
        Optional<DayDial> open = dial();
        if (open.isEmpty()) {
            return;
        }
        DayDial dial = open.get();
        LitHours before = dragged;
        if (pressedAt != null) {
            double way = DayDial.way(pressedAt, dial.hourOf(x, y));
            if (Math.abs(way) < BEGIN) {
                return;
            }
            if (pressedInArc) {
                grabbedAt = pressedAt;
            } else {
                held = way > 0 ? DayDial.End.TO : DayDial.End.FROM;
                dragged = DayDial.begun((int) Math.round(pressedAt) % LitHours.HOURS, held);
            }
            pressedAt = null;
        }
        dragged = grabbedAt != null
            ? DayDial.slid(hours(), (int) Math.round(DayDial.way(grabbedAt, dial.hourOf(x, y))))
            : DayDial.pulled(dragged, held, dial.nearestHour(x, y));
        if (!dragged.equals(before)) {
            menus.refresh(options());
        }
    }

    /**
     * The drag let go: the hours it set made the design's, as one change, where they differ and the dial is still
     * open, the options, which said them as the drag went, saying a bare press's too; a drag the dial shut under, by
     * Escape, a key's gesture or the screen laid out afresh, dropped. None held after.
     */
    void letGo() {
        if (held == null && pressedAt == null && grabbedAt == null) {
            return;
        }
        LitHours set = pressedAt != null ? DayDial.clicked(hours(), (int) Math.round(pressedAt) % LitHours.HOURS)
            : dragged;
        dropDrag();
        if (isOpen() && !set.equals(hours())) {
            host.edit(editor().lit(set));
            menus.refresh(options());
        }
    }

    /**
     * The dial in the open menu's room: the track and arc for the hours shown, the end held or with the keyboard's
     * focus marked, a preset's hours shown under the mouse without the ends, its fills kept from frame to frame while
     * nothing they show changes; the marks round it in the text's tint; in its middle what it shows, and the hours
     * under it, all day where it is, the hour of the end held, or both as the arc slides, in the spark as a drag takes
     * it round.
     */
    void draw(GuiGraphics graphics) {
        Optional<DayDial> open = dial();
        if (open.isEmpty()) {
            return;
        }
        DayDial dial = open.get();
        LitHours shown = shown();
        DayDial.End marked = held != null ? held : grabbedAt != null ? null : endFocused();
        boolean previewed = previewed(shown);
        List<Object> key = Arrays.asList(dial, shown, marked, previewed);
        if (!key.equals(drawnFor)) {
            drawn = previewed ? dial.preview(shown) : dial.fills(shown, marked);
            drawnFor = key;
        }
        Paint.fillAll(graphics, drawn);
        for (DayDial.Placed mark : dial.marks()) {
            host.icons().draw(graphics, mark.x(), mark.y(), ChromeIcons.CELL, ChromeIcons.CELL,
                ChromeIcons.u(ChromeIcons.of(mark.mark())), ChromeIcons.v(Chrome.State.IDLE), ChromeIcons.CELL,
                ChromeIcons.CELL);
        }
        Level level = Minecraft.getInstance().level;
        if (level != null && SignBlock.dayGoesRound(level)) {
            Paint.fill(graphics, dial.now(LitHours.timeOfDay(SignBlock.dayTime(level))));
        }
        int middle = (int) dial.middleX();
        int top = (int) dial.middleY() - LINE + 1;
        Font font = host.font();
        String lit = Labels.of("hours.lit").getString();
        Paint.text(graphics, font, lit, middle - font.width(lit) / 2, top, Chrome.MUTED);
        if (shown.allDay()) {
            String allDay = Labels.of("hours.all_day").getString();
            Paint.text(graphics, font, allDay, middle - font.width(allDay) / 2, top + LINE, Chrome.TEXT);
            return;
        }
        String from = hour(shown.from());
        String to = hour(shown.to());
        int x = middle - font.width(from + DASH + to) / 2;
        boolean sliding = grabbedAt != null;
        Paint.text(graphics, font, from, x, top + LINE,
            sliding || held == DayDial.End.FROM ? Chrome.SPARK : Chrome.TEXT);
        Paint.text(graphics, font, DASH, x + font.width(from), top + LINE, Chrome.TEXT);
        Paint.text(graphics, font, to, x + font.width(from + DASH), top + LINE,
            sliding || held == DayDial.End.TO ? Chrome.SPARK : Chrome.TEXT);
    }

    /** The hours a design is lit, in words: its preset's name, or from one hour to another. */
    static Component words(LitHours hours) {
        return DayDial.Preset.of(hours).map(preset -> Labels.of(presetKey(preset)))
            .orElseGet(() -> Component.literal(clock(hours)));
    }

    /** The widest the hours' words are, any preset's name or two hours apart, for the hours button's room. */
    static int widest(Font font) {
        int named = List.of(DayDial.Preset.values()).stream()
            .mapToInt(preset -> font.width(Labels.of(presetKey(preset)))).max().orElse(0);
        return Math.max(named, font.width(hour(WIDEST_HOUR) + DASH + hour(WIDEST_HOUR)));
    }

    /**
     * What the hint says while the dial is open: how to set other hours on it, all day where to press to begin some,
     * or, in a level whose day stands still, as the Nether's and the End's, that the hours do not apply there.
     */
    Optional<Component> hint() {
        if (!isOpen()) {
            return Optional.empty();
        }
        Level level = Minecraft.getInstance().level;
        if (level != null && !SignBlock.dayGoesRound(level)) {
            return Optional.of(Labels.of("hours.no_day"));
        }
        return Optional.of(Labels.of(hours().allDay() ? "hours.hint.start" : "hours.hint"));
    }

    /**
     * Whether the design's hours light it now, in the level the designer is open in, and when that next turns, for
     * the hours button's hint: none all day, or where the level's day stands still.
     */
    Optional<Component> now() {
        Level level = Minecraft.getInstance().level;
        LitHours hours = hours();
        if (level == null || hours.allDay() || !SignBlock.dayGoesRound(level)) {
            return Optional.empty();
        }
        boolean lit = hours.litAtTime(SignBlock.dayTime(level));
        int turns = lit ? hours.to() : hours.from();
        return Optional.of(Labels.said(lit ? "hours.now.lit" : "hours.now.dark", hour(turns)));
    }

    /**
     * The dial's hours shown, for the play tests: from-to, after a colon the end held, the arc slid, a press kept or a
     * preset's hours previewed.
     */
    String report() {
        LitHours shown = shown();
        String holding = held != null ? ":" + held.name().toLowerCase(Locale.ROOT)
            : grabbedAt != null ? ":slid" : pressedAt != null ? ":pressed" : previewed(shown) ? ":preview" : "";
        return isOpen() ? shown.from() + "-" + shown.to() + holding : "";
    }

    /** Where the dial stands while it is open, its square's top left and middle, for the play tests; empty shut. */
    String placed() {
        return dial().map(dial -> dial.left() + "," + dial.top() + "," + dial.middleX() + "," + dial.middleY())
            .orElse("");
    }

    // The menu's options: the presets, the one in force marked, a pick setting it; then the arc's ends, stepped by Left
    // and Right or the wheel, greyed all day, which has none, a dash for their hours. While a drag holds hours, they
    // are the ones in force.
    private List<MenuPart.Option> options() {
        List<MenuPart.Option> options = new ArrayList<>();
        for (DayDial.Preset preset : DayDial.Preset.values()) {
            Component name = Labels.of(presetKey(preset));
            options.add(new MenuPart.Option(name, name.getString(), null, Labels.of(presetKey(preset) + ".about"),
                () -> menus.picked(editor().lit(preset.hours())),
                () -> DayDial.Preset.of(current()).filter(preset::equals).isPresent()));
        }
        LitHours now = current();
        for (DayDial.End end : DayDial.End.values()) {
            String at = now.allDay() ? DASH : hour(end == DayDial.End.FROM ? now.from() : now.to());
            Component said = Labels.said(endKey(end), at);
            options.add(new MenuPart.Option(said, said.getString(), null, Labels.of("hours.end.about"), () -> { },
                () -> false, !now.allDay(), steps -> step(end, steps)));
        }
        return options;
    }

    // An end stepped some hours on or back from the arrows: the design's hours changed where it moves, as one change,
    // and the menu's ends say so; none while a drag holds hours, which its letting go sets.
    private void step(DayDial.End end, int steps) {
        LitHours now = hours();
        if (now.allDay() || isDragging()) {
            return; // all day picked while the options still offered its ends, or a drag under way
        }
        LitHours stepped = DayDial.stepped(now, end, steps);
        if (!stepped.equals(now)) {
            host.edit(editor().lit(stepped));
            menus.refresh(options());
        }
    }

    // The hours shown: those a drag holds; else the preset's under the mouse or with the keyboard's focus; else the
    // design's.
    private LitHours shown() {
        if (dragged != null) {
            return dragged;
        }
        int pointed = menus.pointed();
        DayDial.Preset[] presets = DayDial.Preset.values();
        return pointed >= 0 && pointed < presets.length ? presets[pointed].hours() : hours();
    }

    // Whether the hours shown are a preset's under the mouse or with the keyboard's focus, not the design's: drawn
    // without the ends, as nothing there is held to drag.
    private boolean previewed(LitHours shown) {
        return dragged == null && !shown.equals(hours());
    }

    // The hours in force: those a drag holds, else the design's.
    private LitHours current() {
        return dragged != null ? dragged : hours();
    }

    // No drag held or pressed.
    private void dropDrag() {
        held = null;
        dragged = null;
        pressedAt = null;
        pressedInArc = false;
        grabbedAt = null;
    }

    // The end whose option has the keyboard's focus, or none.
    @Nullable
    private DayDial.End endFocused() {
        int end = menus.pointed() - DayDial.Preset.values().length;
        return host.keyboardLast() && end >= 0 && end < DayDial.End.values().length ? DayDial.End.values()[end] : null;
    }

    // The dial in the open menu's room, inside the frame's reach at its left and centered up and down beside the
    // options.
    private Optional<DayDial> dial() {
        if (!isOpen()) {
            return Optional.empty();
        }
        int[] frame = menus.frame();
        return Optional.of(new DayDial(frame[0] + Menu.REACH, frame[1] + (frame[3] - frame[1] - DayDial.SIZE) / 2));
    }

    private LitHours hours() {
        return editor().design().litHours();
    }

    private Editor editor() {
        return host.gestures().editor();
    }

    // From one hour to the other, on a 24-hour clock.
    private static String clock(LitHours hours) {
        return hour(hours.from()) + DASH + hour(hours.to());
    }

    // An hour on the clock, as the language writes it.
    private static String hour(int hour) {
        return Labels.said("hours.hour", hour).getString();
    }

    private static String presetKey(DayDial.Preset preset) {
        return "hours." + preset.name().toLowerCase(Locale.ROOT);
    }

    private static String endKey(DayDial.End end) {
        return "hours." + end.name().toLowerCase(Locale.ROOT);
    }
}
