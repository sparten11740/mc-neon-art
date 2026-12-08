package dev.neonart.net.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.net.rules.Edits.Outcome;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Whether the server takes a design sent for a held sign: saved where a Neon Sign is in that hand, the design differs
 * from the one it carries (a blank sign carrying none) and the player's last saved edit is at least ten ticks back, or
 * they have none; otherwise ignored, saying why.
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
    void noSignOutranksTheOtherReasons() {
        assertEquals(Outcome.NOT_A_SIGN, Edits.held(false, SENT, SENT, 100, 99L));
    }
}
