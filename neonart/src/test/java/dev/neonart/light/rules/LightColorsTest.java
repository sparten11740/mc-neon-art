package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Colors of light mixed where lights merge: channel by channel, each weighing as much tube as it stands for. */
class LightColorsTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;

    /** Even weights meet halfway in each channel; three to one lean three quarters of the way to the heavier. */
    @Test
    void colorsMixChannelByChannelByWeight() {
        assertEquals(0x800080, LightColors.mixed(0xFF0000, 1, 0x0000FF, 1));
        assertEquals(0xBF0040, LightColors.mixed(0xFF0000, 3, 0x0000FF, 1));
        assertEquals(0x964CCA, LightColors.mixed(PINK, 1, BLUE, 1), "pink and blue, a violet");
    }

    /** A color mixed with itself, or with one that weighs nothing, stays as it is. */
    @Test
    void aColorAloneStaysItsOwn() {
        assertEquals(PINK, LightColors.mixed(PINK, 5, PINK, 2));
        assertEquals(PINK, LightColors.mixed(PINK, 2, BLUE, 0));
        assertEquals(BLUE, LightColors.mixed(PINK, 0, BLUE, 2));
    }
}
