package dev.neonart.designer.rules;

import dev.neonart.design.rules.LitHours;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * The day as a dial, as the hours a sign is lit are set on it: a clock of the day's 24 hours read as the sky goes,
 * dawn (6:00) at the left, noon at the top, dusk (18:00) at the right and midnight at the foot, the hours running
 * clockwise. A track round it, dim warm through the day's half and dim blue through the night's, ticked every three
 * hours and longer at the four quarters; the hours lit a glowing arc along it, as a lit tube, a hollow ring at each
 * end to drag, the end held or with the keyboard's focus a solid square; round it, outside the track, the sun at the
 * top, the moon at the foot, sunrise at the left and sunset at the right, each on its quarter, and a dot between them
 * and the track at the time it is now. It stands in a square {@link #SIZE} units across from its top left, in the
 * screen's units.
 */
public record DayDial(int left, int top) {
    /** The dial's square, marks and all, in units across and up. */
    public static final int SIZE = 116;
    /** The track's outer radius and its width, in units: a ring 84 across. */
    public static final int OUTER = 42;
    public static final int TRACK = 6;
    /** How far from an end's ring a press still takes it, in units. */
    public static final int GRIP = 6;
    // How far the glow reaches out from a lit track on each side, in units: the pool, then its dim edge.
    private static final int GLOW = 2;
    // The width of a lit track's hot core, and how far ticks reach past the track at the quarters.
    private static final double CORE = 1.0;
    private static final int LONG_TICK = GLOW;
    // The track's colors through the day and the night unlit: a dim warm and a dim blue, as far from the popup's plum.
    static final int DAY = 0xFF553410;
    static final int NIGHT = 0xFF2C3566;
    // The ticks' color: plain on the warm day and the blue night alike.
    static final int TICK = Chrome.DISABLED;
    // How far past the track's edges a press still counts as on it.
    private static final int REACH = 3;
    // The hours from midnight the game's day turns to night and back, as the dial's halves split.
    private static final int DUSK = 18;
    private static final int DAWN = 6;
    // How far out of the track's outer edge a mark's glyph stands: room for the time's dot between, clear of the
    // quarters' ticks and the glow by a unit, and of the glyph by one.
    private static final int MARK_GAP = 6;
    // The time's dot: its side, and how far out of the track's outer edge its middle stands.
    private static final int NOW = 2;
    private static final double NOW_OUT = GLOW + 2;

    /** An end of the lit hours: where they start, lit from, or where they stop, dark from. */
    public enum End {
        FROM, TO
    }

    /** The four marks round the dial, where the sky is at each quarter. */
    public enum Mark {
        SUN, MOON, SUNRISE, SUNSET
    }

    /**
     * The hours offered beside the dial, each by its name: all day; at night, from dusk till dawn, as the sky reddens
     * till a bed wakes its sleeper; in the evening, from dusk till midnight; and in the day, from dawn till dusk.
     */
    public enum Preset {
        ALWAYS(LitHours.ALL_DAY), AT_NIGHT(new LitHours(DUSK, DAWN)), IN_THE_EVENING(new LitHours(DUSK, 0)),
        IN_THE_DAY(new LitHours(DAWN, DUSK));

        private final LitHours hours;

        Preset(LitHours hours) {
            this.hours = hours;
        }

        /** The hours it lights. */
        public LitHours hours() {
            return hours;
        }

        /** The one lighting some hours, if one does; all day by any two ends the same is always. */
        public static Optional<Preset> of(LitHours hours) {
            return Arrays.stream(values()).filter(preset -> preset.hours.allDay() ? hours.allDay()
                : preset.hours.equals(hours)).findFirst();
        }
    }

    /** A mark's place: its glyph's top left. */
    public record Placed(Mark mark, int x, int y) {
    }

    /** The middle of the dial, between its units: its square's middle. */
    public double middleX() {
        return left + SIZE / 2.0;
    }

    public double middleY() {
        return top + SIZE / 2.0;
    }

    /** Whether a place on the screen lies within the dial's square. */
    public boolean contains(double x, double y) {
        return x >= left && x < left + SIZE && y >= top && y < top + SIZE;
    }

    /**
     * The angle an hour of the day lies at on the dial, in radians counterclockwise from the right, as the sky goes:
     * dawn, 6, at the left (π), noon at the top, dusk at the right (0) and midnight at the foot. Hours between are
     * fractions of the way, round the clock.
     */
    public static double angle(double hour) {
        return Math.PI - (hour - DAWN) * Math.PI / 12;
    }

    /** The hours of the day, from 0 to 24, at an angle on the dial, as {@link #angle} turned back. */
    public static double hourAtAngle(double angle) {
        double hour = DAWN + (Math.PI - angle) * 12 / Math.PI;
        return ((hour % LitHours.HOURS) + LitHours.HOURS) % LitHours.HOURS;
    }

    /** A place's hours of the day, from 0 to 24, by the way it lies from the dial's middle. */
    public double hourOf(double x, double y) {
        return hourAtAngle(Math.atan2(middleY() - y, x - middleX()));
    }

    /** The hour nearest a place, round the dial, as an end dragged there snaps to. */
    public int nearestHour(double x, double y) {
        return (int) Math.round(hourOf(x, y)) % LitHours.HOURS;
    }

    /** The hour whose part of the track a place lies over. */
    public int hourUnder(double x, double y) {
        return (int) Math.floor(hourOf(x, y)) % LitHours.HOURS;
    }

    /** Whether a place lies on the track, or as near it as a press still takes. */
    public boolean onTrack(double x, double y) {
        double from = Math.hypot(x - middleX(), y - middleY());
        return from >= OUTER - TRACK - REACH && from <= OUTER + REACH;
    }

    /** The middle of the track at an hour, on the screen: where an end's ring stands. */
    public double[] at(int hour) {
        return onTrackAt(hour);
    }

    // The middle of the track at a time of day, in hours, on the screen.
    private double[] onTrackAt(double hour) {
        double angle = angle(hour);
        double radius = OUTER - TRACK / 2.0;
        return new double[] {middleX() + radius * Math.cos(angle), middleY() - radius * Math.sin(angle)};
    }

    /**
     * The end of lit hours whose ring a place lies on, the nearer where both are near; none all day, nor where the
     * place lies nearer the arc's middle than either end, so a short arc, its rings' grips meeting, slides from there.
     */
    public Optional<End> endAt(LitHours hours, double x, double y) {
        if (hours.allDay()) {
            return Optional.empty();
        }
        double toFrom = distance(at(hours.from()), x, y);
        double toTo = distance(at(hours.to()), x, y);
        double middle = hours.from() + Math.floorMod(hours.to() - hours.from(), LitHours.HOURS) / 2.0;
        double nearer = Math.min(toFrom, toTo);
        if (nearer > GRIP || distance(onTrackAt(middle), x, y) < nearer) {
            return Optional.empty();
        }
        return Optional.of(toFrom <= toTo ? End.FROM : End.TO);
    }

    /**
     * Lit hours with an end moved to an hour: the same where that would meet the other end, as the two never meet, a
     * whole day set only as all day.
     */
    public static LitHours moved(LitHours hours, End end, int hour) {
        int to = Math.floorMod(hour, LitHours.HOURS);
        if (end == End.FROM) {
            return to == hours.to() ? hours : new LitHours(to, hours.to());
        }
        return to == hours.from() ? hours : new LitHours(hours.from(), to);
    }

    /**
     * Lit hours a bare press on the track at an hour sets: lit all day, an hour lit from it; else the nearer end moved
     * to it, as a range slider's, where that leaves the ends apart.
     */
    public static LitHours clicked(LitHours hours, int hour) {
        if (hours.allDay()) {
            return new LitHours(hour, (hour + 1) % LitHours.HOURS);
        }
        End nearer = round(hour, hours.from()) <= round(hour, hours.to()) ? End.FROM : End.TO;
        return moved(hours, nearer, hour);
    }

    /**
     * The arc a press dragged off its hour begins: an hour from it, on round for the off end held, back for the on end.
     */
    public static LitHours begun(int hour, End held) {
        int next = (hour + 1) % LitHours.HOURS;
        int last = (hour + LitHours.HOURS - 1) % LitHours.HOURS;
        return held == End.TO ? new LitHours(hour, next) : new LitHours(last, hour);
    }

    /**
     * Lit hours slid some hours round, later or earlier where fewer than none, both ends together, as a drag inside the
     * arc takes it: as many hours lit; all day stays all day.
     */
    public static LitHours slid(LitHours hours, int by) {
        if (hours.allDay()) {
            return hours;
        }
        return new LitHours(Math.floorMod(hours.from() + by, LitHours.HOURS),
            Math.floorMod(hours.to() + by, LitHours.HOURS));
    }

    /**
     * The hours from one place on the dial to another, the shorter way round, later or earlier where fewer than none,
     * to the minute: as far as a drag has gone round.
     */
    public static double way(double from, double to) {
        int minutes = LitHours.HOURS * 60;
        long round = Math.floorMod(Math.round((to - from) * 60), minutes);
        return (round > minutes / 2 ? round - minutes : round) / 60.0;
    }

    /**
     * Lit hours with an end pulled toward an hour, as a drag takes it, the shorter way round and stopping an hour short
     * of the other end, so the ends never pass each other.
     */
    public static LitHours pulled(LitHours hours, End end, int hour) {
        int now = end == End.FROM ? hours.from() : hours.to();
        int way = Math.floorMod(hour - now + LitHours.HOURS / 2, LitHours.HOURS) - LitHours.HOURS / 2;
        return stepped(hours, end, way);
    }

    /**
     * Lit hours with an end stepped some hours later, or earlier where fewer than none, stopping an hour short of the
     * other end, as the arrows step it.
     */
    public static LitHours stepped(LitHours hours, End end, int by) {
        LitHours stepped = hours;
        int step = Integer.signum(by);
        for (int i = 0; i < Math.abs(by); i++) {
            int hour = (end == End.FROM ? stepped.from() : stepped.to()) + step;
            LitHours next = moved(stepped, end, hour);
            if (next.equals(stepped)) {
                break;
            }
            stepped = next;
        }
        return stepped;
    }

    /**
     * The marks round the dial, each an icon's cell centered across its quarter, as an icon centers its cell in a
     * button, and its glyph as far out of the track as the others'.
     */
    public List<Placed> marks() {
        int middle = SIZE / 2 - ChromeIcons.CELL / 2;
        int near = SIZE / 2 - OUTER - MARK_GAP - ChromeIcons.GLYPH;
        int far = SIZE / 2 + OUTER + MARK_GAP;
        return List.of(new Placed(Mark.SUN, left + middle, top + near), new Placed(Mark.MOON, left + middle, top + far),
            new Placed(Mark.SUNRISE, left + near, top + middle), new Placed(Mark.SUNSET, left + far, top + middle));
    }

    /**
     * The dial drawn for lit hours, as fills: each unit of the square within reach of the track the color it takes,
     * runs of one color along a row as one fill. The glow under a lit arc in the pool, then the track, dim warm by day
     * and dim blue by night, lit along the arc with a hot core, ticks over the unlit track every three hours where it
     * is unlit both sides of them; then each end in the spark, a ring round an ink window, or where it is held a solid
     * square, and where it has the keyboard's focus ringed outside its ink edge in the spark, as a focused button is.
     */
    public List<Chrome.Fill> fills(LitHours hours, @Nullable End held, @Nullable End focused) {
        List<Chrome.Fill> fills = preview(hours);
        if (!hours.allDay()) {
            fills.addAll(ring(hours.from(), held == End.FROM, focused == End.FROM));
            fills.addAll(ring(hours.to(), held == End.TO, focused == End.TO));
        }
        return fills;
    }

    /**
     * The dial drawn for hours only shown, as a preset's under the mouse: as {@link #fills} draws them, but without the
     * ends' rings, as nothing there is held to drag.
     */
    public List<Chrome.Fill> preview(LitHours hours) {
        List<Chrome.Fill> fills = new ArrayList<>();
        for (int row = 0; row < SIZE; row++) {
            addRow(fills, hours, row);
        }
        return fills;
    }

    // A row of the square's units added as fills, a run of one color as one, the units off the dial left out.
    private void addRow(List<Chrome.Fill> fills, LitHours hours, int row) {
        int runFrom = 0;
        int runColor = 0;
        for (int col = 0; col <= SIZE; col++) {
            int color = col < SIZE ? color(hours, col + 0.5 - SIZE / 2.0, SIZE / 2.0 - row - 0.5) : 0;
            if (color == runColor) {
                continue;
            }
            if (runColor != 0) {
                fills.add(new Chrome.Fill(left + runFrom, top + row, left + col, top + row + 1, runColor));
            }
            runFrom = col;
            runColor = color;
        }
    }

    // The color of the dial at a place from its middle, x right and y up: none off the track and the reach of its glow
    // and ticks, which the most of the square is, worked out before its angle.
    private static int color(LitHours hours, double x, double y) {
        double radius = Math.hypot(x, y);
        if (radius >= OUTER + GLOW || radius < OUTER - TRACK - GLOW) {
            return 0;
        }
        double hour = hourAtAngle(Math.atan2(y, x));
        boolean onTrack = radius >= OUTER - TRACK && radius < OUTER;
        if (hours.litAt((int) Math.floor(hour) % LitHours.HOURS)) {
            return onTrack ? lit(radius) : glow(radius);
        }
        if (tick(hours, hour, radius)) {
            return TICK;
        }
        if (!onTrack) {
            return 0;
        }
        return hour >= DAWN && hour < DUSK ? DAY : NIGHT;
    }

    // A lit track so far from the middle: the light, its middle a hot core.
    private static int lit(double radius) {
        return Math.abs(radius - (OUTER - TRACK / 2.0)) < CORE ? Chrome.SPARK : Chrome.LIGHT;
    }

    // A lit track's glow so far from the middle, off the track: the pool next to it, then its dim edge, as a selected
    // control's glow fades.
    private static int glow(double radius) {
        double off = radius >= OUTER ? radius - OUTER : OUTER - TRACK - radius;
        return off < 1 ? Chrome.POOL : Chrome.POOL_DIM;
    }

    // Whether a place, at an hour and so far from the middle, lies on a tick: a unit's width across the track on each
    // three hours unlit both sides, never cut short by an arc's end; the quarters', which lie along the units' edges
    // through the middle, two units wide, reaching past the track on both sides.
    private static boolean tick(LitHours hours, double hour, double radius) {
        long round = Math.round(hour);
        int nearest = (int) (round % LitHours.HOURS);
        if (nearest % 3 != 0 || hours.litAt(nearest) || hours.litAt((nearest + LitHours.HOURS - 1) % LitHours.HOURS)) {
            return false;
        }
        boolean quarter = nearest % 6 == 0;
        double across = Math.abs(hour - round) * Math.PI / 12 * radius;
        if (across >= (quarter ? 1.0 : 0.5)) {
            return false;
        }
        int past = quarter ? LONG_TICK : 0;
        return radius >= OUTER - TRACK - past && radius < OUTER + past;
    }

    // An end at an hour in the spark, as a point's handle: a ring round an ink window in an ink edge with its corners
    // cut, hollow; held, a solid square in a square ink edge; with the keyboard's focus, a ring of the spark outside
    // its edge, corners cut.
    private List<Chrome.Fill> ring(int hour, boolean held, boolean focused) {
        double[] at = at(hour);
        int x = (int) Math.round(at[0]);
        int y = (int) Math.round(at[1]);
        List<Chrome.Fill> fills = new ArrayList<>(Chrome.handle(x, y, Chrome.SPARK, held));
        if (!held) {
            fills.add(new Chrome.Fill(x - 1, y - 1, x + 1, y + 1, Chrome.INK));
        }
        if (focused) {
            fills.addAll(Chrome.ring(x - 4, y - 4, x + 4, y + 4, Chrome.SPARK, true));
        }
        return fills;
    }

    /** The time it is now, as a dot in the text's tint just outside the track, at hours from 0 up to 24. */
    public List<Chrome.Fill> now(double hour) {
        double angle = angle(hour);
        double radius = OUTER + NOW_OUT;
        int x = (int) Math.round(middleX() + radius * Math.cos(angle) - NOW / 2.0);
        int y = (int) Math.round(middleY() - radius * Math.sin(angle) - NOW / 2.0);
        return List.of(new Chrome.Fill(x, y, x + NOW, y + NOW, Chrome.TEXT));
    }

    // How many hours apart two hours are round the clock, the shorter way.
    private static int round(int hour, int other) {
        int apart = Math.floorMod(hour - other, LitHours.HOURS);
        return Math.min(apart, LitHours.HOURS - apart);
    }

    private static double distance(double[] at, double x, double y) {
        return Math.hypot(at[0] - x, at[1] - y);
    }
}
