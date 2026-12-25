package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;

/** A sign's detail: it fades from one level's lights to another's, and to more only in sight. */
class SignDetailTest {
    /** A stand-in light group: which keys are in sight, and the lights set last. */
    private static final class StandIn implements SignDetail.Group<String> {
        private IntPredicate inSight = key -> true;
        private Map<Integer, String> set = Map.of();

        @Override
        public boolean inSight(int key) {
            return inSight.test(key);
        }

        @Override
        public void set(Map<Integer, String> lights) {
            set = Map.copyOf(lights);
        }
    }

    // The part of each light set, after its name.
    private static final SignDetail.Tubes<String> PARTED = new SignDetail.Tubes<>() {
        @Override
        public String fitted(int stretches, int stretch) {
            return stretches + "/" + stretch + " 1";
        }

        @Override
        public String part(String light, float part) {
            return light.split(" ")[0] + " " + part;
        }
    };

    /** Turning, a sign casts both levels, their parts adding up to one, the one before ever less of it. */
    @Test
    void aSignFadesFromOneLevelToTheOther() {
        StandIn group = new StandIn();
        SignDetail<String> sign = new SignDetail<>(group, PARTED, 8, 0);
        sign.turnTo(1, 30);
        float before = 1;
        for (int tick = 1; tick < 24; tick++) {
            sign.tick();
            assertEquals(9, group.set.size(), "both levels, at " + tick);
            float out = partOf(group, 0);
            assertTrue(out < before, "ever less of the one before");
            assertEquals(1, out + partOf(group, 8), 0, "adding up to one, so a halo gone stays gone");
            assertEquals(List.of(1, 8), sign.levels().stream().map(level -> level.keys().length).toList());
            assertEquals(out, sign.levels().get(1).part(), 1e-6, "as told of the level");
            before = out;
        }
        sign.tick();
        assertEquals(Map.of(8, "1/0 1"), group.set, "the one before gone, the other whole");
    }

    /** A sign turns in one step, every time under new keys, 30 ticks after it was made or last turned. */
    @Test
    void changesComeThirtyTicksApart() {
        SignDetail<String> sign = new SignDetail<>(new StandIn(), PARTED, 8, 100);
        sign.turnTo(2, 120);
        assertEquals(8, sign.stretches(), "made 20 ticks ago");
        sign.turnTo(2, 130);
        assertArrayEquals(new int[] {8, 9}, sign.keys(), "two at once, not by way of four");
        sign.turnTo(8, 150);
        assertEquals(2, sign.stretches(), "turned 20 ticks ago");
        sign.turnTo(8, 160);
        assertArrayEquals(new int[] {10, 11, 12, 13, 14, 15, 16, 17}, sign.keys());
    }

    /**
     * Out of sight a sign turns only to fewer lights, so the camera turning to a street brings no more lights into view
     * than fit.
     */
    @Test
    void aSignOutOfSightTurnsOnlyToFewer() {
        StandIn group = new StandIn();
        SignDetail<String> sign = new SignDetail<>(group, PARTED, 4, 0);
        group.inSight = key -> false;
        sign.look();
        sign.turnTo(8, 30);
        assertEquals(4, sign.stretches(), "no more, unseen");
        sign.turnTo(2, 30);
        assertEquals(2, sign.stretches(), "but fewer");
        group.inSight = key -> true;
        sign.look();
        sign.turnTo(8, 60);
        assertEquals(8, sign.stretches(), "and more once seen");
    }

    /** A sign is in sight where any light it is cut into is, an empty stretch's never. */
    @Test
    void aSignIsInSightByAnyOfItsLights() {
        StandIn group = new StandIn();
        SignDetail<String> sign = new SignDetail<>(group, (stretches, stretch) -> stretch < 6 ? "lit" : null, 8, 0);
        group.inSight = key -> key == 5;
        assertTrue(sign.look());
        group.inSight = key -> key == 6;
        assertFalse(sign.look());
    }

    /** A sign's lights are 8, 4, 2 or 1: any other count is refused. */
    @Test
    void onlyHalvingsOfEightAreTaken() {
        for (int stretches : new int[] {0, 3, 16}) {
            assertThrows(IllegalArgumentException.class, () -> new SignDetail<>(new StandIn(), PARTED, stretches, 0),
                stretches + " lights");
        }
    }

    /** A stretch without a tube casts no light. */
    @Test
    void anEmptyStretchCastsNoLight() {
        StandIn group = new StandIn();
        new SignDetail<>(group, (stretches, stretch) -> stretch < 3 ? "lit" : null, 8, 0).tick();
        assertEquals(Set.of(0, 1, 2), group.set.keySet());
    }

    // The part of its light a light set last by a key stands for, 1 for all.
    private static float partOf(StandIn group, int key) {
        return Float.parseFloat(group.set.get(key).split(" ")[1]);
    }
}
