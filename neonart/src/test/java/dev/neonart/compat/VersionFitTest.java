package dev.neonart.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Which versions of a mod fit the one Neon Art was built against. */
class VersionFitTest {
    /** Built against an alpha: that alpha alone, its build metadata aside. */
    @Test
    void anAlphaFitsOnlyItself() {
        fitting("1.0.0-alpha.1", Map.of("1.0.0-alpha.1", true, "1.0.0-alpha.1+1.21.1-fabric", true,
            "1.0.0-alpha.2", false, "1.0.0-alpha.0", false, "1.0.0", false, "0.9.0", false));
    }

    /** Built against a release: it and later versions up to the next major, its prereleases left out. */
    @Test
    void aReleaseFitsUpToTheNextMajor() {
        fitting("1.2.0", Map.of("1.2.0", true, "1.2.5", true, "1.9.0", true, "1.3.0-alpha.1", true, "1.2.0+build.7",
            true, "1.1.9", false, "1.2.0-rc.1", false, "2.0.0-alpha.1", false, "2.0.0", false));
    }

    /** Built against a 0.x release: up to the next minor. */
    @Test
    void aZeroReleaseFitsUpToTheNextMinor() {
        fitting("0.3.0", Map.of("0.3.0", true, "0.3.7", true, "0.4.0", false, "0.2.9", false, "1.0.0", false));
    }

    /** What is not a version never fits. */
    @Test
    void whatIsNotAVersionNeverFits() {
        fitting("1.2.0", Map.of("", false, "abc", false, "1.x.0", false));
        fitting("", Map.of("1.2.0", false));
    }

    // Each version loaded fitting the version built against, or not, as given.
    private static void fitting(String built, Map<String, Boolean> loaded) {
        loaded.forEach((version, fits) -> assertEquals(fits, VersionFit.fits(built, version), built + ": " + version));
    }
}
