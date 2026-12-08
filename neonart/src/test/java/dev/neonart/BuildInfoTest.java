package dev.neonart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/** What the code reads of its build is what the build compiled against. */
class BuildInfoTest {
    /** The Luminel API read back is the build's luminel_api_version, as generateBuildInfo wrote it. */
    @Test
    void theLuminelApiReadIsTheOneBuiltAgainst() {
        String built = System.getProperty("neonart.luminelApi", "");
        assertFalse(built.isEmpty(), "the build passes the tests its luminel_api_version");
        assertEquals(built, BuildInfo.luminelApi());
    }
}
