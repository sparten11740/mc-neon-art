package dev.neonart.effects.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Each effect's brightness by the game's clock: within its bounds, the same for the same moment and tube. */
class EffectsTest {
    private static final long SEED = Effects.seed(0x1234_5678L, 0);
    private static final float LENGTH = 48;
    // An hour of the game's clock, in ticks.
    private static final int HOUR = 3600 * Effects.SECOND;

    @Test
    void steadyIsLitWholeEverywhereAlways() {
        for (int tick = 0; tick < 100; tick++) {
            assertEquals(1, Effects.at(Effect.STEADY, tick + 0.3, SEED, tick / 100F, LENGTH));
        }
        assertEquals(1, Effects.over(Effect.STEADY, 7, SEED, 0, 1, LENGTH));
    }

    @Test
    void eachEffectSaysWhetherItSnapsVariesAlongATubeOrIsAlikeOnEveryTube() {
        assertEquals(EnumSet.of(Effect.FLICKER, Effect.BLINK), matching(Effects::snaps));
        assertEquals(EnumSet.of(Effect.CHASE, Effect.WRITE_ON), matching(Effects::alongTube));
        assertEquals(EnumSet.of(Effect.STEADY, Effect.BLINK, Effect.PULSE), matching(Effects::uniform));
    }

    private static Set<Effect> matching(Predicate<Effect> test) {
        return EnumSet.copyOf(Arrays.stream(Effect.values()).filter(test).toList());
    }

    @Test
    void blinkIsOnHalfTheTimeOnceASecond() {
        int on = 0;
        for (int tick = 0; tick < 10 * Effects.SECOND; tick++) {
            float brightness = Effects.at(Effect.BLINK, tick + 0.5, SEED, 0.5F, LENGTH);
            assertTrue(brightness == 0 || brightness == 1, "on or off: " + brightness);
            on += brightness == 1 ? 1 : 0;
        }
        assertEquals(5 * Effects.SECOND, on);
        assertEquals(1, Effects.at(Effect.BLINK, Effects.BLINK - 0.01, SEED, 0, LENGTH), "on through its first half");
        assertEquals(0, Effects.at(Effect.BLINK, Effects.BLINK, SEED, 0, LENGTH), "off from the next whole tick");
        assertEquals(1, Effects.at(Effect.BLINK, -Effects.BLINK - 1, SEED, 0, LENGTH), "the same before tick 0");
    }

    @Test
    void writeOnLightsFromItsStartToItsEndThenHoldsThenGoesDark() {
        double halfway = Effects.WRITING / 2.0;
        assertEquals(1, Effects.at(Effect.WRITE_ON, halfway, SEED, 0.1F, LENGTH), "lit behind its front");
        assertEquals(0, Effects.at(Effect.WRITE_ON, halfway, SEED, 0.9F, LENGTH), "dark ahead of it");
        assertTrue(Effects.at(Effect.WRITE_ON, Effects.WRITING - 0.01, SEED, 1, LENGTH) > 0.99, "the end reached");
        for (float along = 0; along <= 1; along += 0.125F) {
            assertEquals(1, Effects.at(Effect.WRITE_ON, Effects.WRITING + 1, SEED, along, LENGTH), "held lit");
            assertEquals(0, Effects.at(Effect.WRITE_ON, Effects.WRITING + Effects.HOLD + 1, SEED, along, LENGTH),
                "dark before it writes again");
            float was = 0;
            for (double ticks = 0; ticks < Effects.WRITING; ticks += 0.25) {
                float now = Effects.at(Effect.WRITE_ON, ticks, SEED, along, LENGTH);
                assertTrue(now >= was, "never dimmer as it writes on, at " + along + " and " + ticks);
                was = now;
            }
        }
        double again = Effects.WRITING + Effects.HOLD + Effects.DARK;
        assertEquals(Effects.at(Effect.WRITE_ON, halfway, SEED, 0.4F, LENGTH),
            Effects.at(Effect.WRITE_ON, again + halfway, SEED, 0.4F, LENGTH), "and again");
        assertEquals(0.5, Effects.over(Effect.WRITE_ON, halfway, SEED, 0, 1, LENGTH), 0.07,
            "lit as a whole as far as it is written");
    }

