package dev.neonart.designer.client;

import dev.neonart.design.rules.LitHours;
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
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * The hours a sign is lit, set on the day's dial ({@link DayDial}): a menu under the hours button of the presets, the
 * dial at its left, where a press on an end's ring drags it, the wheel over it steps it an hour, three with Shift, one
 * inside the arc dragged slides it whole, and one elsewhere on the track draws a new arc from the hour pressed. The
 * keyboard's focus goes round the presets and then the arc's two ends on the dial, each stepped an hour by Left and
 * Right, three with Shift. The dial shows the hours of the preset under the mouse or with the keyboard's focus,
 * without the ends to drag, else the design's; while dragged, it and the presets show the hours as letting go sets
 * them: a drag is one change, undone as one.
 */
final class DayDialPart {
    // The room the dial takes beside the menu's options: its square and a section's gap.
    private static final int ROOM = DayDial.SIZE + DesignerLayout.SECTION;
    // The widest hour the words show, for their room, and what stands between two hours, or for none all day.
    private static final int WIDEST_HOUR = 23;
    private static final String DASH = "\u2013";
    // How many hours Left and Right, or a notch of the wheel, step an end with Shift held.
    private static final int SHIFT_STEPS = 3;
    // How long after its last notch, in milliseconds, the wheel keeps stepping the end it stepped, which a notch moves
    // from under the mouse: an hour round the track lies farther than an end's grip reaches.
    private static final long WHEELING = 1000;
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
    // The end of the arc with the keyboard's focus, stepped by Left and Right; null while a preset has it, or nothing.
    @Nullable
    private DayDial.End focusedEnd;
    // The end the wheel last stepped, and when, which it keeps stepping while it turns on over the dial; the part of a
    // notch it turned, kept for its next turn the same way.
    @Nullable
    private DayDial.End wheeled;
    private long wheeledAt;
    private double turning;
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
        focusedEnd = null;
        wheeled = null;
        turning = 0;
        menus.toggle(button, options(), 0, ROOM, DayDial.SIZE);
    }

    /**
     * A key while the dial is open: Up and Down, and Tab and Shift+Tab, step the keyboard's focus round the presets and
     * then the arc's two ends, none all day, which has none; Left and Right step the end with the focus an hour on or
     * back, three with Shift. None taken but these, or Left and Right while a preset has the focus, which the menu
     * takes.
     */
    boolean keyed(String name, boolean shift) {
        if (!isOpen()) {
            return false;
        }
        if (name.equals("left") || name.equals("right")) {
            if (focusedEnd == null) {
                return false;
            }
            step(focusedEnd, (name.equals("right") ? 1 : -1) * (shift ? SHIFT_STEPS : 1));
            return true;
        }
        boolean back = name.equals("up") || name.equals("tab") && shift;
        if (!back && !name.equals("down") && !name.equals("tab")) {
            return false;
        }
        int presets = DayDial.Preset.values().length;
        boolean ends = !hours().allDay();
        List<Boolean> live = new ArrayList<>();
        for (int at = 0; at < presets + DayDial.End.values().length; at++) {
            live.add(at < presets || ends);
        }
        int next = Menu.stepped(live, focusedEnd != null ? presets + focusedEnd.ordinal() : menus.focusedAt(), back);
        focusedEnd = next >= presets ? DayDial.End.values()[next - presets] : null;
        if (focusedEnd != null) {
            menus.focusAside(); // so Enter presses no preset behind the end
            host.say(endWords(focusedEnd));
        } else if (next >= 0) {
            menus.focusAt(next);
        }
        return true;
    }

    /**
     * The wheel turned while the dial is open: over an end's ring, or over the dial while it turns on from stepping
     * one, the end stepped an hour on for each notch up, back for each down, three with Shift held, a part of a notch
     * kept for the next turn the same way over the same end; none taken elsewhere, or while a drag holds hours.
     */
    boolean scrolled(double x, double y, double turned, boolean shift) {
        Optional<DayDial.End> end = wheeling(x, y);
        if (end.isEmpty() || isDragging()) {
            return false;
        }
        if (turning * turned < 0 || end.get() != wheeled) {
            turning = 0;
        }
        turning += turned;
        int notches = (int) turning;
        turning -= notches;
        if (notches != 0) {
            step(end.get(), notches * (shift ? SHIFT_STEPS : 1));
        }
        wheeled = end.get();
        wheeledAt = DesignerKeys.now();
        return true;
    }

    // The end the wheel steps at a place: the one whose ring lies there, else the one it last stepped while it turns
    // on over the dial; none off it.
    private Optional<DayDial.End> wheeling(double x, double y) {
        Optional<DayDial> dial = dial();
        if (dial.isEmpty() || !dial.get().contains(x, y)) {
            return Optional.empty();
        }
        Optional<DayDial.End> under = dial.get().endAt(hours(), x, y);
        boolean turningOn = wheeled != null && DesignerKeys.now() - wheeledAt < WHEELING && !hours().allDay();
        return under.isPresent() ? under : turningOn ? Optional.of(wheeled) : Optional.empty();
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
        wheeled = null;
        turning = 0;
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
        DayDial.End focused = held != null || grabbedAt != null ? null : endFocused();
        boolean previewed = previewed(shown);
        List<Object> key = Arrays.asList(dial, shown, held, focused, previewed);
        if (!key.equals(drawnFor)) {
            drawn = previewed ? dial.preview(shown) : dial.fills(shown, held, focused);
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

    /**
     * Everything the dial and the hours button may say in the hint, at their widest hours, for the status line's room:
     * how to set hours, all day where to begin them, a still day's, an end's named, and whether the sign is lit now.
     */
    static Stream<Component> hints() {
        String widest = hour(WIDEST_HOUR);
        Stream<Component> ends = Arrays.stream(DayDial.End.values())
            .map(end -> Labels.said("hours.end.about", Labels.said(endKey(end), widest).getString()));
        return Stream.concat(Stream.of(Labels.of("hours.hint"), Labels.of("hours.hint.start"),
            Labels.of("hours.no_day"), Labels.said("hours.now.lit", widest), Labels.said("hours.now.dark", widest)),
            ends);
    }

    /** The widest the hours' words are, any preset's name or two hours apart, for the hours button's room. */
    static int widest(Font font) {
        int named = List.of(DayDial.Preset.values()).stream()
            .mapToInt(preset -> font.width(Labels.of(presetKey(preset)))).max().orElse(0);
        return Math.max(named, font.width(hour(WIDEST_HOUR) + DASH + hour(WIDEST_HOUR)));
    }

    /**
     * What the hint says while the dial is open: an end with the keyboard's focus, or under the mouse, named with its
     * hour and how to step it; how to set other hours on it, all day where to press to begin some, or, in a level whose
     * day stands still, as the Nether's and the End's, that the hours do not apply there.
     */
    Optional<Component> hint(double x, double y) {
        Optional<DayDial> dial = dial();
        if (dial.isEmpty()) {
            return Optional.empty();
        }
        Level level = Minecraft.getInstance().level;
        if (level != null && !SignBlock.dayGoesRound(level)) {
            return Optional.of(Labels.of("hours.no_day"));
        }
        LitHours now = hours();
        Optional<DayDial.End> end = isDragging() ? Optional.empty()
            : endFocused() != null ? Optional.of(endFocused()) : wheeling(x, y);
        if (end.isPresent()) {
            return Optional.of(Labels.said("hours.end.about", endWords(end.get()).getString()));
        }
        return Optional.of(Labels.of(now.allDay() ? "hours.hint.start" : "hours.hint"));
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
     * The dial's hours shown, for the play tests: from-to, after a colon the end held, the arc slid, a press kept, a
     * preset's hours previewed or the end with the keyboard's focus.
     */
    String report() {
        LitHours shown = shown();
        DayDial.End focused = endFocused();
        String holding = held != null ? ":" + held.name().toLowerCase(Locale.ROOT)
            : grabbedAt != null ? ":slid" : pressedAt != null ? ":pressed" : previewed(shown) ? ":preview"
            : focused != null ? ":focus-" + focused.name().toLowerCase(Locale.ROOT) : "";
        return isOpen() ? shown.from() + "-" + shown.to() + holding : "";
    }

    /** Where the dial stands while it is open, its square's top left and middle, for the play tests; empty shut. */
    String placed() {
        return dial().map(dial -> dial.left() + "," + dial.top() + "," + dial.middleX() + "," + dial.middleY())
            .orElse("");
    }

    // The menu's options: the presets, the one in force marked, a pick setting it. While a drag holds hours, they are
    // the ones in force.
    private List<MenuPart.Option> options() {
        List<MenuPart.Option> options = new ArrayList<>();
        for (DayDial.Preset preset : DayDial.Preset.values()) {
            Component name = Labels.of(presetKey(preset));
            options.add(new MenuPart.Option(name, name.getString(), null, Labels.of(presetKey(preset) + ".about"),
                () -> menus.picked(editor().lit(preset.hours())),
                () -> DayDial.Preset.of(current()).filter(preset::equals).isPresent()));
        }
        return options;
    }

    // An end stepped some hours on or back from the arrows or the wheel: the design's hours changed where it moves, as
    // one change, and the presets marked afresh; none while a drag holds hours, which its letting go sets.
    private void step(DayDial.End end, int steps) {
        LitHours now = hours();
        if (now.allDay() || isDragging()) {
            return; // all day picked while the options still offered its ends, or a drag under way
        }
        LitHours stepped = DayDial.stepped(now, end, steps);
        if (!stepped.equals(now)) {
            host.edit(editor().lit(stepped));
            menus.refresh(options());
            host.say(endWords(end));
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

    // The end with the keyboard's focus while the keyboard was used last, or none.
    @Nullable
    private DayDial.End endFocused() {
        return host.keyboardLast() && !hours().allDay() ? focusedEnd : null;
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

    // An end's hour in words, as the narrator reads it: on at, or off at, its hour.
    private Component endWords(DayDial.End end) {
        LitHours now = hours();
        return Labels.said(endKey(end), hour(end == DayDial.End.FROM ? now.from() : now.to()));
    }

    private static String endKey(DayDial.End end) {
        return "hours." + end.name().toLowerCase(Locale.ROOT);
    }

    private static String presetKey(DayDial.Preset preset) {
        return "hours." + preset.name().toLowerCase(Locale.ROOT);
    }

}
