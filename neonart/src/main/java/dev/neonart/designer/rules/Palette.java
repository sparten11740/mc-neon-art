package dev.neonart.designer.rules;

import java.util.List;
import java.util.Locale;

/**
 * The designer's neon colors, each by the key its name is translated under: fifteen strong ones, chosen to stay apart
 * lit and unlit, and the only colors the designer offers. A design keeps any color it was saved with, as the codecs
 * take any; the designer just picks none off the palette.
 */
public final class Palette {
    /** A color of the palette: the last part of its name's translation key, and its RGB. */
    public record Swatch(String name, int rgb) {
    }

    /** Every color of the palette, in the order it shows them: warm white, then round the hues from red to rose. */
    public static final List<Swatch> SWATCHES = List.of(
        new Swatch("warm_white", 0xFFD8A8),
        new Swatch("neon_red", 0xFF3A1A),
        new Swatch("orange", 0xFF7A10),
        new Swatch("amber", 0xFFB000),
        new Swatch("lemon", 0xFFE81A),
        new Swatch("lime", 0xA8FF1A),
        new Swatch("green", 0x1AFF5C),
        new Swatch("turquoise", 0x00FFC4),
        new Swatch("cyan", 0x1FE6FF),
        new Swatch("argon_blue", 0x2E6BFF),
        new Swatch("blacklight", 0x6A1BFF),
        new Swatch("purple", 0xB13CFF),
        new Swatch("magenta", 0xFF2BD6),
        new Swatch("pink", 0xFF5CB4),
        new Swatch("rose", 0xFF2D6E));

    /** The color a new design's first tube is drawn in: pink, Neon Art's own light. */
    public static final int FIRST = 0xFF5CB4;

    private Palette() {
    }

    /** Whether a color is one of the palette's. */
    public static boolean has(int rgb) {
        return SWATCHES.stream().anyMatch(swatch -> swatch.rgb() == (rgb & 0xFFFFFF));
    }

    /** A color as the hex the designer shows it in: # and six uppercase digits. */
    public static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }
}
