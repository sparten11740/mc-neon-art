package dev.neonart.design.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** A design's limits, held as it is made, and its resizing. */
class DesignTest {
    private static final int PINK = 0xFF2D95;

    private static Tube line(int x1, int y1, int x2, int y2) {
        return Tube.open(PINK, List.of(Point.sharp(x1, y1), Point.sharp(x2, y2)));
    }

    /** So many points zigzagging between two places, none in a row in the same place. */
    static List<Point> zigzag(int count) {
        return IntStream.range(0, count).mapToObj(i -> Point.smooth(1 + i % 2, 1)).toList();
    }

    @Test
    void everySizeUpToEightAcrossSixUpAndTwentyFourBlocks() {
        assertTrue(Limits.sizeFits(1, 1));
        assertTrue(Limits.sizeFits(2, 1));
        assertTrue(Limits.sizeFits(1, 4));
        assertTrue(Limits.sizeFits(6, 4));
        assertTrue(Limits.sizeFits(8, 3));
        assertTrue(Limits.sizeFits(4, 6));
        assertFalse(Limits.sizeFits(0, 1));
        assertFalse(Limits.sizeFits(9, 1));
        assertFalse(Limits.sizeFits(1, 7));
        assertFalse(Limits.sizeFits(5, 5), "25 blocks");
        assertFalse(Limits.sizeFits(8, 4), "32 blocks");
    }

