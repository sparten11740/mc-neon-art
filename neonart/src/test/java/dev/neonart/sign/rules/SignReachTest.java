package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A sign is drawn while its box lies within reach of the camera across the ground, by its nearest side or corner. */
class SignReachTest {
    // An 8 × 1 sign's box on a wall facing south, anchored at its west end: x 0 to 8, z 0 to 1.
    private static final double MIN_X = 0;
    private static final double MIN_Z = 0;
    private static final double MAX_X = 8;
    private static final double MAX_Z = 1;

    /** A camera over the sign, however high, is within any reach. */
    @Test
    void aCameraOverTheSignIsInReach() {
        assertTrue(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, 4, 0.5, 0));
    }

    /** Straight out from its face, the sign is in reach to the block and out of it past. */
    @Test
    void outFromItsFaceItIsInReachToTheBlock() {
        assertTrue(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, 4, 101, 100));
        assertFalse(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, 4, 101.1, 100));
    }

    /** Off its far end, a wide sign is in reach by that end, though its anchor lies 8 blocks farther. */
    @Test
    void aWideSignIsInReachByItsNearestEnd() {
        assertTrue(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, 108, 0.5, 100));
        assertFalse(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, -100.1, 0.5, 100));
    }

    /** Off a corner, the sign is as far as that corner across the ground. */
    @Test
    void offACornerItIsAsFarAsTheCorner() {
        assertTrue(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, 38, 41, 50));
        assertFalse(SignReach.within(MIN_X, MIN_Z, MAX_X, MAX_Z, 38, 41, 49.9));
    }
}
