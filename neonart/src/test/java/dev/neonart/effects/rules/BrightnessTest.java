package dev.neonart.effects.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dev.neonart.design.rules.Effect;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A sign's tubes' brightness at one moment of the game's clock, as a frame draws them. */
class BrightnessTest {
    // A place a sign stands at, packed as a long, and a tube's length in pixels.
    private static final long PLACE = 0x1234_5678L;
    private static final float LENGTH = 48;

    /** Long after a world began, past 2^25 ticks, a frame still draws at its share of the next tick. */
    @Test
    void aMomentLongAfterTheWorldBeganKeepsItsShareOfATick() {
        long late = 1L << 25;
        List<Effect> pulse = List.of(Effect.PULSE);
        float whole = Brightness.at(pulse, new float[] {LENGTH}, late, 0, PLACE).of(0, 0);
        float half = Brightness.at(pulse, new float[] {LENGTH}, late, 0.5F, PLACE).of(0, 0);
        assertNotEquals(whole, half, "half a tick on");
        assertEquals(Effects.at(Effect.PULSE, late + 0.5, Effects.seed(PLACE, 0), 0, LENGTH), half,
            "as the rules have it");
    }
}