    @Test
    void flickerStaysWithinItsBoundsAndIsTheSameForTheSameTickAndTube() {
        long other = Effects.seed(0x1234_5678L, 1);
        int lit = 0;
        int differ = 0;
        for (int tick = 0; tick < HOUR; tick++) {
            float brightness = Effects.at(Effect.FLICKER, tick + 0.5, SEED, 0, LENGTH);
            assertTrue(brightness >= Effects.FLICKER_LOW && brightness <= 1, "within its bounds: " + brightness);
            assertEquals(brightness, Effects.at(Effect.FLICKER, tick, SEED, 0.7F, LENGTH), "the same through a tick");
            lit += brightness == 1 ? 1 : 0;
            differ += brightness != Effects.at(Effect.FLICKER, tick, other, 0, LENGTH) ? 1 : 0;
        }
        assertTrue(lit > 0.8 * HOUR && lit < HOUR, "mostly lit, sometimes not: " + lit);
        assertTrue(differ > 0, "unalike tube by tube");
        assertNotEquals(SEED, other);
        assertEquals(Effects.seed(0x1234_5678L, 0), SEED, "a tube's seed the same each time");
    }

    @Test
    void flickerBuzzesRarelyAndNothingElseDoes() {
        int buzzes = 0;
        for (int tick = 0; tick < HOUR; tick++) {
            buzzes += Effects.buzzes(Effect.FLICKER, tick, SEED) ? 1 : 0;
            for (Effect effect : Effect.values()) {
                assertFalse(effect != Effect.FLICKER && Effects.buzzes(effect, tick, SEED), effect + " buzzed");
            }
        }
        assertTrue(buzzes >= 30 && buzzes <= 240, "rarely, an hour: " + buzzes);
    }

    /** A sign buzzes as its first flickering tube does, however many of its tubes flicker: as rarely as one tube. */
    @Test
    void aSignBuzzesAsItsFirstFlickeringTubeDoesHoweverManyFlicker() {
        long place = 0x1234_5678L;
        Tube flickering = Tube.open(0xFF2D95, List.of(Point.sharp(4, 8), Point.sharp(28, 8)))
            .withEffect(Effect.FLICKER);
        List<Tube> tubes = new ArrayList<>(Collections.nCopies(20, flickering));
        tubes.add(0, flickering.withEffect(Effect.STEADY));
        int buzzes = 0;
        for (int tick = 0; tick < HOUR; tick++) {
            boolean sign = Effects.signBuzzes(tubes, tick, place);
            assertEquals(Effects.buzzes(Effect.FLICKER, tick, Effects.seed(place, 1)), sign,
                "as its first, at " + tick);
            buzzes += sign ? 1 : 0;
        }
        assertTrue(buzzes >= 30 && buzzes <= 240, "rarely, an hour: " + buzzes);
        List<Tube> blinking = List.of(flickering.withEffect(Effect.BLINK));
        assertFalse(IntStream.range(0, HOUR).anyMatch(tick -> Effects.signBuzzes(blinking, tick, place)), "none");
    }

    @Test
    void pulseBreathesSmoothlyBetweenItsLowAndLitWhole() {
        float least = 1;
        float most = 0;
        float was = Effects.at(Effect.PULSE, 0, SEED, 0, LENGTH);
        for (double ticks = 0; ticks < 2 * Effects.PULSE; ticks += 0.05) {
            float now = Effects.at(Effect.PULSE, ticks, SEED, 0, LENGTH);
            assertTrue(Math.abs(now - was) < 0.01, "eased between frames at " + ticks);
            least = Math.min(least, now);
            most = Math.max(most, now);
            was = now;
        }
        assertEquals(Effects.PULSE_LOW, least, 1e-3);
        assertEquals(1, most, 1e-3);
    }

    @Test
    void chaseRunsAlongTheTubeAndMeetsItselfRoundALoop() {
        for (double ticks = 0; ticks < Effects.CHASE; ticks += 0.5) {
            assertEquals(Effects.at(Effect.CHASE, ticks, SEED, 0, LENGTH), Effects.at(Effect.CHASE, ticks, SEED, 1,
                LENGTH), 1e-4, "the same at its start and its end");
            assertEquals(Effects.at(Effect.CHASE, ticks, SEED, 0.3F, LENGTH), Effects.at(Effect.CHASE,
                ticks + Effects.CHASE, SEED, 0.3F, LENGTH), 1e-4, "a band on by one");
        }
        assertTrue(brightest(1) > brightest(0), "running from its start toward its end");
        float whole = Effects.over(Effect.CHASE, 3, SEED, 0, 1, LENGTH);
        assertTrue(whole > Effects.CHASE_LOW && whole < 0.6, "lit as a whole between its bands and lit: " + whole);
    }

    // Where along the tube chase is brightest at a tick, as a share of its first band.
    private static float brightest(double ticks) {
        float at = 0;
        float best = -1;
        for (float along = 0; along < 1F / 3; along += 0.001F) {
            float brightness = Effects.at(Effect.CHASE, ticks, SEED, along, LENGTH);
            if (brightness > best) {
                best = brightness;
                at = along;
            }
        }
        return at;
    }
}
