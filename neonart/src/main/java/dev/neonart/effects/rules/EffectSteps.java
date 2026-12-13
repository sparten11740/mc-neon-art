package dev.neonart.effects.rules;

import dev.neonart.design.rules.Effect;

/**
 * The steps of its cycle the glow of a tube whose effect varies along it (chase, write-on: {@link Effects#alongTube})
 * is drawn in where it is drawn as pictures, a picture a step: each step a moment of the effect's own clock, and each
 * moment drawn at the step nearest it, or for write-on the last its front has reached, so its halo never runs ahead of
 * its tube. Chase's bands run on by a sixteenth of their spacing a step, about a pixel;
 * write-on's front by a quarter of chase's spacing a step, in twenty steps at the least and forty at the most, a tick's
 * run apiece at its own speed, so a long tube's is held to forty pictures, then one step more for its tube held lit;
 * dark, it is at none.
 */
public final class EffectSteps {
    /** How many steps chase's cycle is drawn in. */
    public static final int CHASE_STEPS = 16;
    // The fewest and most steps write-on writes its tube in, and the farthest its front runs on in one, in pixels,
    // where they are between.
    private static final int FEWEST_WRITING = 20;
    private static final int MOST_WRITING = Effects.WRITING;
    private static final float FRONT_STEP = Effects.CHASE_SPACING / 4;

    private EffectSteps() {
    }

    /**
     * How many steps the glow of a tube with an effect, so many pixels long, is drawn in: none where the effect is
     * alike all along it.
     */
    public static int count(Effect effect, float length) {
        return switch (effect) {
            case CHASE -> CHASE_STEPS;
            case WRITE_ON -> writing(length) + 1;
            default -> 0;
        };
    }

    /**
     * The step a tube's glow is drawn at at a moment of the game's clock, in ticks, by its effect with its timing and
     * its length in pixels: chase's nearest the moment, write-on's last reached by it, or -1 where none is, as in
     * write-on's dark and for an effect alike all along its tube.
     */
    public static int at(Animation animation, double ticks, float length) {
        double clock = Effects.clock(animation, ticks);
        return switch (animation.effect()) {
            case CHASE -> Math.floorMod(Math.round(clock / Effects.CHASE * CHASE_STEPS), CHASE_STEPS);
            case WRITE_ON -> writeOnStep(clock, writing(length));
            default -> -1;
        };
    }

    /**
     * How bright a tube is at a step, at a share of its length from its start, 0 to 1, by its effect and its length in
     * pixels: as {@link Effects#at} has it at the step's moment.
     */
    public static float brightness(Effect effect, int step, float along, float length) {
        return switch (effect) {
            case CHASE -> Effects.chase((double) step / CHASE_STEPS * Effects.CHASE, along, length);
            case WRITE_ON -> Effects.writeOn((double) step / writing(length) * Effects.WRITING, along, length);
            default -> 1;
        };
    }

    // Write-on's step at a moment of its own clock: the last its front has reached while it writes, the last once
    // written, none dark.
    private static int writeOnStep(double clock, int writing) {
        int cycle = Effects.cycle(Effect.WRITE_ON);
        double into = clock - Math.floor(clock / cycle) * cycle;
        if (into >= Effects.WRITING + Effects.HOLD) {
            return -1;
        }
        return into >= Effects.WRITING ? writing : (int) Math.floor(into / Effects.WRITING * writing);
    }

    // The steps write-on writes a tube so many pixels long in, its front at its start in the first and past its end
    // in the last.
    private static int writing(float length) {
        int steps = (int) Math.ceil((length + Effects.FRONT) / FRONT_STEP);
        return Math.max(FEWEST_WRITING, Math.min(MOST_WRITING, steps));
    }
}
