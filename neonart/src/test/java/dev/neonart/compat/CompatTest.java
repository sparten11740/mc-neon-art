package dev.neonart.compat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** An integration is worked with only where the version of its mod loaded fits the one it was built against. */
class CompatTest {
    /** Built against Luminel's first alpha: that alpha is worked with, the next is left be, and any is without one. */
    @Test
    void anIntegrationWorksWithTheVersionItWasBuiltForAlone() {
        assertTrue(Compat.worksWith("luminel", "1.0.0-alpha.1", "1.0.0-alpha.1"), "the alpha built for");
        assertFalse(Compat.worksWith("luminel", "1.0.0-alpha.1", "1.0.0-alpha.2"), "the next alpha, left be");
        assertTrue(Compat.worksWith("blockpilot", null, "0.3.0"), "any version, where none is built for");
        assertFalse(Compat.worksWith("luminel", "", "1.0.0-alpha.1"), "none, where the build left the version out");
    }
}
