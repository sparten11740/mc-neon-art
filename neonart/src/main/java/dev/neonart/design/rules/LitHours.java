package dev.neonart.design.rules;

/**
 * The hours of the day a sign is lit, on a 24-hour clock: from an hour, lit through it, to another, dark from its
 * start, round midnight where the second comes first, or all day where the two are the same, kept as 0 to 0, so all day
 * is one value. A sign's default is all day. The game's day starts at 6:00, sunrise, at its tick 0, and an hour is
 * 1,000 ticks.
 */
public record LitHours(int from, int to) {
    /** Lit day and night: a sign's default. */
    public static final LitHours ALL_DAY = new LitHours(0, 0);
    /** The hours on the clock. */
    public static final int HOURS = 24;
    /** The game's ticks in a day, and in an hour. */
    public static final int DAY_TICKS = 24_000;
    public static final int HOUR_TICKS = DAY_TICKS / HOURS;
    // The hour the game's day starts at, its tick 0.
    private static final int SUNRISE = 6;
    // The game's ticks between two checks of a sign's hours: a second.
    private static final int CHECKED = 20;

    public LitHours {
        if (from < 0 || from >= HOURS || to < 0 || to >= HOURS) {
            throw new IllegalArgumentException("lit from " + from + " to " + to + ", not hours of a day");
        }
        if (from == to) {
            from = 0;
            to = 0;
        }
    }

    /** Whether lit all day. */
    public boolean allDay() {
        return from == to;
    }

    /** How many of the day's hours it is lit. */
    public int hours() {
        return allDay() ? HOURS : Math.floorMod(to - from, HOURS);
    }

    /** Whether lit through an hour of the day, 0 to 23. */
    public boolean litAt(int hour) {
        return allDay() || Math.floorMod(hour - from, HOURS) < hours();
    }

    /** Whether lit at a time of day, in the game's ticks from the start of its first day. */
    public boolean litAtTime(long dayTime) {
        return litAt(hourAt(dayTime));
    }

    /**
     * Whether lit in a level at a time of day: always where the level's day does not go round, as in the Nether and
     * the End, so redstone alone switches a sign there; else as {@link #litAtTime}.
     */
    public boolean litIn(boolean dayGoesRound, long dayTime) {
        return allDay() || !dayGoesRound || litAtTime(dayTime);
    }

    /**
     * Whether a sign at a place, by its packed position, checks its hours on a tick of the game: once a second, each
     * place on its own tick of it, so a street of signs spreads its checks out.
     */
    public static boolean checkedOn(long gameTime, long place) {
        return Math.floorMod(gameTime, CHECKED) == Math.floorMod(place, CHECKED);
    }

    /** The hour of the day, 0 to 23, at a time of day in the game's ticks. */
    public static int hourAt(long dayTime) {
        return (int) timeOfDay(dayTime);
    }

    /** The time of day on the clock, in hours from 0 up to 24, at a time of day in the game's ticks. */
    public static double timeOfDay(long dayTime) {
        return (Math.floorMod(dayTime, DAY_TICKS) / (double) HOUR_TICKS + SUNRISE) % HOURS;
    }
}
