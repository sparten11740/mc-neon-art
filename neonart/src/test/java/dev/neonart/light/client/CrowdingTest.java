package dev.neonart.light.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.light.client.Crowding.Drawn;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Which signs' halos go over the light, frame by frame: the nearest first, each whole or not at all, a farther one
 * still written where a nearer one found no room; a crowded sign kept in the pass for the dwell, then back only with
 * room to spare, holding that room; a sign with nothing to write never crowded; and a room changing each frame moving
 * a sign at the edge no faster than the dwell.
 */
class CrowdingTest {
    private final Crowding<String> crowding = new Crowding<>();
    private List<String> written = new ArrayList<>();
    private Set<String> crowded = Set.of();
    private int used;

    /** Plays a frame with a batch of room for so many quads. */
    private void frame(int room, List<Drawn<String>> drawn) {
        written = new ArrayList<>();
        used = 0;
        crowded = crowding.next(drawn, quads -> used + quads <= room, sign -> write(sign, drawn));
    }

    private void write(String sign, List<Drawn<String>> drawn) {
        written.add(sign);
        used += drawn.stream().filter(one -> one.sign().equals(sign)).findFirst().orElseThrow().quads();
    }

    @Test
    void theNearestAreWrittenWholeAndAFartherSmallerOneStillFits() {
        frame(100, List.of(new Drawn<>("near", 60), new Drawn<>("big", 50), new Drawn<>("small", 30)));
        assertEquals(List.of("near", "small"), written, "the big one does not fit whole, the small one does");
        assertEquals(Set.of("big"), crowded, "the big one draws its glow in the pass next frame");
        assertFalse(crowding.leftOut("big"));
        assertEquals(90, used);
    }

    @Test
    void aCrowdedSignStaysInThePassForTheDwellThenGoesBack() {
        List<Drawn<String>> sign = List.of(new Drawn<>("sign", 20));
        frame(10, sign);
        for (int frame = 1; frame < Crowding.DWELL; frame++) {
            frame(100, sign);
            assertEquals(Set.of("sign"), crowded, "still in the pass, frame " + frame);
        }
        frame(100, sign);
        assertEquals(Set.of(), crowded, "back over the light once the dwell is over");
        assertEquals(List.of(), written, "its glow drawn in the pass this frame still");
        frame(100, sign);
        assertEquals(List.of("sign"), written);
    }

    @Test
    void aCrowdedSignGoesBackOnlyWithAQuarterMoreRoom() {
        List<Drawn<String>> sign = List.of(new Drawn<>("sign", 40));
        frame(10, sign);
        for (int frame = 1; frame < Crowding.DWELL; frame++) {
            frame(100, sign);
        }
        frame(49, sign);
        assertEquals(Set.of("sign"), crowded, "40 quads fit, but not 50");
        frame(50, sign);
        assertEquals(Set.of(), crowded);
    }

    /** A crowded sign out of view for a frame, as at the edge of the screen, keeps its dwell. */
    @Test
    void aCrowdedSignOutOfViewKeepsItsDwell() {
        List<Drawn<String>> sign = List.of(new Drawn<>("sign", 20));
        frame(10, sign);
        frame(100, List.of());
        frame(100, sign);
        assertEquals(Set.of("sign"), crowded, "still in the pass");
        for (int frame = 3; frame < Crowding.DWELL; frame++) {
            frame(100, List.of());
        }
        frame(100, sign);
        assertEquals(Set.of(), crowded, "back once the dwell is over, out of view or not");
    }

    /** A sign going back over the light holds its room, so a farther one waits. */
    @Test
    void aSignGoingBackHoldsItsRoom() {
        List<Drawn<String>> both = List.of(new Drawn<>("back", 70), new Drawn<>("farther", 40));
        frame(10, List.of(both.get(0)));
        for (int frame = 1; frame < Crowding.DWELL; frame++) {
            frame(100, List.of(both.get(0)));
        }
        frame(100, both);
        assertEquals(List.of(), written, "its glow is in the pass still; the farther one finds no room");
        assertEquals(Set.of("farther"), crowded);
    }

    /** Even in a batch another mod filled first, where nothing fits, a sign with nothing to write keeps its place. */
    @Test
    void aSignWithNothingToWriteIsNeverCrowded() {
        List<Drawn<String>> drawn = List.of(new Drawn<>("near", 5), new Drawn<>("shown", 0));
        crowded = crowding.next(drawn, quads -> false, sign -> write(sign, drawn));
        assertEquals(Set.of("near"), crowded);
        assertEquals(List.of("shown"), written, "nothing to write, so nothing to find room for");
        assertTrue(crowding.leftOut("shown"));
    }

    @Test
    void aRoomChangingEachFrameMovesASignNoFasterThanTheDwell() {
        List<Drawn<String>> sign = List.of(new Drawn<>("sign", 20));
        int moves = 0;
        boolean leftOut = true;
        for (int frame = 0; frame < 200; frame++) {
            frame(frame % 2 == 0 ? 10 : 100, sign);
            moves += crowding.leftOut("sign") != leftOut ? 1 : 0;
            leftOut = crowding.leftOut("sign");
        }
        assertTrue(moves <= 2 * 200 / Crowding.DWELL, moves + " moves in 200 frames");
    }
}
