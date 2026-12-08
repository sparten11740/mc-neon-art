package dev.neonart.shapes.rules;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** The shapes panel's words: every shape has a name for the hint to say, and the panel's button and hint theirs. */
class ShapeNamesTest {
    private static final String KEY = "\"neonart.designer.";

    @Test
    void everyShapeHasANameInTheLangFile() throws IOException {
        String lang = lang();
        for (Shape shape : Shape.values()) {
            String key = KEY + "shape." + shape.name().toLowerCase(Locale.ROOT) + "\"";
            assertTrue(lang.contains(key), key + " missing");
        }
        assertTrue(lang.contains(KEY + "shapes\""), "the panel's button");
        assertTrue(lang.contains(KEY + "hint.shape\""), "the shape tool's hint");
    }

    // The lang file the game reads, as the build put it on the class path.
    private static String lang() throws IOException {
        try (InputStream in = ShapeNamesTest.class.getResourceAsStream("/assets/neonart/lang/en_us.json")) {
            assertTrue(in != null, "no lang file on the class path");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
