package dev.neonart.survival.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Paying an edit's bill from a stand-in purse: all of it or nothing, what is lacking named; what an edit gives back put
 * away, and dropped where the purse is full; a bill for a stack of signs.
 */
class PaymentTest {
    private static final String WHITE = "minecraft:white_dye";

    @Test
    void aBillThePurseCoversIsTakenFromIt() {
        Purse purse = new Purse(Map.of(Bill.GLASS, 3, WHITE, 1, Bill.COPPER, 4), 64);
        Bill bill = new Bill(Map.of(Bill.GLASS, 2, WHITE, 1, Bill.COPPER, 1));
        assertEquals(Bill.NONE, Payment.pay(bill, purse));
        assertEquals(Map.of(Bill.GLASS, 1, Bill.COPPER, 3), purse.held);
    }

    @Test
    void aBillThePurseFallsShortOfTakesNothingAndNamesWhatIsLacking() {
        Purse purse = new Purse(Map.of(Bill.GLASS, 1, Bill.COPPER, 4), 64);
        Bill bill = new Bill(Map.of(Bill.GLASS, 2, WHITE, 1, Bill.COPPER, 1, Bill.CONCRETE, -2));
        assertEquals(new Bill(Map.of(Bill.GLASS, 1, WHITE, 1)), Payment.pay(bill, purse));
        assertEquals(Map.of(Bill.GLASS, 1, Bill.COPPER, 4), purse.held, "nothing taken");
        assertEquals(Map.of(), purse.dropped, "nothing given back");
    }

    /** An edit taking the board off and adding a block pays the block and gets the concrete back. */
    @Test
    void whatAnEditGivesBackIsPutAway() {
        Purse purse = new Purse(Map.of(Bill.COPPER, 1), 64);
        Bill bill = new Bill(Map.of(Bill.COPPER, 1, Bill.CONCRETE, -2));
        assertEquals(Bill.NONE, Payment.pay(bill, purse));
        assertEquals(Map.of(Bill.CONCRETE, 2), purse.held);
        assertEquals(Map.of(), purse.dropped);
    }

    @Test
    void whatFindsNoRoomIsDropped() {
        Purse purse = new Purse(Map.of(), 3);
        Payment.pay(new Bill(Map.of(Bill.GLASS, -5, WHITE, -1)), purse);
        assertEquals(Map.of(Bill.GLASS, 3, WHITE, 1), purse.held);
        assertEquals(Map.of(Bill.GLASS, 2), purse.dropped);
    }

    @Test
    void aStackOfSignsPaysForEach() {
        Bill bill = new Bill(Map.of(Bill.GLASS, 2, Bill.CONCRETE, -1));
        assertEquals(new Bill(Map.of(Bill.GLASS, 6, Bill.CONCRETE, -3)), bill.times(3));
        assertEquals(Bill.NONE, Bill.NONE.times(16));
    }

    /** A purse holding some of each item, with room for as many of each in all, recording what it drops. */
    private static final class Purse implements Payment.Purse {
        final Map<String, Integer> held;
        final Map<String, Integer> dropped = new HashMap<>();
        final int room;

        Purse(Map<String, Integer> held, int room) {
            this.held = new HashMap<>(held);
            this.room = room;
        }

        @Override
        public int count(String item) {
            return held.getOrDefault(item, 0);
        }

        @Override
        public void take(String item, int count) {
            held.merge(item, -count, Integer::sum);
            held.remove(item, 0);
        }

        @Override
        public int put(String item, int count) {
            int put = Math.min(count, room - count(item));
            held.merge(item, put, Integer::sum);
            return count - put;
        }

        @Override
        public void drop(String item, int count) {
            dropped.merge(item, count, Integer::sum);
        }
    }
}
