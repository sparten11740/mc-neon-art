package dev.neonart.survival.rules;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The game's 16 dyes, and the dye a tube's color costs in survival (docs/backlog/19-survival-bill.md): for each of the
 * designer palette's swatches the dye a fixed table names, and for any other color the dye whose color is nearest, by
 * a weighted distance in RGB that leans on red where colors are red and on blue where they are blue (the "redmean"
 * distance). The table and the dyes' colors stay as released: a change would give back by the new table, a sign paid
 * in pink dye returning magenta.
 */
public final class Dyes {
    /** A dye, by its item's name, and the color the game gives it. */
    public record Dye(String item, int rgb) {
    }

    /** The 16 dyes, in the game's order. */
    public static final List<Dye> ALL = List.of(dye("white", 0xF9FFFE), dye("orange", 0xF9801D),
        dye("magenta", 0xC74EBD), dye("light_blue", 0x3AB3DA), dye("yellow", 0xFED83D), dye("lime", 0x80C71F),
        dye("pink", 0xF38BAA), dye("gray", 0x474F52), dye("light_gray", 0x9D9D97), dye("cyan", 0x169C9C),
        dye("purple", 0x8932B8), dye("blue", 0x3C44AA), dye("brown", 0x835432), dye("green", 0x5E7C16),
        dye("red", 0xB02E26), dye("black", 0x1D1D21));

    // The palette's swatches, by their colors, and the dye each costs, as a dyer would match it: warm white white,
    // amber orange as the deeper of the two, turquoise cyan and cyan light blue, rose red, pink pink, and blacklight
    // purple. The first palette's swatches stay too, as released, so a sign drawn in one gives back what it cost: the
    // two whites white, mint cyan, hot pink the vivid magenta, and the violets purple.
    private static final Map<Integer, String> SWATCHES = Map.ofEntries(Map.entry(0xFFD8A8, "white"),
        Map.entry(0xFF3A1A, "red"), Map.entry(0xFF7A10, "orange"), Map.entry(0xFFB000, "orange"),
        Map.entry(0xFFE81A, "yellow"), Map.entry(0xA8FF1A, "lime"), Map.entry(0x1AFF5C, "green"),
        Map.entry(0x00FFC4, "cyan"), Map.entry(0x1FE6FF, "light_blue"), Map.entry(0x2E6BFF, "blue"),
        Map.entry(0x6A1BFF, "purple"), Map.entry(0xB13CFF, "purple"), Map.entry(0xFF2BD6, "magenta"),
        Map.entry(0xFF5CB4, "pink"), Map.entry(0xFF2D6E, "red"),
        Map.entry(0xFFE6C4, "white"), Map.entry(0xE6F2FF, "white"), Map.entry(0xFF2A2A, "red"),
        Map.entry(0xFF7A1A, "orange"), Map.entry(0xFFE14D, "yellow"), Map.entry(0xB6FF3B, "lime"),
        Map.entry(0x2DFF6A, "green"), Map.entry(0x5CFFC8, "cyan"), Map.entry(0x8FE8FF, "light_blue"),
        Map.entry(0x2D6BFF, "blue"), Map.entry(0x8A4DFF, "purple"), Map.entry(0xB23CFF, "purple"),
        Map.entry(0xFF6EC7, "pink"), Map.entry(0xFF2D95, "magenta"));

    private Dyes() {
    }

    /** The dye a color costs: the table's for a swatch's, else the nearest. */
    public static Dye of(int rgb) {
        String swatch = SWATCHES.get(rgb & 0xFFFFFF);
        if (swatch != null) {
            return ALL.stream().filter(dye -> dye.item().equals("minecraft:" + swatch + "_dye")).findFirst()
                .orElseThrow();
        }
        return nearest(rgb);
    }

    /** The dye whose color is nearest a color's, the first in the game's order where two are as near. */
    public static Dye nearest(int rgb) {
        return ALL.stream().min(Comparator.comparingDouble(dye -> distance(rgb, dye.rgb()))).orElseThrow();
    }

    // The redmean distance between two colors, squared: each channel's difference weighed by how red the two are.
    private static double distance(int a, int b) {
        int redA = a >> 16 & 0xFF;
        int redB = b >> 16 & 0xFF;
        double red = (redA + redB) / 2.0;
        int dr = redA - redB;
        int dg = (a >> 8 & 0xFF) - (b >> 8 & 0xFF);
        int db = (a & 0xFF) - (b & 0xFF);
        return (2 + red / 256) * dr * dr + 4 * dg * dg + (2 + (255 - red) / 256) * db * db;
    }

    private static Dye dye(String color, int rgb) {
        return new Dye("minecraft:" + color + "_dye", rgb);
    }
}
