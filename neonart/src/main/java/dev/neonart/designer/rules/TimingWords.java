package dev.neonart.designer.rules;

import dev.neonart.design.rules.Timing;

/**
 * A tube's delay as the designer names it under the mouse: the share of its cycle it sets the tube back, in lowest
 * terms, as 1/4; numbers the same in every language, the words round them translated.
 */
public final class TimingWords {
    private TimingWords() {
    }

    /** A delay, in twelfths of a cycle, as the share it is in lowest terms: 0, 1/12, 1/6, 1/4 and so on. */
    public static String share(int twelfths) {
        if (twelfths == 0) {
            return "0";
        }
        int common = Timing.STEPS;
        for (int rest = twelfths; rest != 0;) {
            int next = common % rest;
            common = rest;
            rest = next;
        }
        return twelfths / common + "/" + Timing.STEPS / common;
    }
}
