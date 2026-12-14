package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.LitHours;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The day as a dial: where its hours lie, how an end is grabbed, dragged and stepped, and how it is drawn. */
class DayDialTest {
    private static final DayDial DIAL = new DayDial(100, 50);
    private static final LitHours NIGHT = new LitHours(18, 6);

    /** Dawn at the left, noon at the top, dusk at the right and midnight at the foot, the hours running clockwise. */
    @Test
    void theHoursLieRoundTheDialAsTheSkyGoes() {
        double[] dawn = DIAL.at(6);
        double[] noon = DIAL.at(12);
        double[] dusk = DIAL.at(18);
        double[] midnight = DIAL.at(0);
        assertTrue(dawn[0] < DIAL.middleX() && Math.abs(dawn[1] - DIAL.middleY()) < 1e-9, "dawn at the left");
        assertTrue(noon[1] < DIAL.middleY() && Math.abs(noon[0] - DIAL.middleX()) < 1e-9, "noon at the top");
        assertTrue(dusk[0] > DIAL.middleX(), "dusk at the right");
        assertTrue(midnight[1] > DIAL.middleY(), "midnight at the foot");
        double[] nine = DIAL.at(9);
        assertTrue(nine[0] < DIAL.middleX() && nine[1] < DIAL.middleY(), "9:00 between dawn and noon, top left");
    }

    /** Every hour's place on the track reads back as that hour, nearest and under alike. */
    @Test
    void everyHoursPlaceReadsBackAsItself() {
        for (int hour = 0; hour < LitHours.HOURS; hour++) {
            double[] at = DIAL.at(hour);
            assertEquals(hour, DIAL.nearestHour(at[0], at[1]), "nearest " + hour);
            assertTrue(DIAL.onTrack(at[0], at[1]), "on the track at " + hour);
            double[] within = place(hour + 0.5);
            assertEquals(hour, DIAL.hourUnder(within[0], within[1]), "under, half past " + hour);
        }
        assertFalse(DIAL.onTrack(DIAL.middleX(), DIAL.middleY()), "the middle is off the track");
    }

    /** A press near an end's ring takes that end, the nearer of the two; elsewhere, and all day, none. */
    @Test
    void aPressNearAnEndsRingTakesIt() {
        double[] from = DIAL.at(18);
        double[] to = DIAL.at(6);
        assertEquals(Optional.of(DayDial.End.FROM), DIAL.endAt(NIGHT, from[0] + 3, from[1]));
        assertEquals(Optional.of(DayDial.End.TO), DIAL.endAt(NIGHT, to[0], to[1] - 3));
        double[] midnight = DIAL.at(0);
        assertEquals(Optional.empty(), DIAL.endAt(NIGHT, midnight[0], midnight[1]));
        assertEquals(Optional.empty(), DIAL.endAt(LitHours.ALL_DAY, from[0], from[1]));
        double[] eleven = DIAL.at(23);
        assertEquals(Optional.of(DayDial.End.TO), DIAL.endAt(new LitHours(22, 23), eleven[0], eleven[1]),
            "the nearer of two ends an hour apart");
    }

    /** An end moves to any hour but the other end's, so the two never meet and a whole day is only ever all day. */
    @Test
    void theEndsNeverMeet() {
        assertEquals(new LitHours(20, 6), DayDial.moved(NIGHT, DayDial.End.FROM, 20));
        assertEquals(new LitHours(18, 2), DayDial.moved(NIGHT, DayDial.End.TO, 2));
        assertEquals(NIGHT, DayDial.moved(NIGHT, DayDial.End.FROM, 6));
        assertEquals(NIGHT, DayDial.moved(NIGHT, DayDial.End.TO, 18));
        assertEquals(new LitHours(18, 23), DayDial.moved(NIGHT, DayDial.End.TO, -1), "round past midnight");
    }

    /** A drag pulls an end the shorter way round toward the hour under it, never past the other end. */
    @Test
    void aDragPullsAnEndTheShorterWayNeverPastTheOther() {
        assertEquals(new LitHours(18, 2), DayDial.pulled(NIGHT, DayDial.End.TO, 2));
        assertEquals(new LitHours(18, 10), DayDial.pulled(NIGHT, DayDial.End.TO, 10));
        assertEquals(new LitHours(18, 17), DayDial.pulled(NIGHT, DayDial.End.TO, 17), "stops short, not round past");
        assertEquals(new LitHours(18, 19), DayDial.pulled(new LitHours(18, 23), DayDial.End.TO, 18),
            "an hour short of the other end, pulled at it");
        assertEquals(new LitHours(5, 6), DayDial.pulled(NIGHT, DayDial.End.FROM, 5));
    }

