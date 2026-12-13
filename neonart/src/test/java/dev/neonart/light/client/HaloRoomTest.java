package dev.neonart.light.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.neonart.light.client.HaloRoom.Drawn;
import dev.neonart.light.client.HaloRoom.Planned;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Which signs' halos go over the light, and which of those keep part of them: every sign's owed quads first, then the
 * kept ones in the room left, the nearest first, at most KEPT_QUADS a frame; a sign whose kept quads find no room
 * gives its halo way whole, never crowded into the pass for it; and a sign moves between keeping and giving way no
 * faster than the dwell.
 */
class HaloRoomTest {
    private final HaloRoom<String> room = new HaloRoom<>();

    /** Plays a frame with a batch of room for so many quads. */
    private Planned<String> frame(int quads, List<Drawn<String>> drawn) {
        return room.next(drawn, asked -> asked <= quads);
    }

    @Test
    void aNearSignsKeptQuadsNeverTakeAFartherOnesOwedRoom() {
        Planned<String> plan = frame(100, List.of(new Drawn<>("near", 10, 60), new Drawn<>("far", 50, 5)));
        assertEquals(List.of("near", "far"), plan.over(), "both owed halos fit, 60 quads");
        assertEquals(Set.of("far"), plan.keeping(), "the near one's 60 kept quads don't fit in the 40 left; 5 do");
        assertEquals(0, plan.crowded());
        assertEquals(Set.of("near"), plan.unkept(), "the near one gives way whole");
    }

    @Test
    void keptQuadsTakeAtMostTheirShareOfAFrame() {
        int half = HaloRoom.KEPT_QUADS / 2 + 1;
        Planned<String> plan = frame(100_000, List.of(new Drawn<>("a", 0, half), new Drawn<>("b", 0, half)));
        assertEquals(Set.of("a"), plan.keeping(), "past " + HaloRoom.KEPT_QUADS + " kept quads, however much room");
        assertEquals(Set.of("b"), plan.unkept());
    }

    @Test
    void aSignCrowdedIntoThePassKeepsNothing() {
        Planned<String> plan = frame(100, List.of(new Drawn<>("big", 200, 1)));
        assertEquals(List.of(), plan.over());
        assertEquals(Set.of(), plan.keeping());
        assertEquals(1, plan.crowded());
        assertFalse(room.leftOut("big"), "its glow drawn in the pass from the next frame");
    }

    /** A sign that takes no more to keep part of its halo, its lights fading in, keeps it in a full batch too. */
    @Test
    void aSignWithNothingMoreToKeepKeepsInAFullBatch() {
        Planned<String> plan = frame(5, List.of(new Drawn<>("fading", 5, 0)));
        assertEquals(Set.of("fading"), plan.keeping());
        assertEquals(Set.of(), plan.unkept());
    }

    @Test
    void aSignGivesWayForTheDwellThenKeepsOnlyWithAQuarterMoreRoom() {
        List<Drawn<String>> sign = List.of(new Drawn<>("sign", 0, 40));
        assertEquals(Set.of(), frame(10, sign).keeping(), "no room to keep");
        for (int frame = 1; frame < Crowding.DWELL; frame++) {
            assertEquals(Set.of(), frame(100, sign).keeping(), "giving way still, frame " + frame);
        }
        assertEquals(Set.of("sign"), frame(49, sign).unkept(), "40 quads fit, but not 50");
        assertEquals(Set.of(), frame(50, sign).keeping(), "its room held this frame");
        assertEquals(Set.of("sign"), frame(50, sign).keeping());
    }
}
