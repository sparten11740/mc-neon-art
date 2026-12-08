package dev.neonart.design.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Each switching says whether a sign is on, powered or not, and a design keeps its own through every change. */
class SwitchingTest {
    @Test
    void eachSwitchingAnswersPowerItsWay() {
        assertTrue(Switching.ALWAYS_ON.on(false));
        assertTrue(Switching.ALWAYS_ON.on(true));
        assertFalse(Switching.ON_WHILE_POWERED.on(false));
        assertTrue(Switching.ON_WHILE_POWERED.on(true));
        assertTrue(Switching.OFF_WHILE_POWERED.on(false));
        assertFalse(Switching.OFF_WHILE_POWERED.on(true));
    }

    @Test
    void aDesignKeepsItsSwitchingThroughEveryChange() {
        Design design = Design.blank(2, 1).withSwitching(Switching.OFF_WHILE_POWERED);
        assertEquals(Switching.ALWAYS_ON, Design.blank(2, 1).switching());
        assertEquals(Switching.OFF_WHILE_POWERED, design.withBacking(Backing.BOARD).switching());
        assertEquals(Switching.OFF_WHILE_POWERED, design.withTube(Tube.open(0xFF0000, List.of(Point.sharp(1, 1),
            Point.sharp(9, 9)))).switching());
        assertEquals(Switching.OFF_WHILE_POWERED, design.resized(3, 2).switching());
    }
}
