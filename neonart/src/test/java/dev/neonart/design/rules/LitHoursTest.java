package dev.neonart.design.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

/** The hours a sign is lit: the hour at a time of day, windows round midnight or not, and a design keeping its own. */
class LitHoursTest {
    /** The game's day starts at 6:00, an hour a thousand ticks: noon at 6,000, dusk at 12,000, midnight at 18,000. */
    @Test
    void theGamesDayStartsAtSixAnHourAThousandTicks() {
        assertEquals(6, LitHours.hourAt(0));
        assertEquals(6, LitHours.hourAt(999));
        assertEquals(7, LitHours.hourAt(1000));
        assertEquals(12, LitHours.hourAt(6000));
        assertEquals(18, LitHours.hourAt(12000));
        assertEquals(0, LitHours.hourAt(18000));
        assertEquals(5, LitHours.hourAt(23999));
        assertEquals(6, LitHours.hourAt(24000));
        assertEquals(19, LitHours.hourAt(5 * 24000L + 13000));
        assertEquals(5, LitHours.hourAt(-1000), "a time of day set below none");
    }

    /** Lit from the first hour through the hour before the last, round midnight where the last comes first. */
    @Test
    void litFromTheFirstHourToTheStartOfTheLastRoundMidnightToo() {
        assertEquals(List.of(18, 19, 20, 21, 22, 23, 0, 1, 2, 3, 4, 5), lit(new LitHours(18, 6)));
        assertEquals(List.of(18, 19, 20, 21, 22, 23), lit(new LitHours(18, 0)));
        assertEquals(List.of(6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17), lit(new LitHours(6, 18)));
        assertEquals(List.of(23), lit(new LitHours(23, 0)));
        assertEquals(12, new LitHours(18, 6).hours());
        assertEquals(1, new LitHours(23, 0).hours());
        assertEquals(23, new LitHours(6, 5).hours());
    }

    /** The same hour at both ends lights all day, kept as the default is, so all day is one value. */
    @Test
    void theSameHourAtBothEndsLightsAllDay() {
        assertEquals(LitHours.HOURS, lit(LitHours.ALL_DAY).size());
        assertEquals(LitHours.HOURS, lit(new LitHours(18, 18)).size());
        assertTrue(new LitHours(18, 18).allDay());
        assertEquals(LitHours.ALL_DAY, new LitHours(18, 18));
        assertFalse(new LitHours(18, 6).allDay());
        assertEquals(24, LitHours.ALL_DAY.hours());
    }

    /** Where a level's day does not go round, as the Nether's and the End's, a sign is lit whatever its hours. */
    @Test
    void whereTheDayStandsStillASignIsLitWhateverItsHours() {
        LitHours night = new LitHours(18, 6);
        assertFalse(night.litIn(true, 6000), "noon where the day goes round");
        assertTrue(night.litIn(false, 6000), "the same time where it stands still");
        assertTrue(night.litIn(true, 13000));
        assertTrue(LitHours.ALL_DAY.litIn(true, 6000));
    }

    /** A sign checks its hours once a second, on its own tick of it: every place once in any twenty ticks. */
    @Test
    void aSignChecksItsHoursOnceASecondOnItsOwnTick() {
        for (long place : new long[] {0, 7, -3, 123_456_789_012L}) {
            long checks = LongStream.range(1000, 1020).filter(tick -> LitHours.checkedOn(tick, place)).count();
            assertEquals(1, checks, "place " + place);
        }
        assertTrue(LitHours.checkedOn(40, 20) && !LitHours.checkedOn(41, 20));
    }

    /** A time of day is lit as its hour is: a sign lit at night is on at 19:00 and at 3:00, off at 7:00 and noon. */
    @Test
    void aTimeOfDayIsLitAsItsHourIs() {
        LitHours night = new LitHours(18, 6);
        assertTrue(night.litAtTime(13000));
        assertTrue(night.litAtTime(21000));
        assertTrue(night.litAtTime(12000), "from dusk");
        assertFalse(night.litAtTime(11999), "not before it");
        assertFalse(night.litAtTime(1000));
        assertFalse(night.litAtTime(6000));
        assertFalse(night.litAtTime(0), "off at dawn");
    }

    @Test
    void onlyHoursOfADayAreHours() {
        assertThrows(IllegalArgumentException.class, () -> new LitHours(24, 6));
        assertThrows(IllegalArgumentException.class, () -> new LitHours(18, -1));
    }

    @Test
    void aDesignKeepsItsLitHoursThroughEveryChange() {
        LitHours evening = new LitHours(18, 0);
        Design design = Design.blank(2, 1).withLitHours(evening);
        assertEquals(LitHours.ALL_DAY, Design.blank(2, 1).litHours());
        assertEquals(evening, design.withBacking(Backing.BOARD).litHours());
        assertEquals(evening, design.withSwitching(Switching.ON_WHILE_POWERED).litHours());
        assertEquals(evening, design.withTube(Tube.open(0xFF0000, List.of(Point.sharp(1, 1),
            Point.sharp(9, 9)))).litHours());
        assertEquals(evening, design.resized(3, 2).litHours());
        assertEquals(Switching.ON_WHILE_POWERED,
            Design.blank(2, 1).withSwitching(Switching.ON_WHILE_POWERED).withLitHours(evening).switching());
    }

    // The hours of the day lit, from 6:00 round.
    private static List<Integer> lit(LitHours hours) {
        return IntStream.range(0, LitHours.HOURS).map(hour -> (hour + 6) % LitHours.HOURS).filter(hours::litAt)
            .boxed().toList();
    }
}
