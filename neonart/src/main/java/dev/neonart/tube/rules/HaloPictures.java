package dev.neonart.tube.rules;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.EffectSteps;
import dev.neonart.tube.rules.TubeMesh.Picture;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * A design's glow as pictures for its halo drawn over a light renderer's light, every group's glow one, so the halo
 * takes a quad for each rectangle of a picture rather than one for each cell of its grid: the pictures of the tubes lit
 * alike, which the frame's own pass draws too ({@link #framePictures}), and one for each other tube, drawn at its
 * brightness where its effect is alike all along it (flicker), else in steps of its cycle (chase, write-on:
 * {@link EffectSteps}), each step's picture its glow point by point as bright as its tube is there at that step, made
 * the first time it is asked for and kept, and counted in its bytes from the start, so a mesh weighs the same as its
 * steps are made. Steps are asked for on the render thread only.
 */
public final class HaloPictures {
    private final List<Picture> pictures;
    private final List<Picture> framePictures;
    // Each picture's tube's effect and length in pixels, how far along it each point's nearest part lies, as shares,
    // and its steps made so far: none for a picture drawn whole.
    private final Effect[] effects;
    private final float[] lengths;
    private final float[][] shares;
    private final Picture[][] steps;
    // Whether each step made so far is clear, no point of it glowing, so none is drawn.
    private final boolean[][] clear;

    private HaloPictures(List<Picture> pictures, List<Picture> framePictures, Effect[] effects, float[] lengths,
        float[][] shares) {
        this.pictures = pictures;
        this.framePictures = framePictures;
        this.effects = effects;
        this.lengths = lengths;
        this.shares = shares;
        this.steps = new Picture[pictures.size()][];
        this.clear = new boolean[pictures.size()][];
        for (int p = 0; p < steps.length; p++) {
            steps[p] = new Picture[EffectSteps.count(effects[p], lengths[p])];
            clear[p] = new boolean[steps[p].length];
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
        return steps[p].length;
    }

    /** A picture's step, by their places: its glow as bright as its tube is at that step, made the first time. */
    public Picture step(int p, int step) {
        Picture made = steps[p][step];
        if (made == null) {
            made = stepped(p, step);
            steps[p][step] = made;
            clear[p][step] = isClear(made);
        }
        return made;
    }

    /**
     * What a picture, by its place, is drawn on with its tube at a step ({@link EffectSteps#at}): itself where it is
     * drawn whole; else its step's picture; none at no step, at one past its steps, as a step worked out for an older
     * mesh of the sign's may be, or where the step's picture is clear.
     */
    @Nullable
    public Picture drawnAt(int p, int step) {
        if (steps[p].length == 0) {
            return pictures.get(p);
        }
        if (step < 0 || step >= steps[p].length) {
            return null;
        }
        Picture made = step(p, step);
        return clear[p][step] ? null : made;
    }

    /**
     * The bytes it holds: its pictures' alpha, the frame's included, and for one drawn in steps each step's, made or
     * not, and how far along its tube each point lies.
     */
    long bytes() {
        long bytes = 0;
        for (int p = 0; p < pictures.size(); p++) {
            long points = pictures.get(p).alpha().length;
            bytes += points * (1 + steps[p].length);
            bytes += shares[p] == null ? 0 : Float.BYTES * points;
        }
        return bytes;
    }

    // Whether no point of a picture glows.
    private static boolean isClear(Picture picture) {
        for (byte alpha : picture.alpha()) {
            if (alpha != 0) {
                return false;
            }
        }
        return true;
    }

    // A picture's glow at a step: each point's alpha scaled by how bright its tube is at its nearest part.
    private Picture stepped(int p, int step) {
        Picture whole = pictures.get(p);
        byte[] alpha = new byte[whole.alpha().length];
        for (int point = 0; point < alpha.length; point++) {
            float bright = EffectSteps.brightness(effects[p], step, shares[p][point], lengths[p]);
            alpha[point] = (byte) Math.round((whole.alpha()[point] & 0xFF) * Math.max(0, Math.min(1, bright)));
        }
        return new Picture(whole.tube(), whole.color(), whole.left(), whole.bottom(), whole.step(), whole.across(),
            whole.up(), alpha, whole.at());
    }
}
