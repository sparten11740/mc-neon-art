package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The designer's neon colors, sixteen of them each named once, and colors given by hex. */
class PaletteTest {
    @Test
    void sixteenColorsEachNamedOnce() {
        assertEquals(16, Palette.SWATCHES.size());
        assertEquals(16, Palette.SWATCHES.stream().map(Palette.Swatch::name).collect(Collectors.toSet()).size());
        assertTrue(Palette.SWATCHES.stream().allMatch(swatch -> (swatch.rgb() & 0xFFFFFF) == swatch.rgb()));
    }

    @Test
    void hexIsReadWithOrWithoutItsHashInEitherCase() {
        assertEquals(OptionalInt.of(0xFF2D95), Palette.parseHex("#ff2d95"));
        assertEquals(OptionalInt.of(0xFF2D95), Palette.parseHex(" FF2D95 "));
        assertEquals(OptionalInt.empty(), Palette.parseHex("#ff2d9"));
        assertEquals(OptionalInt.empty(), Palette.parseHex("ff2d9g"));
        assertEquals(OptionalInt.empty(), Palette.parseHex("+ff2d95"));
        assertEquals("#FF2D95", Palette.hex(0xFF2D95));
        assertEquals("#00000A", Palette.hex(10));
    }
}