    /** The arrows step an end an hour, or three, later or earlier, stopping an hour short of the other end. */
    @Test
    void anEndStepsAndStopsShortOfTheOther() {
        assertEquals(new LitHours(19, 6), DayDial.stepped(NIGHT, DayDial.End.FROM, 1));
        assertEquals(new LitHours(15, 6), DayDial.stepped(NIGHT, DayDial.End.FROM, -3));
        assertEquals(new LitHours(18, 9), DayDial.stepped(NIGHT, DayDial.End.TO, 3));
        assertEquals(new LitHours(18, 17), DayDial.stepped(new LitHours(18, 15), DayDial.End.TO, 3), "stops short");
        assertEquals(new LitHours(18, 19), DayDial.stepped(new LitHours(18, 20), DayDial.End.TO, -3), "both ways");
    }

    /**
     * The dial drawn: lit along its arc only within the hours lit, the track's day half warm and its night half blue
     * where unlit, every fill within its square, and a ring at each end but none all day.
     */
    @Test
    void theArcIsLitThroughTheHoursLitOnly() {
        List<Chrome.Fill> fills = DIAL.fills(NIGHT, null, null);
        Set<Integer> known = Set.of(Chrome.POOL, Chrome.POOL_DIM, Chrome.LIGHT, Chrome.SPARK, DayDial.TICK,
            DayDial.DAY, DayDial.NIGHT, Chrome.INK);
        for (Chrome.Fill fill : fills) {
            assertTrue(known.contains(fill.argb()), "a color of the dial's: " + Integer.toHexString(fill.argb()));
            assertTrue(fill.x0() >= DIAL.left() && fill.x1() <= DIAL.left() + DayDial.SIZE && fill.y0() >= DIAL.top()
                && fill.y1() <= DIAL.top() + DayDial.SIZE, "within the square: " + fill);
        }
        assertEquals(Chrome.LIGHT, colorAt(fills, place(21.5, DayDial.OUTER - 1)), "lit at 21:30");
        assertEquals(Chrome.LIGHT, colorAt(fills, place(3.5, DayDial.OUTER - 1)), "lit at 3:30");
        assertEquals(DayDial.DAY, colorAt(fills, place(10.5, DayDial.OUTER - 1)), "unlit by day at 10:30");
        List<Chrome.Fill> evening = DIAL.fills(new LitHours(18, 0), null, null);
        assertEquals(DayDial.NIGHT, colorAt(evening, place(1.5, DayDial.OUTER - 1)), "unlit by night at 1:30");
        assertEquals(Chrome.POOL, colorAt(fills, place(21.5, DayDial.OUTER + 0.5)), "the glow round the lit arc");
        assertEquals(Chrome.POOL_DIM, colorAt(fills, place(21.5, DayDial.OUTER + 1.5)), "fading at its edge");
        assertEquals(DayDial.TICK, colorAt(fills, place(9, DayDial.OUTER - 1)), "a tick at 9:00 on the unlit day");
        assertEquals(0, colorAt(fills, place(10.5, DayDial.OUTER + 1)), "none round the unlit");
        List<Chrome.Fill> held = DIAL.fills(NIGHT, DayDial.End.FROM, null);
        double[] ring = DIAL.at(18);
        ring[0] = Math.round(ring[0]) + 1;
        assertEquals(Chrome.SPARK, colorAt(fills, ring), "the end's ring in the spark");
        assertEquals(Chrome.SPARK, colorAt(held, ring), "held, too");
        ring[0] += 1;
        assertEquals(Chrome.INK, colorAt(fills, ring), "in an ink edge");
        double[] window = DIAL.at(18);
        window[0] = Math.round(window[0]) - 1;
        window[1] = Math.round(window[1]) - 1;
        assertTrue(colorAt(fills, window) != Chrome.SPARK, "a window onto the track in the ring");
        assertEquals(Chrome.SPARK, colorAt(held, window), "held, a solid square");
        List<Chrome.Fill> focused = DIAL.fills(NIGHT, null, DayDial.End.FROM);
        ring[0] += 1;
        assertTrue(colorAt(fills, ring) != Chrome.SPARK, "nothing in the spark outside an end's ink edge");
        assertEquals(Chrome.SPARK, colorAt(focused, ring), "focused, ringed outside it as a focused button is");
        assertTrue(colorAt(focused, window) != Chrome.SPARK, "and still hollow, as only one held is solid");
        assertEquals(0, DIAL.fills(LitHours.ALL_DAY, null, null).stream()
            .filter(fill -> fill.argb() == Chrome.INK).count(),
            "no rings all day");
    }

