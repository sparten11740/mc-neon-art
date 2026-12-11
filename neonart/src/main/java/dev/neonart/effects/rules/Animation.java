package dev.neonart.effects.rules;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;

/**
 * A tube's effect with its timing, as the effects run it ({@link Effects}): a delay the effect shows nothing of, and a
 * speed, dropped ({@link Effects#takesDelay}, {@link Effects#takesSpeed}). So two tubes that light alike are equal, and
 * share a light, a halo's light and a glow picture wherever their effect lets two tubes share one.
 */
public record Animation(Effect effect, Timing timing) {
    /** A steady tube's. */
    public static final Animation STEADY = new Animation(Effect.STEADY, Timing.NONE);

    public Animation {
        if (effect == null || timing == null) {
            throw new IllegalArgumentException("an animation with no effect or timing");
        }
        timing = new Timing(Effects.takesDelay(effect) ? timing.delay() : 0,
            Effects.takesSpeed(effect) ? timing.speed() : Speed.NORMAL);
    }

    /** A tube's. */
    public static Animation of(Tube tube) {
        return new Animation(tube.effect(), tube.timing());
    }

    /** An effect's with no timing. */
    public static Animation of(Effect effect) {
        return new Animation(effect, Timing.NONE);
    }
}
