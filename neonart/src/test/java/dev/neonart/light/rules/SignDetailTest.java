package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;

/** A sign's detail follows the cap: it merges when capped, probes back up after a quiet hold, and backs off. */
class SignDetailTest {
    private static final int FIRST_HOLD = 40;

    /**
     * A stand-in light group: which keys are past the cap, which in sight, how much each is shown, and the lights set
     * last.
     */
    private static final class StandIn implements SignDetail.Group<String> {
        private IntPredicate capped = key -> false;
        private IntPredicate inSight = key -> true;
        private final Map<Integer, Float> shown = new HashMap<>();
        private Map<Integer, String> set = Map.of();

        @Override
        public boolean pastCap(int key) {
            return capped.test(key);
        }

        @Override
        public boolean inSight(int key) {
            return inSight.test(key);
        }

        @Override
        public float shown(int key) {
            return shown.getOrDefault(key, capped.test(key) ? 0F : 1F);
        }

        @Override
        public void set(Map<Integer, String> lights) {
            set = Map.copyOf(lights);
        }
    }

    /** Two checks in a row with lights past the cap merge in one jump, each pair keeping the key shown more. */
    @Test
    void twoCappedChecksMergeInOneJump() {
        StandIn group = new StandIn();
        SignDetail<String> sign = sign(group);
        group.capped = key -> Set.of(1, 2, 5, 6).contains(key);
        sign.check(0, true);
        assertEquals(8, sign.stretches(), "one capped check changes nothing");
        sign.check(10, true);
        assertArrayEquals(new int[] {0, 3, 4, 7}, sign.keys(), "as many lights as were drawn, the shown ones kept");
        sign.tick();
        assertEquals(Map.of(0, "4/0", 3, "4/1", 4, "4/2", 7, "4/3"), group.set);
    }

    /**
     * A sign of four lights at every other stretch of eight, as a single block's are laid out, merges in one jump to
     * as many as were drawn, its empty stretches counting for none.
     */
    @Test
    void emptyStretchesCountForNoneInTheJump() {
        StandIn group = new StandIn();
        SignDetail<String> sign = new SignDetail<>(group, (stretches, stretch) -> stretches == SignDetail.MOST
            && stretch % 2 == 1 ? null : stretches + "/" + stretch, FIRST_HOLD);
        group.capped = key -> key % 2 == 0;
        sign.check(0, true);
        sign.check(10, true);
        assertEquals(1, sign.stretches(), "all four past the cap: one light, at once");
        StandIn halfGroup = new StandIn();
        SignDetail<String> half = new SignDetail<>(halfGroup, (stretches, stretch) -> stretches == SignDetail.MOST
            && stretch % 2 == 1 ? null : stretches + "/" + stretch, FIRST_HOLD);
        halfGroup.capped = key -> key == 0 || key == 2;
        half.check(0, true);
        half.check(10, true);
        assertEquals(2, half.stretches(), "two of four drawn: two lights");
        StandIn oddGroup = new StandIn();
        SignDetail<String> odd = new SignDetail<>(oddGroup, (stretches, stretch) -> stretches == SignDetail.MOST
            && stretch % 2 == 1 ? null : stretches + "/" + stretch, FIRST_HOLD);
        oddGroup.capped = key -> key % 2 == 1 || key == 0;
        odd.check(0, true);
        odd.check(10, true);
        assertEquals(2, odd.stretches(), "an empty stretch's key past the cap counts for none: three of four drawn");
    }

    /** A capped check between quiet ones counts for nothing: two in a row merge. */
    @Test
    void aCappedCheckAloneChangesNothing() {
        StandIn group = new StandIn();
        SignDetail<String> sign = sign(group);
        for (long now = 0; now <= 100; now += 10) {
            boolean capped = now % 20 == 0;
            group.capped = key -> capped;
            sign.check(now, true);
        }
        assertEquals(8, sign.stretches());
    }

    /** After a change, checks count again only 30 ticks on. */
    @Test
    void changesComeThirtyTicksApart() {
        StandIn group = new StandIn();
        SignDetail<String> sign = sign(group);
        group.capped = key -> key != 0 && key != 4;
        sign.check(0, true);
        sign.check(10, true);
        assertArrayEquals(new int[] {0, 4}, sign.keys(), "two drawn, two lights");
        group.capped = key -> key == 4;
        sign.check(20, true);
        sign.check(30, true);
        sign.check(40, true);
        assertEquals(2, sign.stretches(), "within 30 ticks of the change, and one check since");
        sign.check(50, true);
        assertArrayEquals(new int[] {0}, sign.keys());
    }

