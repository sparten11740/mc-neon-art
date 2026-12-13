package dev.neonart.effects.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A sign's tubes' brightness at one moment of the game's clock, as a frame draws them. */
class BrightnessTest {
    // A place a sign stands at, packed as a long, and a tube's length in pixels.
    private static final long PLACE = 0x1234_5678L;
    private static final float LENGTH = 48;

    /** Every tube dark everywhere along it, whatever its effect, and nothing taken for steady. */
    @Test
    void darkLeavesEveryTubeDark() {
        assertTrue(Brightness.DARK.dark());
        assertFalse(Brightness.DARK.steady());
        assertFalse(Brightness.STEADY.dark());
        for (int tube = 0; tube < 4; tube++) {
            assertEquals(0, Brightness.DARK.of(tube, 0.3F));
        }
    }

    /** Long after a world began, past 2^25 ticks, a frame still draws at its share of the next tick. */
    @Test
    void aMomentLongAfterTheWorldBeganKeepsItsShareOfATick() {
        long late = 1L << 25;
        List<Animation> pulse = List.of(Animation.of(Effect.PULSE));
        float whole = Brightness.at(pulse, new float[] {LENGTH}, late, 0, PLACE).of(0, 0);
        float half = Brightness.at(pulse, new float[] {LENGTH}, late, 0.5F, PLACE).of(0, 0);
        assertNotEquals(whole, half, "half a tick on");
        assertEquals(Effects.at(Animation.of(Effect.PULSE), late + 0.5, Effects.seed(PLACE, 0), 0, LENGTH), half,
            "as the rules have it");
    }

    /** Each tube as bright as the rules have it at every place along it, whether its effect varies along it or not. */
    @Test
    void eachTubeIsAsBrightAsTheRulesHaveItAllAlongIt() {
        List<Animation> effects = Arrays.stream(Effect.values()).map(Animation::of).toList();
        float[] lengths = new float[effects.size()];
        Arrays.fill(lengths, LENGTH);
        for (double ticks = 0; ticks < 200; ticks += 3.25) {
            Brightness now = Brightness.at(effects, lengths, (long) Math.floor(ticks), (float) (ticks % 1), PLACE);
            for (int at = 0; at < 4 * effects.size(); at++) {
                int tube = at / 4;
                // Unevenly along, so no two places are a whole number of chase's bands apart.
                float along = (at % 4) * 0.29F;
                assertEquals(Effects.at(effects.get(tube), ticks, Effects.seed(PLACE, tube), along, LENGTH),
                    now.of(tube, along), effects.get(tube) + " at " + ticks + ", " + along + " along");
            }
        }
        assertEquals(1, Brightness.at(effects, lengths, 0, 0, PLACE).of(effects.size(), 0.5F), "past the tubes");
    }

    /** Each tube's step where its glow is drawn in steps, as the rules have it; none dark or past the tubes. */
    @Test
    void eachTubeIsAtItsStepAsTheRulesHaveIt() {
        List<Animation> effects = Arrays.stream(Effect.values()).map(Animation::of).toList();
        float[] lengths = new float[effects.size()];
        Arrays.fill(lengths, LENGTH);
        for (double ticks = 0; ticks < 200; ticks += 3.25) {
            Brightness now = Brightness.at(effects, lengths, (long) Math.floor(ticks), (float) (ticks % 1), PLACE);
            for (int tube = 0; tube < effects.size(); tube++) {
                assertEquals(EffectSteps.at(effects.get(tube), ticks, LENGTH), now.step(tube),
                    effects.get(tube) + " at " + ticks);
            }
            assertEquals(-1, now.step(effects.size()), "past the tubes");
        }
        for (int tube = 0; tube < effects.size(); tube++) {
            assertEquals(-1, Brightness.DARK.step(tube), "dark");
        }
    }
}
