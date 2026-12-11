package dev.neonart.designer.rules;

import dev.neonart.design.rules.Timing;
import java.util.Locale;

/**
 * A tube's timing in words: its delay as the designer names it under the mouse, the share of its cycle it sets the tube
 * back, in lowest terms, as 1/4, numbers the same in every language, the words round them translated; and the whole
 * timing as the play tests read it.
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

    /** A timing as the play tests read it: its delay in twelfths and its speed as a design saves it, as 6:fast. */
    public static String reported(Timing timing) {
        return timing.delay() + ":" + timing.speed().name().toLowerCase(Locale.ROOT);
    }
}