    /** A quiet hold after the last capped check probes back up by halves, each half keeping its key. */
    @Test
    void aQuietHoldProbesBackUp() {
        StandIn group = new StandIn();
        SignDetail<String> sign = mergedToFour(group);
        group.capped = key -> false;
        sign.check(40, true);
        assertEquals(4, sign.stretches(), "30 ticks quiet, less than the hold");
        sign.check(50, true);
        assertArrayEquals(new int[] {0, 8, 3, 9, 4, 10, 7, 11}, sign.keys());
        sign.check(80, true);
        assertEquals(8, sign.stretches(), "a probe that wins stays");
        assertEquals(FIRST_HOLD, sign.hold(), "and halves its hold, to no less than the first");
    }

    /** A probe that loses merges back, the keys shown kept, and doubles the hold before the next. */
    @Test
    void aProbeThatLosesBacksOff() {
        StandIn group = new StandIn();
        SignDetail<String> sign = mergedToFour(group);
        group.capped = key -> false;
        sign.check(50, true);
        group.capped = key -> key >= SignDetail.MOST;
        sign.check(80, true);
        assertArrayEquals(new int[] {0, 3, 4, 7}, sign.keys());
        assertEquals(2 * FIRST_HOLD, sign.hold());
        group.capped = key -> false;
        sign.check(150, true);
        assertEquals(4, sign.stretches(), "70 ticks quiet, less than the doubled hold");
        sign.check(160, true);
        assertEquals(8, sign.stretches());
    }

    /** Probe after probe lost, the hold doubles to 640 and no further. */
    @Test
    void theHoldGrowsTo640AtMost() {
        StandIn group = new StandIn();
        SignDetail<String> sign = mergedToFour(group);
        group.capped = key -> key >= SignDetail.MOST;
        int most = 0;
        for (long now = 20; now <= 20_000; now += 10) {
            sign.check(now, true);
            most = Math.max(most, sign.hold());
        }
        assertEquals(640, most);
        assertEquals(640, sign.hold());
    }

    /** A far sign never probes while a nearer one has a light past the cap. */
    @Test
    void aSignNeverProbesWhileANearerOneIsCapped() {
        StandIn nearGroup = new StandIn();
        StandIn farGroup = new StandIn();
        SignDetail<String> near = sign(nearGroup);
        SignDetail<String> far = mergedToFour(farGroup);
        nearGroup.capped = key -> true;
        farGroup.capped = key -> false;
        for (long now = 20; now <= 1000; now += 10) {
            SignDetail.checkAll(List.of(near, far), now);
        }
        assertEquals(1, near.stretches(), "the near sign down to one light");
        assertEquals(4, far.stretches(), "the far one never probed");
        nearGroup.capped = key -> false;
        for (long now = 1010; now <= 1100; now += 10) {
            SignDetail.checkAll(List.of(near, far), now);
        }
        assertTrue(far.stretches() > 4, "it probes once nothing nearer is capped");
    }

    /**
     * A sign none of whose lights is in sight is let be: its lights past the cap merge nothing, it never probes, and it
     * keeps no farther sign from probing.
     */
    @Test
    void aSignOutOfSightIsLetBe() {
        StandIn nearGroup = new StandIn();
        StandIn farGroup = new StandIn();
        SignDetail<String> near = sign(nearGroup);
        SignDetail<String> far = mergedToFour(farGroup);
        nearGroup.capped = key -> true;
        nearGroup.inSight = key -> false;
        farGroup.inSight = key -> false;
        for (long now = 20; now <= 1000; now += 10) {
            SignDetail.checkAll(List.of(near, far), now);
        }
        assertEquals(8, near.stretches(), "capped out of sight, never merged");
        assertEquals(4, far.stretches(), "out of sight, never probed");
        farGroup.inSight = key -> true;
        for (long now = 1010; now <= 1100; now += 10) {
            SignDetail.checkAll(List.of(near, far), now);
        }
        assertTrue(far.stretches() > 4, "in sight, it probes, the capped sign out of sight keeping it from nothing");
    }

