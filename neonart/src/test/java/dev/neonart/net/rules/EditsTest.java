package dev.neonart.net.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.net.rules.Edits.Outcome;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Whether the server takes a design sent for a held sign: saved where a Neon Sign is in that hand, the design differs
 * from the one it carries (a blank sign carrying none) and the player's last saved edit is at least ten ticks back, or
 * they have none; otherwise ignored, saying why. For a placed sign, besides: ignored with no session open, the sign
 * gone or no longer holding the design the session opened on, the design of another size, the player out of reach or
 * not allowed, or its chunk full.
 */
class EditsTest {
    private static final Design CARRIED = Design.blank(1, 1)
        .withTube(Tube.open(0xFF2D95, List.of(Point.sharp(2, 8), Point.sharp(14, 8))));
    private static final Design SENT = CARRIED.withTube(Tube.open(0x2D95FF, List.of(Point.sharp(2, 4),
        Point.sharp(14, 4))));

    @Test
    void aChangedDesignForASignInHandIsSaved() {
        assertEquals(Outcome.SAVED, Edits.held(true, CARRIED, SENT, 100, null));
        assertEquals(Outcome.SAVED, Edits.held(true, CARRIED, SENT, 100, 50L));
    }

    @Test
    void aBlankSignTakesItsFirstDesign() {
        assertEquals(Outcome.SAVED, Edits.held(true, null, SENT, 100, null));
    }

    @Test
    void withoutASignInThatHandItIsIgnored() {
        assertEquals(Outcome.NOT_A_SIGN, Edits.held(false, null, SENT, 100, null));
    }

    @Test
    void theSameDesignIsIgnored() {
        assertEquals(Outcome.UNCHANGED, Edits.held(true, CARRIED, CARRIED, 100, null));
        assertEquals(Outcome.UNCHANGED, Edits.held(true, SENT, CARRIED.withTube(SENT.tubes().get(1)), 100, null),
            "equal, though made again");
    }

    @Test
    void anEditTenTicksAfterTheLastIsSavedButNotSooner() {
        assertEquals(Outcome.TOO_SOON, Edits.held(true, CARRIED, SENT, 109, 100L));
        assertEquals(Outcome.SAVED, Edits.held(true, CARRIED, SENT, 110, 100L));
    }

    @Test
    void somethingDoneTenTicksAfterTheLastIsNotTooSoonButSoonerIs() {
        assertTrue(Edits.tooSoon(109, 100L));
        assertFalse(Edits.tooSoon(110, 100L));
        assertFalse(Edits.tooSoon(5, null), "never done before");
    }

    @Test
    void noSignOutranksTheOtherReasons() {
        assertEquals(Outcome.NOT_A_SIGN, Edits.held(false, SENT, SENT, 100, 99L));
    }

    // A placed 1×1 sign carrying CARRIED, as a session opened it, the player within reach and allowed, its chunk room.
    private static final Edits.AtSign ON_WALL = new Edits.AtSign(CARRIED, CARRIED, true, true, true);

    @Test
    void aChangedDesignForAPlacedSignIsSaved() {
        assertEquals(Outcome.SAVED, Edits.placed(ON_WALL, SENT, 100, null));
        assertEquals(Outcome.SAVED, Edits.placed(ON_WALL, SENT, 100, 90L));
    }

    @Test
    void aPlacedSignsEditIsIgnoredWithoutASessionOrTheSign() {
        assertEquals(Outcome.NO_SESSION, Edits.placed(null, SENT, 100, null));
        assertEquals(Outcome.NOT_A_SIGN, Edits.placed(new Edits.AtSign(CARRIED, null, true, true, true), SENT, 100,
            null));
    }

    @Test
    void aPlacedSignsEditIsIgnoredWhereItsDesignChangedSinceTheSessionOpened() {
        assertEquals(Outcome.CHANGED, Edits.placed(new Edits.AtSign(CARRIED, SENT, true, true, true), SENT, 100, null),
            "another player saved first, the same design even");
        assertEquals(Outcome.CHANGED, Edits.placed(new Edits.AtSign(CARRIED, Design.blank(2, 1), true, true, true),
            SENT, 100, null), "another sign, of another size, hung in its place");
    }

    @Test
    void aPlacedSignsEditIsIgnoredWhereTheDesignIsOfAnotherSize() {
        assertEquals(Outcome.RESIZED, Edits.placed(ON_WALL, Design.blank(2, 1), 100, null));
    }

    @Test
    void aPlacedSignsEditIsIgnoredOutOfReachNotAllowedOrPastTheChunksBudget() {
        assertEquals(Outcome.TOO_FAR, Edits.placed(new Edits.AtSign(CARRIED, CARRIED, false, true, true), SENT, 100,
            null));
        assertEquals(Outcome.NOT_ALLOWED, Edits.placed(new Edits.AtSign(CARRIED, CARRIED, true, false, true), SENT,
            100, null));
        assertEquals(Outcome.CHUNK_FULL, Edits.placed(new Edits.AtSign(CARRIED, CARRIED, true, true, false), SENT,
            100, null));
    }

    @Test
    void aPlacedSignsEditIsIgnoredUnchangedOrTooSoon() {
        assertEquals(Outcome.UNCHANGED, Edits.placed(ON_WALL, CARRIED, 100, null));
        assertEquals(Outcome.UNCHANGED, Edits.placed(new Edits.AtSign(CARRIED, CARRIED, true, true, false), CARRIED,
            100, null), "an unchanged design is no matter to the chunk");
        assertEquals(Outcome.TOO_SOON, Edits.placed(ON_WALL, SENT, 100, 91L));
    }

    @Test
    void everyOutcomeButASaveOrNothingToSaveIsARefusal() {
        List.of(Outcome.SAVED, Outcome.UNCHANGED, Outcome.NO_SESSION)
            .forEach(outcome -> assertFalse(outcome.refused(), outcome.name()));
        List.of(Outcome.NOT_A_SIGN, Outcome.TOO_SOON, Outcome.CHANGED, Outcome.RESIZED, Outcome.TOO_FAR,
            Outcome.NOT_ALLOWED, Outcome.CHUNK_FULL, Outcome.UNPAID)
            .forEach(outcome -> assertTrue(outcome.refused(), outcome.name()));
        assertEquals(11, Outcome.values().length, "a new outcome named here as refused or not");
    }
}
