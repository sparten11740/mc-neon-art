package dev.neonart.tube.rules;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.EffectSteps;
import dev.neonart.tube.rules.TubeMesh.Picture;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * A design's glow as pictures for its halo drawn over a light renderer's light, every group's glow one, so the halo
 * takes a quad for each rectangle of a picture rather than one for each cell of its grid: the pictures of the tubes lit
 * alike, which the frame's own pass draws too ({@link #framePictures}), and one for each other tube, drawn at its
 * brightness where its effect is alike all along it (flicker), else in steps of its cycle (chase, write-on:
 * {@link EffectSteps}), each step's alpha its glow point by point as bright as its tube is there at that step. The
 * steps are worked out as they are asked for, kept by whatever draws them (the textures their glow is drawn on), not
 * here, so a mesh weighs only its pictures and how far along its tube each stepped picture's points lie.
 */
public final class HaloPictures {
    /**
     * What a picture's steps are worked out from: its alpha so many points across and up, its tube's effect and length
     * in pixels, and how far along it each point lies; equal for pictures whose steps are equal, as the pictures of
     * signs of one design are, so they may share what their steps are drawn on.
     */
    public record StepsKey(int across, int up, byte[] alpha, Effect effect, float length, float[] shares) {
        @Override
        public boolean equals(Object other) {
            return other instanceof StepsKey that && across == that.across && up == that.up && effect == that.effect
                && Float.compare(length, that.length) == 0 && Arrays.equals(alpha, that.alpha)
                && Arrays.equals(shares, that.shares);
        }

        @Override
        public int hashCode() {
            return Objects.hash(across, up, effect, length, Arrays.hashCode(alpha), Arrays.hashCode(shares));
        }

        @Override
        public String toString() {
            return "StepsKey[" + across + "x" + up + ", " + effect + ", " + length + " px]";
        }
    }

    private final List<Picture> pictures;
    private final List<Picture> framePictures;
    // Each picture's tube's effect and length in pixels, how far along it each point's nearest part lies, as shares,
    // and how many steps it is drawn in: none for a picture drawn whole.
    private final Effect[] effects;
    private final float[] lengths;
    private final float[][] shares;
    private final int[] steps;

    private HaloPictures(List<Picture> pictures, List<Picture> framePictures, Effect[] effects, float[] lengths,
        float[][] shares) {
        this.pictures = pictures;
        this.framePictures = framePictures;
        this.effects = effects;
        this.lengths = lengths;
        this.shares = shares;
        this.steps = new int[pictures.size()];
        for (int p = 0; p < steps.length; p++) {
            steps[p] = EffectSteps.count(effects[p], lengths[p]);
        }
    }

    /**
     * A design's glow's pictures at a depth: each group's, by its first tube's effect and length in pixels, those of
     * the design's tubes in its order.
     */
    static HaloPictures of(MeshGlow glow, float at, List<Tube> tubes, float[] lengths) {
        List<Picture> pictures = glow.pictures(at);
        List<Picture> frame = new ArrayList<>();
        Effect[] effects = new Effect[pictures.size()];
        float[] pictureLengths = new float[pictures.size()];
        float[][] shares = new float[pictures.size()][];
        for (int p = 0; p < pictures.size(); p++) {
            int tube = pictures.get(p).tube();
            effects[p] = tubes.get(tube).effect();
            pictureLengths[p] = lengths[tube];
            shares[p] = EffectSteps.count(effects[p], lengths[tube]) > 0 ? glow.shares(p) : null;
            if (glow.pictured(p)) {
                frame.add(pictures.get(p));
            }
        }
        return new HaloPictures(pictures, List.copyOf(frame), effects, pictureLengths, shares);
    }

    /** Every group's picture, in the design's order of their first tube. */
    public List<Picture> pictures() {
        return pictures;
    }

    /** The pictures the frame's own pass draws: those of the tubes lit alike, in the design's order of their first. */
    List<Picture> framePictures() {
        return framePictures;
    }

    /** How many steps a picture, by its place among them, is drawn in: none for one drawn whole. */
    public int steps(int p) {
        return steps[p];
    }

    /**
     * A picture's alpha at a step, by their places, point by point as {@link Picture#alpha} lays them out: its glow as
     * bright as its tube is there at that step, worked out anew each time.
     */
    public byte[] stepAlpha(int p, int step) {
        byte[] whole = pictures.get(p).alpha();
        byte[] alpha = new byte[whole.length];
        for (int point = 0; point < alpha.length; point++) {
            float bright = EffectSteps.brightness(effects[p], step, shares[p][point], lengths[p]);
            alpha[point] = (byte) Math.round((whole[point] & 0xFF) * Math.max(0, Math.min(1, bright)));
        }
        return alpha;
    }

    /** What a picture drawn in steps, by its place, has its steps worked out from. */
    public StepsKey stepsKey(int p) {
        Picture picture = pictures.get(p);
        return new StepsKey(picture.across(), picture.up(), picture.alpha(), effects[p], lengths[p], shares[p]);
    }

    /** The effect of a picture's tube, by the picture's place. */
    public Effect effect(int p) {
        return effects[p];
    }

    /**
     * The step a picture, by its place, is drawn at with its tube at a step ({@link EffectSteps#at}): -1 where it is
     * drawn whole; else that step; none at no step, or at one past its steps, as a step worked out for an older mesh
     * of the sign's may be.
     */
    public OptionalInt drawnAt(int p, int step) {
        if (steps[p] == 0) {
            return OptionalInt.of(-1);
        }
        return step < 0 || step >= steps[p] ? OptionalInt.empty() : OptionalInt.of(step);
    }

    /**
     * The bytes it holds: its pictures' alpha, the frame's included, and for one drawn in steps how far along its tube
     * each point lies; its steps' alpha is held by what draws them, as they are drawn.
     */
    long bytes() {
        long bytes = 0;
        for (int p = 0; p < pictures.size(); p++) {
            long points = pictures.get(p).alpha().length;
            bytes += points + (shares[p] == null ? 0 : Float.BYTES * points);
        }
        return bytes;
    }
}
