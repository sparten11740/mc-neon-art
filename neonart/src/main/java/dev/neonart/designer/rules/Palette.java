package dev.neonart.designer.rules;

import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

/** The designer's neon colors, each by the key its name is translated under, and colors given by hex. */
public final class Palette {
    /** A color of the palette: the last part of its name's translation key, and its RGB. */
    public record Swatch(String name, int rgb) {
    }

    /** Every color of the palette, in the order it shows them. */
    public static final List<Swatch> SWATCHES = List.of(
        new Swatch("warm_white", 0xFFE6C4),
        new Swatch("cool_white", 0xE6F2FF),
        new Swatch("red", 0xFF2A2A),
        new Swatch("orange", 0xFF7A1A),
        new Swatch("amber", 0xFFB000),
        new Swatch("yellow", 0xFFE14D),
        new Swatch("lime", 0xB6FF3B),
        new Swatch("green", 0x2DFF6A),
        new Swatch("mint", 0x5CFFC8),
        new Swatch("ice_blue", 0x8FE8FF),
        new Swatch("blue", 0x2D6BFF),
        new Swatch("violet", 0x8A4DFF),
        new Swatch("purple", 0xB23CFF),
        new Swatch("pink", 0xFF6EC7),
        new Swatch("hot_pink", 0xFF2D95),
        new Swatch("uv", 0x6A1BFF));

    /** The color a new design's first tube is drawn in: warm white. */
    public static final int FIRST = SWATCHES.get(0).rgb();

    private Palette() {
    }

    /** A color as six hex digits, with or without a leading #, either case; nothing for anything else. */
    public static OptionalInt parseHex(String text) {
        String digits = text.strip().toLowerCase(Locale.ROOT);
        if (digits.startsWith("#")) {
            digits = digits.substring(1);
        }
        if (!digits.matches("[0-9a-f]{6}")) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(Integer.parseInt(digits, 16));
    }

    /** A color as the hex the designer shows it in: # and six uppercase digits. */
    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }
}
