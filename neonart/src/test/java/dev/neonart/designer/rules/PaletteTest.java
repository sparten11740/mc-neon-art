package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The designer's neon colors, fifteen of them each named once, pink first drawn, and colors as hex. */
class PaletteTest {
    @Test
    void fifteenColorsEachNamedOncePinkFirstDrawn() {
        assertEquals(15, Palette.SWATCHES.size());
        assertEquals(15, Palette.SWATCHES.stream().map(Palette.Swatch::name).collect(Collectors.toSet()).size());
        assertEquals(15, Palette.SWATCHES.stream().map(Palette.Swatch::rgb).collect(Collectors.toSet()).size());
        assertTrue(Palette.SWATCHES.stream().allMatch(swatch -> (swatch.rgb() & 0xFFFFFF) == swatch.rgb()));
        assertTrue(Palette.has(Palette.FIRST));
        assertEquals("pink", Palette.SWATCHES.stream().filter(swatch -> swatch.rgb() == Palette.FIRST).findFirst()
            .orElseThrow().name());
    }

    @Test
    void aColorIsThePalettesOrNot() {
        assertTrue(Palette.has(0xFF2D6E));
        assertTrue(Palette.has(0xFFFF2D6E), "whatever its top byte");
        assertFalse(Palette.has(0xFF2D95), "the old hot pink");
        assertEquals("#FF2D95", Palette.hex(0xFF2D95));
        assertEquals("#00000A", Palette.hex(10));
    }
}