    /**
     * A bare press on the track all day lights an hour from it; on an arc, it moves the nearer end there, as a range
     * slider's, never onto the other end.
     */
    @Test
    void aBarePressBeginsAnHourOrMovesTheNearerEnd() {
        assertEquals(new LitHours(20, 21), DayDial.clicked(LitHours.ALL_DAY, 20));
        assertEquals(new LitHours(23, 0), DayDial.clicked(LitHours.ALL_DAY, 23), "round midnight");
        assertEquals(new LitHours(18, 3), DayDial.clicked(new LitHours(18, 8), 3), "in the arc, nearer the off end");
        assertEquals(new LitHours(16, 6), DayDial.clicked(NIGHT, 16), "outside it, nearer its on end");
        assertEquals(NIGHT, DayDial.clicked(NIGHT, 18), "on an end, nothing");
        assertEquals(new LitHours(19, 20), DayDial.clicked(new LitHours(18, 20), 19), "as near both, the on end");
    }

    /** No tick is cut short by an arc's end: a three hours' tick is drawn only where the track is unlit both sides. */
    @Test
    void noTickIsCutShortByAnArcsEnd() {
        double[] outside = place(18, DayDial.OUTER + 1);
        outside[1] -= 0.5;
        assertEquals(DayDial.TICK, colorAt(DIAL.fills(new LitHours(20, 2), null, null), outside),
            "dusk's tick, unlit round");
        assertTrue(colorAt(DIAL.fills(NIGHT, null, null), outside) != DayDial.TICK,
            "none where the arc begins at dusk");
        assertTrue(colorAt(DIAL.fills(new LitHours(6, 18), null, null), outside) != DayDial.TICK,
            "nor where it ends");
    }

    /** Midnight's tick, at the dial's foot, is two units wide about the middle, as the other quarters' are. */
    @Test
    void midnightsTickIsAsWideAsTheOtherQuarters() {
        List<Chrome.Fill> fills = DIAL.fills(new LitHours(9, 15), null, null);
        double[] foot = place(0, DayDial.OUTER + 1);
        for (double off : new double[] {-0.5, 0.5}) {
            assertEquals(DayDial.TICK, colorAt(fills, new double[] {foot[0] + off, foot[1]}), "a unit at " + off);
        }
        for (double off : new double[] {-1.5, 1.5}) {
            assertTrue(colorAt(fills, new double[] {foot[0] + off, foot[1]}) != DayDial.TICK, "none at " + off);
        }
    }

    /** A press dragged off its hour begins an hour's arc the way it went, round midnight too. */
    @Test
    void aDragBeginsItsArcTheWayItWent() {
        assertEquals(new LitHours(12, 13), DayDial.begun(12, DayDial.End.TO));
        assertEquals(new LitHours(11, 12), DayDial.begun(12, DayDial.End.FROM));
        assertEquals(new LitHours(23, 0), DayDial.begun(0, DayDial.End.FROM));
        assertEquals(new LitHours(23, 0), DayDial.begun(23, DayDial.End.TO));
    }

    /** An arc slid round keeps its length, both ends moving together round midnight; all day stays all day. */
    @Test
    void anArcSlidesWhole() {
        assertEquals(new LitHours(20, 8), DayDial.slid(NIGHT, 2));
        assertEquals(new LitHours(11, 23), DayDial.slid(NIGHT, -7), "earlier");
        assertEquals(new LitHours(1, 5), DayDial.slid(new LitHours(22, 2), 3), "over midnight");
        assertEquals(NIGHT, DayDial.slid(NIGHT, 24), "a whole day round");
        assertEquals(LitHours.ALL_DAY, DayDial.slid(LitHours.ALL_DAY, 4));
    }

