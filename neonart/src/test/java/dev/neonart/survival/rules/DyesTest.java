package dev.neonart.survival.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.designer.rules.Palette;
import dev.neonart.designer.rules.Palette.Swatch;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * The dyes a color costs: each of the palette's swatches the table's, any other color the nearest dye's, each dye
 * nearest itself.
 */
class DyesTest {
    @Test
    void eachSwatchCostsTheTablesDye() {
        Map<String, String> table = Map.ofEntries(Map.entry("warm_white", "white"), Map.entry("neon_red", "red"),
            Map.entry("orange", "orange"), Map.entry("amber", "orange"), Map.entry("lemon", "yellow"),
            Map.entry("lime", "lime"), Map.entry("green", "green"), Map.entry("turquoise", "cyan"),
            Map.entry("cyan", "light_blue"), Map.entry("argon_blue", "blue"), Map.entry("blacklight", "purple"),
            Map.entry("purple", "purple"), Map.entry("magenta", "magenta"), Map.entry("pink", "pink"),
            Map.entry("rose", "red"));
        Map<String, String> costs = Palette.SWATCHES.stream().collect(Collectors.toMap(Swatch::name,
            swatch -> Dyes.of(swatch.rgb()).item()));
        assertEquals(table.keySet(), costs.keySet(), "every swatch in the table");
        table.forEach((swatch, dye) -> assertEquals("minecraft:" + dye + "_dye", costs.get(swatch), swatch));
    }

    /** A sign drawn in the first palette's swatches, as released, gives back the dyes it cost then. */
    @Test
    void theFirstPalettesSwatchesCostWhatTheyDid() {
        Map<Integer, String> released = Map.ofEntries(Map.entry(0xFFE6C4, "white"), Map.entry(0xE6F2FF, "white"),
            Map.entry(0xFF2A2A, "red"), Map.entry(0xFF7A1A, "orange"), Map.entry(0xFFE14D, "yellow"),
            Map.entry(0xB6FF3B, "lime"), Map.entry(0x2DFF6A, "green"), Map.entry(0x5CFFC8, "cyan"),
            Map.entry(0x8FE8FF, "light_blue"), Map.entry(0x2D6BFF, "blue"), Map.entry(0x8A4DFF, "purple"),
            Map.entry(0xB23CFF, "purple"), Map.entry(0xFF6EC7, "pink"), Map.entry(0xFF2D95, "magenta"));
        released.forEach((rgb, dye) -> assertEquals("minecraft:" + dye + "_dye", Dyes.of(rgb).item(),
            Integer.toHexString(rgb)));
    }

    @Test
    void anyOtherColorCostsTheNearestDye() {
        assertEquals("minecraft:lime_dye", Dyes.of(0x00FF00).item());
        assertEquals("minecraft:blue_dye", Dyes.of(0x0000FF).item());
        assertEquals("minecraft:red_dye", Dyes.of(0xFF0000).item());
        assertEquals("minecraft:white_dye", Dyes.of(0xFFFFFF).item());
        assertEquals("minecraft:black_dye", Dyes.of(0x000000).item());
        assertEquals("minecraft:light_gray_dye", Dyes.of(0x808080).item());
        assertEquals("minecraft:brown_dye", Dyes.of(0x8B5A2B).item());
        assertEquals("minecraft:magenta_dye", Dyes.of(0xFF2D96).item(), "a step off hot pink, as the table has it");
    }

    @Test
    void eachDyeIsNearestItself() {
        Dyes.ALL.forEach(dye -> assertEquals(dye, Dyes.nearest(dye.rgb()), dye::item));
        assertEquals(16, Dyes.ALL.size());
    }
}