    @Test
    void aSizePastTheLimitsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> Design.blank(9, 1));
        assertThrows(IllegalArgumentException.class, () -> Design.blank(5, 5));
        assertThrows(IllegalArgumentException.class, () -> Design.blank(0, 2));
    }

    @Test
    void pointsLieOnTheGridEdgesIncluded() {
        Design design = Design.blank(2, 1).withTube(line(0, 0, 32, 16));
        assertEquals(32, design.pixelsAcross());
        assertEquals(16, design.pixelsUp());
        assertThrows(IllegalArgumentException.class, () -> Design.blank(2, 1).withTube(line(0, 0, 33, 16)));
        assertThrows(IllegalArgumentException.class, () -> Design.blank(2, 1).withTube(line(0, 0, 32, 17)));
        assertThrows(IllegalArgumentException.class, () -> Point.sharp(-1, 0));
    }

    @Test
    void aTubeHasTwoToAHundredAndTwentyEightPointsAndALoopAtLeastThree() {
        List<Point> two = List.of(Point.sharp(0, 0), Point.sharp(4, 4));
        Tube.open(PINK, two);
        assertThrows(IllegalArgumentException.class, () -> Tube.loop(PINK, two));
        assertThrows(IllegalArgumentException.class, () -> Tube.open(PINK, List.of(Point.sharp(0, 0))));
        Tube.open(PINK, zigzag(Limits.MAX_TUBE_POINTS));
        assertThrows(IllegalArgumentException.class, () -> Tube.open(PINK, zigzag(Limits.MAX_TUBE_POINTS + 1)));
    }

    @Test
    void noTwoPointsInARowLieInTheSamePlaceLastAndFirstIncludedWhenClosed() {
        assertThrows(IllegalArgumentException.class,
            () -> Tube.open(PINK, List.of(Point.sharp(0, 0), Point.smooth(0, 0), Point.sharp(4, 4))));
        assertThrows(IllegalArgumentException.class,
            () -> Tube.loop(PINK, List.of(Point.sharp(0, 0), Point.sharp(4, 0), Point.sharp(4, 4), Point.sharp(0, 0))));
        Tube.open(PINK, List.of(Point.sharp(0, 0), Point.sharp(4, 0), Point.sharp(0, 0)));
        Tube.loop(PINK, List.of(Point.sharp(0, 0), Point.sharp(4, 0), Point.sharp(4, 4)));
    }

    @Test
    void repeatsAreDroppedForAnEditor() {
        List<Point> dragged = List.of(Point.sharp(0, 0), Point.smooth(0, 0), Point.sharp(4, 0), Point.sharp(4, 0),
            Point.sharp(4, 4), Point.sharp(0, 0));
        assertEquals(List.of(Point.sharp(0, 0), Point.sharp(4, 0), Point.sharp(4, 4), Point.sharp(0, 0)),
            Tube.withoutRepeats(dragged, false));
        assertEquals(List.of(Point.sharp(0, 0), Point.sharp(4, 0), Point.sharp(4, 4)),
            Tube.withoutRepeats(dragged, true));
        Tube.loop(PINK, Tube.withoutRepeats(dragged, true));
    }

    @Test
    void aColorIsTwentyFourBitRgb() {
        Tube.open(0xFFFFFF, List.of(Point.sharp(0, 0), Point.sharp(1, 1)));
        assertThrows(IllegalArgumentException.class,
            () -> Tube.open(0x1000000, List.of(Point.sharp(0, 0), Point.sharp(1, 1))));
        assertThrows(IllegalArgumentException.class,
            () -> Tube.open(-1, List.of(Point.sharp(0, 0), Point.sharp(1, 1))));
    }

    @Test
    void aDelayIsATwelfthOfACycleFromNoneToElevenAndATimingHasASpeed() {
        assertEquals(11, new Timing(Timing.STEPS - 1, Speed.FAST).delay());
        assertThrows(IllegalArgumentException.class, () -> new Timing(Timing.STEPS, Speed.NORMAL));
        assertThrows(IllegalArgumentException.class, () -> new Timing(-1, Speed.NORMAL));
        assertThrows(IllegalArgumentException.class, () -> new Timing(0, null));
        assertThrows(IllegalArgumentException.class,
            () -> new Tube(List.of(Point.sharp(0, 0), Point.sharp(1, 1)), false, PINK, Thickness.REGULAR, Effect.BLINK,
                null));
    }

    /** Every edit of a tube but its timing's own keeps its timing. */
    @Test
    void aTubeKeepsItsTimingThroughEveryOtherEdit() {
        Timing timing = new Timing(5, Speed.SLOW);
        Tube timed = line(0, 0, 4, 4).withEffect(Effect.BLINK).withTiming(timing);
        assertEquals(timing, timed.timing());
        assertEquals(timing, timed.withPoints(List.of(Point.sharp(1, 1), Point.sharp(3, 1))).timing());
        assertEquals(timing, timed.withColor(0x40E0FF).timing());
        assertEquals(timing, timed.withThickness(Thickness.BOLD).timing());
        assertEquals(timing, timed.withEffect(Effect.PULSE).timing());
        assertEquals(Timing.NONE, line(0, 0, 4, 4).timing(), "a new tube has none");
        assertEquals(new Timing(5, Speed.FAST), timed.withTiming(timing.withSpeed(Speed.FAST)).timing());
    }

    @Test
    void atMostSixtyFourTubesAndAThousandAndTwentyFourPoints() {
        List<Tube> most = IntStream.range(0, Limits.MAX_TUBES).mapToObj(i -> line(0, 0, 4, 4)).toList();
        Design full = Design.blank(1, 1).withTubes(most);
        assertFalse(full.hasRoomFor(line(0, 0, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> full.withTube(line(0, 0, 1, 1)));

        Tube long128 = Tube.open(PINK, zigzag(Limits.MAX_TUBE_POINTS));
        List<Tube> eight = Collections.nCopies(Limits.MAX_POINTS / Limits.MAX_TUBE_POINTS, long128);
        Design atPoints = Design.blank(1, 1).withTubes(eight);
        assertEquals(Limits.MAX_POINTS, atPoints.pointCount());
        assertFalse(atPoints.hasRoomFor(line(0, 0, 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> atPoints.withTube(line(0, 0, 1, 1)));
    }

    @Test
    void resizingKeepsTheTubesThatStillFitAndDropsTheRest() {
        Tube left = line(0, 0, 16, 16);
        Tube right = line(16, 0, 32, 16);
        Tube top = line(0, 20, 8, 32);
        Design design = Design.blank(2, 2).withTubes(List.of(left, right, top)).withBacking(Backing.BOARD);
        Design smaller = design.resized(1, 1);
        assertEquals(List.of(left), smaller.tubes());
        assertEquals(Backing.BOARD, smaller.backing());
        assertEquals(design.tubes(), design.resized(3, 2).tubes());
    }

    @Test
    void aDesignsListsCannotBeChangedFromOutside() {
        List<Tube> tubes = new java.util.ArrayList<>(List.of(line(0, 0, 1, 1)));
        Design design = Design.blank(1, 1).withTubes(tubes);
        tubes.clear();
        assertEquals(1, design.tubes().size());
        assertThrows(UnsupportedOperationException.class, () -> design.tubes().clear());
    }
}