    /** A short arc, its ends' grips meeting, is not taken by an end at its middle, so it slides from there. */
    @Test
    void aShortArcIsGrabbedAtItsMiddle() {
        LitHours hour = new LitHours(12, 13);
        double[] from = DIAL.at(12);
        double[] to = DIAL.at(13);
        double[] middle = place(12.5);
        assertTrue(Math.hypot(middle[0] - from[0], middle[1] - from[1]) < DayDial.GRIP, "within an end's grip");
        assertEquals(Optional.empty(), DIAL.endAt(hour, middle[0], middle[1]), "the middle slides");
        assertEquals(Optional.of(DayDial.End.FROM), DIAL.endAt(hour, from[0], from[1]));
        assertEquals(Optional.of(DayDial.End.TO), DIAL.endAt(hour, to[0], to[1]));
        double[] dusk = DIAL.at(18);
        assertEquals(Optional.of(DayDial.End.FROM), DIAL.endAt(NIGHT, dusk[0] + 3, dusk[1]), "a long arc's end");
    }

    /** How far a drag has gone round is the shorter way, over midnight too, later or earlier. */
    @Test
    void aDragGoesTheShorterWayRound() {
        assertEquals(1.0, DayDial.way(23.5, 0.5), 1e-9);
        assertEquals(-1.0, DayDial.way(0.5, 23.5), 1e-9);
        assertEquals(0.25, DayDial.way(10, 10.25), 1e-9);
        assertEquals(-5.5, DayDial.way(3, 21.5), 1e-9);
    }

    /** A preset's hours shown under the mouse are drawn as the arc is, but with no ends to drag. */
    @Test
    void aPreviewHasNoEndsToDrag() {
        List<Chrome.Fill> preview = DIAL.preview(NIGHT);
        assertTrue(DIAL.fills(NIGHT, null, null).containsAll(preview), "drawn as the arc");
        assertEquals(0, preview.stream().filter(fill -> fill.argb() == Chrome.INK).count(), "no rings");
        double[] ring = DIAL.at(18);
        ring[0] = Math.round(ring[0]) + 1;
        assertEquals(Chrome.SPARK, colorAt(DIAL.fills(NIGHT, null, null), ring), "the arc's on end has its ring");
        assertTrue(colorAt(preview, ring) != Chrome.SPARK, "the preview's none");
    }

    /** The time it is now stands as a dot between the track's glow and the marks, at its place round the dial. */
    @Test
    void theTimeNowIsADotJustOutsideTheTrack() {
        for (double hour : new double[] {0, 6, 12.5, 19.25}) {
            Chrome.Fill dot = DIAL.now(hour).get(0);
            double x = (dot.x0() + dot.x1()) / 2.0;
            double y = (dot.y0() + dot.y1()) / 2.0;
            double from = Math.hypot(x - DIAL.middleX(), y - DIAL.middleY());
            assertTrue(from > DayDial.OUTER + 2 && from < DayDial.OUTER + 6, hour + ": " + from + " from the middle");
            assertEquals(hour, DIAL.hourOf(x, y), 0.25, "at its hour");
        }
    }

    /** The marks stand outside the track, each on its quarter, within the square. */
    @Test
    void theMarksStandOutsideTheTrackOnTheirQuarters() {
        for (DayDial.Placed placed : DIAL.marks()) {
            double x = placed.x() + 4.5;
            double y = placed.y() + 4.5;
            assertTrue(Math.hypot(x - DIAL.middleX(), y - DIAL.middleY()) > DayDial.OUTER + 4.5, placed + " outside");
            assertTrue(DIAL.contains(placed.x(), placed.y()) && DIAL.contains(placed.x() + 8, placed.y() + 8),
                placed + " within the square");
        }
        assertEquals(DayDial.Mark.SUN, DIAL.marks().get(0).mark());
        assertTrue(DIAL.marks().get(0).y() < DIAL.middleY() && DIAL.marks().get(1).y() > DIAL.middleY());
        assertTrue(DIAL.marks().get(2).x() < DIAL.middleX() && DIAL.marks().get(3).x() > DIAL.middleX());
    }

    // A place on the screen at an hour, on the middle of the track or so far from the middle.
    private static double[] place(double hour) {
        return place(hour, DayDial.OUTER - DayDial.TRACK / 2.0);
    }

    private static double[] place(double hour, double radius) {
        double angle = DayDial.angle(hour);
        return new double[] {DIAL.middleX() + radius * Math.cos(angle), DIAL.middleY() - radius * Math.sin(angle)};
    }

    // The color the last fill covering a place paints it, or none.
    private static int colorAt(List<Chrome.Fill> fills, double[] at) {
        int x = (int) Math.floor(at[0]);
        int y = (int) Math.floor(at[1]);
        int color = 0;
        for (Chrome.Fill fill : fills) {
            if (x >= fill.x0() && x < fill.x1() && y >= fill.y0() && y < fill.y1()) {
                color = fill.argb();
            }
        }
        return color;
    }
}
