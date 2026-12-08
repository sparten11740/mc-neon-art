package dev.neonart.light.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.light.client.SignHalos.Wanted;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;

/**
 * Which signs' halos are written over the light in a frame: the nearest first, each whole or not at all, a farther one
 * still written where a nearer one found no room, and a crowded sign that fits again held room for, to go back over the
 * light next frame.
 */
class SignHalosTest {
    /** A batch with room for so many quads, filled by what is written to it. */
    private static final class Room implements IntPredicate {
        private final int most;
        private int written;

        Room(int most) {
            this.most = most;
        }

        @Override
        public boolean test(int quads) {
            return written + quads <= most;
        }

        // A sign's halo written: kept among those written, its quads taking their room.
        void write(String sign, List<Wanted<String>> wanted, List<String> signs) {
            signs.add(sign);
            written += wanted.stream().filter(one -> one.sign().equals(sign)).findFirst().orElseThrow().quads();
        }
    }

    private static Set<String> crowded(Room room, List<String> written, List<Wanted<String>> wanted) {
        return SignHalos.crowded(wanted, room, sign -> room.write(sign, wanted, written));
    }

    @Test
    void theNearestAreWrittenWholeAndAFartherSmallerOneStillFits() {
        Room room = new Room(100);
        List<String> written = new ArrayList<>();
        Set<String> crowded = crowded(room, written, List.of(new Wanted<>("near", true, 60),
            new Wanted<>("big", true, 50), new Wanted<>("small", true, 30)));
        assertEquals(List.of("near", "small"), written, "the big one does not fit whole, the small one does");
        assertEquals(Set.of("big"), crowded, "the big one draws its glow in the pass next frame");
        assertEquals(90, room.written);
    }

    /** A crowded sign drawing its glow in the pass is not written, but holds its room, so a farther one waits. */
    @Test
    void aCrowdedSignThatFitsAgainHoldsItsRoom() {
        Room room = new Room(100);
        List<String> written = new ArrayList<>();
        Set<String> crowded = crowded(room, written, List.of(new Wanted<>("in the pass", false, 70),
            new Wanted<>("farther", true, 40)));
        assertEquals(List.of(), written, "its glow is in the pass already; the farther one finds no room");
        assertEquals(Set.of("farther"), crowded, "the one in the pass goes back over the light next frame");
    }

    @Test
    void aSignWithNothingToWriteTakesNoRoom() {
        Room room = new Room(10);
        List<String> written = new ArrayList<>();
        Set<String> crowded = crowded(room, written, List.of(new Wanted<>("shown", true, 0),
            new Wanted<>("next", true, 10)));
        assertEquals(List.of("shown", "next"), written);
        assertEquals(Set.of(), crowded);
    }
}