    /**
     * Back in sight, a sign's first check gives no verdict, as Luminel ranks its lights afresh: a capped check before
     * it left sight and one just back make no two in a row, and a probe it left sight in is not decided by it.
     */
    @Test
    void backInSightTheFirstCheckDecidesNothing() {
        StandIn group = new StandIn();
        SignDetail<String> sign = sign(group);
        group.capped = key -> key == 0;
        sign.check(20, true);
        group.inSight = key -> false;
        sign.check(30, true);
        group.inSight = key -> true;
        sign.check(40, true);
        assertEquals(8, sign.stretches(), "no two capped checks in a row");
        sign.check(50, true);
        sign.check(60, true);
        assertEquals(4, sign.stretches(), "two in a row once back in sight");
        int hold = sign.hold();
        group.capped = key -> false;
        sign.check(100, true);
        assertEquals(8, sign.stretches(), "probing");
        group.inSight = key -> false;
        sign.check(110, true);
        sign.check(120, true);
        group.inSight = key -> true;
        group.capped = key -> true;
        sign.check(130, true);
        assertEquals(8, sign.stretches(), "the probe, settled, not lost on the first check back");
        group.capped = key -> false;
        sign.check(140, true);
        assertEquals(8, sign.stretches(), "won once read again");
        assertEquals(hold, sign.hold(), "won, the hold not doubled");
    }

    /** Lights past the cap but out of sight count for nothing, though the sign's others are in sight. */
    @Test
    void lightsOutOfSightCountForNothing() {
        StandIn group = new StandIn();
        SignDetail<String> sign = sign(group);
        group.capped = key -> key % 2 == 0;
        group.inSight = key -> key % 2 == 1;
        for (long now = 20; now <= 200; now += 10) {
            sign.check(now, true);
            assertEquals(8, sign.stretches(), "never merged, at " + now);
        }
    }

    /**
     * Under a low cap a sign starts at four lights, keyed apart, and holds there for its first hold from the tick it
     * was made, however long the client has run, before a quiet hold probes it up to eight.
     */
    @Test
    void aSignStartsAtFourWhereTheCapIsLow() {
        StandIn group = new StandIn();
        long made = 10_000;
        SignDetail<String> sign = new SignDetail<>(group, (stretches, stretch) -> stretches + "/" + stretch,
            FIRST_HOLD, 4, made);
        sign.tick();
        assertEquals(Map.of(0, "4/0", 1, "4/1", 2, "4/2", 3, "4/3"), group.set);
        sign.check(made + 10, true);
        sign.check(made + FIRST_HOLD - 10, true);
        assertEquals(4, sign.stretches(), "held for its first hold");
        sign.check(made + FIRST_HOLD, true);
        assertArrayEquals(new int[] {0, 8, 1, 9, 2, 10, 3, 11}, sign.keys(), "each half under a key of its own");
    }

    /** A sign's lights are 8, 4, 2 or 1: any other count is refused. */
    @Test
    void onlyHalvingsOfEightAreTaken() {
        StandIn group = new StandIn();
        for (int stretches : new int[] {0, 3, 16}) {
            assertThrows(IllegalArgumentException.class, () -> new SignDetail<>(group, (each, stretch) -> "lit",
                FIRST_HOLD, stretches, 0), stretches + " lights");
        }
    }

    /** A sign given its first hold back probes after that hold, however long its hold had grown. */
    @Test
    void aHoldGivenBackIsTheFirst() {
        StandIn group = new StandIn();
        SignDetail<String> sign = mergedToFour(group);
        group.capped = key -> false;
        sign.check(50, true);
        group.capped = key -> key >= SignDetail.MOST;
        sign.check(80, true);
        assertEquals(2 * FIRST_HOLD, sign.hold(), "a lost probe doubled it");
        sign.holdAnew();
        group.capped = key -> false;
        sign.check(120, true);
        assertEquals(8, sign.stretches(), "probed after the first hold, 40 ticks");
    }

    /** A stretch without a tube casts no light. */
    @Test
    void anEmptyStretchCastsNoLight() {
        StandIn group = new StandIn();
        SignDetail<String> sign = new SignDetail<>(group, (stretches, stretch) -> stretch < 3 ? "lit" : null,
            FIRST_HOLD);
        sign.tick();
        assertEquals(Set.of(0, 1, 2), group.set.keySet());
    }

    // A sign whose lights are named for their stretch, of so many: "4/1" for the second of four.
    private static SignDetail<String> sign(StandIn group) {
        return new SignDetail<>(group, (stretches, stretch) -> stretches + "/" + stretch, FIRST_HOLD);
    }

    // A sign merged to four lights at tick 10, keys 0, 3, 4 and 7, past the cap there and then.
    private static SignDetail<String> mergedToFour(StandIn group) {
        SignDetail<String> sign = sign(group);
        group.capped = key -> Set.of(1, 2, 5, 6).contains(key);
        sign.check(0, true);
        sign.check(10, true);
        assertArrayEquals(new int[] {0, 3, 4, 7}, sign.keys());
        return sign;
    }
}
