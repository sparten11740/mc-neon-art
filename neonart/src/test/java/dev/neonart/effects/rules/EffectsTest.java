package dev.neonart.effects.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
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
    // Each effect with no timing.
    private static final Animation STEADY = Animation.of(Effect.STEADY);
    private static final Animation FLICKERS = Animation.of(Effect.FLICKER);
    private static final Animation BLINKS = Animation.of(Effect.BLINK);
    private static final Animation PULSES = Animation.of(Effect.PULSE);
    private static final Animation CHASES = Animation.of(Effect.CHASE);
    private static final Animation WRITES = Animation.of(Effect.WRITE_ON);

    @Test
    void steadyIsLitWholeEverywhereAlways() {
        for (int tick = 0; tick < 100; tick++) {
            assertEquals(1, Effects.at(STEADY, tick + 0.3, SEED, tick / 100F, LENGTH));
        }
        assertEquals(1, Effects.over(STEADY, 7, SEED, 0, 1, LENGTH));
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
            float brightness = Effects.at(BLINKS, tick + 0.5, SEED, 0.5F, LENGTH);
            assertTrue(brightness == 0 || brightness == 1, "on or off: " + brightness);
            on += brightness == 1 ? 1 : 0;
        }
        assertEquals(5 * Effects.SECOND, on);
        assertEquals(1, Effects.at(BLINKS, Effects.BLINK - 0.01, SEED, 0, LENGTH), "on through its first half");
        assertEquals(0, Effects.at(BLINKS, Effects.BLINK, SEED, 0, LENGTH), "off from the next whole tick");
        assertEquals(1, Effects.at(BLINKS, -Effects.BLINK - 1, SEED, 0, LENGTH), "the same before tick 0");
    }

    @Test
    void writeOnLightsFromItsStartToItsEndThenHoldsThenGoesDark() {
        double halfway = Effects.WRITING / 2.0;
        assertEquals(1, Effects.at(WRITES, halfway, SEED, 0.1F, LENGTH), "lit behind its front");
        assertEquals(0, Effects.at(WRITES, halfway, SEED, 0.9F, LENGTH), "dark ahead of it");
        assertTrue(Effects.at(WRITES, Effects.WRITING - 0.01, SEED, 1, LENGTH) > 0.99, "the end reached");
        for (float along = 0; along <= 1; along += 0.125F) {
            assertEquals(1, Effects.at(WRITES, Effects.WRITING + 1, SEED, along, LENGTH), "held lit");
            assertEquals(0, Effects.at(WRITES, Effects.WRITING + Effects.HOLD + 1, SEED, along, LENGTH),
                "dark before it writes again");
            float was = 0;
            for (double ticks = 0; ticks < Effects.WRITING; ticks += 0.25) {
                float now = Effects.at(WRITES, ticks, SEED, along, LENGTH);
                assertTrue(now >= was, "never dimmer as it writes on, at " + along + " and " + ticks);
                was = now;
            }
        }
        double again = Effects.WRITING + Effects.HOLD + Effects.DARK;
        assertEquals(Effects.at(WRITES, halfway, SEED, 0.4F, LENGTH),
            Effects.at(WRITES, again + halfway, SEED, 0.4F, LENGTH), "and again");
        assertEquals(0.5, Effects.over(WRITES, halfway, SEED, 0, 1, LENGTH), 0.07,
            "lit as a whole as far as it is written");
    }

    @Test
    void flickerStaysWithinItsBoundsAndIsTheSameForTheSameTickAndTube() {
        long other = Effects.seed(0x1234_5678L, 1);
        int lit = 0;
        int differ = 0;
        for (int tick = 0; tick < HOUR; tick++) {
            float brightness = Effects.at(FLICKERS, tick + 0.5, SEED, 0, LENGTH);
            assertTrue(brightness >= Effects.FLICKER_LOW && brightness <= 1, "within its bounds: " + brightness);
            assertEquals(brightness, Effects.at(FLICKERS, tick, SEED, 0.7F, LENGTH), "the same through a tick");
            lit += brightness == 1 ? 1 : 0;
            differ += brightness != Effects.at(FLICKERS, tick, other, 0, LENGTH) ? 1 : 0;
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
            buzzes += Effects.buzzes(FLICKERS, tick, SEED) ? 1 : 0;
            for (Effect effect : Effect.values()) {
                assertFalse(effect != Effect.FLICKER && Effects.buzzes(Animation.of(effect), tick, SEED),
                    effect + " buzzed");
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
            assertEquals(Effects.buzzes(FLICKERS, tick, Effects.seed(place, 1)), sign,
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
        float was = Effects.at(PULSES, 0, SEED, 0, LENGTH);
        for (double ticks = 0; ticks < 2 * Effects.PULSE; ticks += 0.05) {
            float now = Effects.at(PULSES, ticks, SEED, 0, LENGTH);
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
            assertEquals(Effects.at(CHASES, ticks, SEED, 0, LENGTH), Effects.at(CHASES, ticks, SEED, 1,
                LENGTH), 1e-4, "the same at its start and its end");
            assertEquals(Effects.at(CHASES, ticks, SEED, 0.3F, LENGTH), Effects.at(CHASES,
                ticks + Effects.CHASE, SEED, 0.3F, LENGTH), 1e-4, "a band on by one");
        }
        assertTrue(brightest(1) > brightest(0), "running from its start toward its end");
        float whole = Effects.over(CHASES, 3, SEED, 0, 1, LENGTH);
        assertTrue(whole > Effects.CHASE_LOW && whole < 0.6, "lit as a whole between its bands and lit: " + whole);
    }

    // Where along the tube chase is brightest at a tick, as a share of its first band.
    private static float brightest(double ticks) {
        float at = 0;
        float best = -1;
        for (float along = 0; along < 1F / 3; along += 0.001F) {
            float brightness = Effects.at(CHASES, ticks, SEED, along, LENGTH);
            if (brightness > best) {
                best = brightness;
                at = along;
            }
        }
        return at;
    }

    // An effect with a timing: so many twelfths of its cycle late, at a speed.
    private static Animation timed(Effect effect, int delay, Speed speed) {
        return new Animation(effect, new Timing(delay, speed));
    }

    /**
     * Two blinks half a cycle apart alternate at every tick and every speed, as two arrows blinking in turn do: the
     * delay is a share of the cycle, not a time, so a speed never brings them back in step.
     */
    @Test
    void blinksHalfACycleApartAlternateAtEverySpeed() {
        for (Speed speed : Speed.values()) {
            for (int tick = -100; tick < 200; tick++) {
                float first = Effects.at(timed(Effect.BLINK, 0, speed), tick, SEED, 0, LENGTH);
                float second = Effects.at(timed(Effect.BLINK, Timing.STEPS / 2, speed), tick, SEED, 0, LENGTH);
                assertEquals(1, first + second, speed + " at tick " + tick);
            }
        }
    }

    /** A tube set back so many twelfths of its cycle is, at every moment, as an untimed one was that share earlier. */
    @Test
    void aDelayedTubeIsAsAnUntimedOneThatShareOfItsCycleEarlier() {
        for (Effect effect : List.of(Effect.PULSE, Effect.CHASE, Effect.WRITE_ON)) {
            for (int delay = 0; delay < Timing.STEPS; delay++) {
                assertAsUntimedEarlier(effect, delay);
            }
        }
    }

    // Over two of its cycles, an effect so many twelfths late is as an untimed one that share of its cycle earlier.
    private static void assertAsUntimedEarlier(Effect effect, int delay) {
        double late = delay * (double) Effects.cycle(effect) / Timing.STEPS;
        for (double ticks = 0; ticks < 2 * Effects.cycle(effect); ticks += 0.75) {
            assertEquals(Effects.at(Animation.of(effect), ticks - late, SEED, 0.4F, LENGTH),
                Effects.at(timed(effect, delay, Speed.NORMAL), ticks, SEED, 0.4F, LENGTH), 1e-5,
                effect + " " + delay + "/12 late at " + ticks);
        }
    }

    /** A tube twice as fast runs its cycle in half the ticks, one half as fast in twice them, every phase alike. */
    @Test
    void aSpeedRunsEveryPhaseOfTheCycleFasterOrSlower() {
        for (Effect effect : List.of(Effect.BLINK, Effect.PULSE, Effect.CHASE, Effect.WRITE_ON)) {
            for (double ticks = 0; ticks < 3 * Effects.cycle(effect); ticks += 1) {
                float normal = Effects.at(Animation.of(effect), ticks, SEED, 0.3F, LENGTH);
                assertEquals(normal, Effects.at(timed(effect, 0, Speed.FAST), ticks / 2, SEED, 0.3F, LENGTH), 1e-5,
                    effect + " fast at " + ticks / 2);
                assertEquals(normal, Effects.at(timed(effect, 0, Speed.SLOW), ticks * 2, SEED, 0.3F, LENGTH), 1e-5,
                    effect + " slow at " + ticks * 2);
            }
        }
        long lit = IntStream.range(0, Effects.BLINK).filter(tick -> Effects.at(timed(Effect.BLINK, 0, Speed.FAST), tick,
            SEED, 0, LENGTH) == 1).count();
        assertEquals(Effects.BLINK / 2, lit, "a fast blink is on half of its ten ticks");
    }

    /**
     * A snapping effect changes only as the game's clock ticks, at every speed and delay, so a tube and its light, set
     * once a tick, snap together.
     */
    @Test
    void flickerAndBlinkChangeOnlyAtWholeTicksAtEveryTiming() {
        for (Effect effect : List.of(Effect.FLICKER, Effect.BLINK)) {
            for (Animation animation : everyTiming(effect)) {
                assertChangesOnlyAtWholeTicks(animation);
            }
        }
    }

    // An effect at every speed and delay.
    private static List<Animation> everyTiming(Effect effect) {
        return Arrays.stream(Speed.values()).flatMap(speed -> IntStream.range(0, Timing.STEPS)
            .mapToObj(delay -> timed(effect, delay, speed))).toList();
    }

    // Over 400 ticks, an animation is as bright all through each tick as at its start.
    private static void assertChangesOnlyAtWholeTicks(Animation animation) {
        for (int tick = 0; tick < 400; tick++) {
            assertEquals(Effects.at(animation, tick, SEED, 0, LENGTH), Effects.at(animation, tick + 0.99, SEED, 0,
                LENGTH), animation + " through tick " + tick);
        }
    }

    /**
     * A flickering tube's speed changes how often it stutters, never a stutter's ticks: a faster tube stutters wherever
     * a slower one does, tick for tick alike, and buzzes whenever it does; over four hours, about twice as often.
     */
    @Test
    void aFlickersSpeedChangesHowOftenItStuttersNeverAStuttersTicks() {
        List<Animation> speeds = List.of(timed(Effect.FLICKER, 0, Speed.SLOW), FLICKERS,
            timed(Effect.FLICKER, 0, Speed.FAST));
        for (int i = 1; i < speeds.size(); i++) {
            assertStuttersWherever(speeds.get(i - 1), speeds.get(i));
            int slower = buzzes(speeds.get(i - 1), 4 * HOUR);
            int faster = buzzes(speeds.get(i), 4 * HOUR);
            assertTrue(faster > 1.5 * slower && faster < 2.5 * slower, slower + " then " + faster + " buzzes");
        }
        assertTrue(buzzes(speeds.get(0), 4 * HOUR) > 20, "a slow tube still buzzes");
    }

    private static void assertStuttersWherever(Animation slower, Animation faster) {
        for (int tick = 0; tick < HOUR; tick++) {
            float slow = Effects.at(slower, tick, SEED, 0, LENGTH);
            assertTrue(slow == 1 || slow == Effects.at(faster, tick, SEED, 0, LENGTH), faster + " at " + tick);
            assertTrue(!Effects.buzzes(slower, tick, SEED) || Effects.buzzes(faster, tick, SEED), faster + " " + tick);
        }
    }

    // The ticks from the first to the last given at which a flickering tube buzzes.
    private static int buzzes(Animation animation, int ticks) {
        return (int) IntStream.rangeClosed(1, ticks).filter(tick -> Effects.buzzes(animation, tick, SEED)).count();
    }

    /**
     * An animation keeps only the timing its effect shows: none for steady, a speed alone for flicker, whose tubes fail
     * each alone; both for the rest. So tubes that light alike are equal.
     */
    @Test
    void anAnimationKeepsOnlyTheTimingItsEffectShows() {
        Timing late = new Timing(5, Speed.FAST);
        assertEquals(Animation.STEADY, new Animation(Effect.STEADY, late));
        assertEquals(timed(Effect.FLICKER, 0, Speed.FAST), new Animation(Effect.FLICKER, late));
        for (Effect effect : List.of(Effect.BLINK, Effect.PULSE, Effect.CHASE, Effect.WRITE_ON)) {
            assertEquals(late, new Animation(effect, late).timing(), effect.name());
            assertTrue(Effects.takesDelay(effect) && Effects.takesSpeed(effect), effect.name());
        }
        assertFalse(Effects.takesDelay(Effect.FLICKER) || Effects.takesSpeed(Effect.STEADY));
    }
}
