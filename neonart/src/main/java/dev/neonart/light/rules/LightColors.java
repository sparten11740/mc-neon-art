package dev.neonart.light.rules;

/**
 * The colors of a sign's lights, as RGB, mixed where lights of two colors merge: channel by channel, each weighing as
 * much as the tube it stands for, as Luminel's lights add their colors on a surface (its default renderer adds each
 * light's channels from 0 to 1 as given), so one light lights a surface as the two it stands for would.
 */
public final class LightColors {
    private LightColors() {
    }

    /**
     * Two colors of light mixed, each weighing as much as given: the one where the two are the same or the other
     * weighs nothing, the other where the one does.
     */
    public static int mixed(int one, double oneWeight, int other, double otherWeight) {
        if (one == other || otherWeight <= 0) {
            return one;
        }
        if (oneWeight <= 0) {
            return other;
        }
        double share = otherWeight / (oneWeight + otherWeight);
        int mixed = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = one >> shift & 0xFF;
            int to = other >> shift & 0xFF;
            mixed |= (int) Math.round(from + (to - from) * share) << shift;
        }
        return mixed;
    }
}
