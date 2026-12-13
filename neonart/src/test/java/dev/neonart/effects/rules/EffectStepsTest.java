package dev.neonart.effects.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import org.junit.jupiter.api.Test;

/** The steps a glow varying along its tube is drawn in: each the effect at its moment, each moment at the nearest. */
class EffectStepsTest {
    private static final long SEED = Effects.seed(0x1234_5678L, 0);
    private static final float LENGTH = 48;
    private static final float LONG = 300;
    private static final Animation CHASES = Animation.of(Effect.CHASE);
    private static final Animation WRITES = Animation.of(Effect.WRITE_ON);
    private static final Animation CHASES_LATE_AND_FAST = new Animation(Effect.CHASE, new Timing(5, Speed.FAST));

    @Test
    void onlyEffectsVaryingAlongATubeTakeSteps() {
        for (Effect effect : Effect.values()) {
            assertEquals(Effects.alongTube(effect), EffectSteps.count(effect, LENGTH) > 0, effect.name());
            if (!Effects.alongTube(effect)) {
                assertEquals(-1, EffectSteps.at(Animation.of(effect), 7.5, LENGTH), effect.name());
            }
        }
    }

    // A step is the effect at its moment all along the tube.
    private static void assertStepIsTheEffect(Animation animation, int step, double ticks) {
        for (float along = 0; along <= 1; along += 1 / 64F) {
            assertEquals(Effects.at(animation, ticks, SEED, along, LENGTH),
                EffectSteps.brightness(animation.effect(), step, along, LENGTH), 1e-5F, "at " + ticks);
        }
    }

    @Test
    void eachChaseStepIsTheChaseAtItsMomentEveryCycle() {
        for (int cycle = -2; cycle < 3; cycle++) {
            for (int step = 0; step < EffectSteps.CHASE_STEPS; step++) {
                double ticks = (cycle + (double) step / EffectSteps.CHASE_STEPS) * Effects.CHASE;
                assertEquals(step, EffectSteps.at(CHASES, ticks, LENGTH), "at " + ticks);
                assertStepIsTheEffect(CHASES, step, ticks);
            }
        }
    }

    @Test
    void aMomentBetweenChaseStepsIsDrawnAtTheNearest() {
        double step = (double) Effects.CHASE / EffectSteps.CHASE_STEPS;
        assertEquals(3, EffectSteps.at(CHASES, 3.4 * step, LENGTH));
        assertEquals(4, EffectSteps.at(CHASES, 3.6 * step, LENGTH));
        assertEquals(0, EffectSteps.at(CHASES, Effects.CHASE - 0.2 * step, LENGTH), "past the last, the first again");
    }

    @Test
    void aChaseRunsItsStepsByItsOwnClock() {
        for (double ticks = 0; ticks < 3 * Effects.CHASE; ticks += 0.37) {
            int step = EffectSteps.at(CHASES_LATE_AND_FAST, ticks, LENGTH);
            double moment = Effects.clock(CHASES_LATE_AND_FAST, ticks) / Effects.CHASE * EffectSteps.CHASE_STEPS;
            double off = Math.abs(moment - Math.round(moment));
            assertEquals(Math.floorMod(Math.round(moment), EffectSteps.CHASE_STEPS), step, "at " + ticks);
            assertTrue(off <= 0.5, "within half a step at " + ticks);
        }
    }

    @Test
    void writeOnStepsAreItsFrontWhileWritingThenHeldLitThenNone() {
        int count = EffectSteps.count(Effect.WRITE_ON, LENGTH);
        int writing = count - 1;
        for (int step = 0; step <= writing; step++) {
            double ticks = (double) step / writing * Effects.WRITING;
            assertEquals(step, EffectSteps.at(WRITES, ticks, LENGTH), "at " + ticks);
            assertStepIsTheEffect(WRITES, step, ticks);
        }
        for (double ticks = 0; ticks < Effects.WRITING; ticks += 0.25) {
            int step = EffectSteps.at(WRITES, ticks, LENGTH);
            assertTrue((double) step / writing * Effects.WRITING <= ticks + 1e-9, "never ahead at " + ticks);
            assertTrue((double) (step + 1) / writing * Effects.WRITING > ticks, "the last reached at " + ticks);
        }
        for (double ticks = Effects.WRITING; ticks < Effects.WRITING + Effects.HOLD; ticks += 0.5) {
            assertEquals(writing, EffectSteps.at(WRITES, ticks, LENGTH), "held at " + ticks);
        }
        for (double ticks = Effects.WRITING + Effects.HOLD; ticks < Effects.cycle(Effect.WRITE_ON); ticks += 0.5) {
            assertEquals(-1, EffectSteps.at(WRITES, ticks, LENGTH), "dark at " + ticks);
        }
        for (float along = 0; along <= 1; along += 1 / 64F) {
            assertEquals(1, EffectSteps.brightness(Effect.WRITE_ON, writing, along, LENGTH), "the last step lit whole");
        }
    }

    @Test
    void writeOnsFrontRunsOnAQuarterOfAChaseSpacingAStepInTwentyToFortySteps() {
        assertEquals(20, EffectSteps.count(Effect.WRITE_ON, 8) - 1, "a short tube's");
        int middle = EffectSteps.count(Effect.WRITE_ON, 120) - 1;
        assertEquals((int) Math.ceil((120 + Effects.FRONT) / (Effects.CHASE_SPACING / 4)), middle, "a quarter apart");
        assertEquals(40, EffectSteps.count(Effect.WRITE_ON, LONG) - 1, "a long tube's, a tick's run apiece");
    }

    /** A moment between two of write-on's steps is drawn at the first, so its halo never runs ahead of its front. */
    @Test
    void aMomentBetweenWriteOnStepsIsDrawnAtTheLastReached() {
        int writing = EffectSteps.count(Effect.WRITE_ON, LENGTH) - 1;
        double step = (double) Effects.WRITING / writing;
        assertEquals(5, EffectSteps.at(WRITES, 5.4 * step, LENGTH));
        assertEquals(5, EffectSteps.at(WRITES, 5.6 * step, LENGTH));
        assertEquals(writing - 1, EffectSteps.at(WRITES, Effects.WRITING - 0.3 * step, LENGTH), "nearly written");
    }
}
