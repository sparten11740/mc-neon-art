package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Timing;
import dev.neonart.designer.rules.ChromeIcons.Icon;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.shapes.rules.Frames;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * The chrome's icons: each a glyph of nine by nine, every one its own; painted in a cell a texel larger, in a label's
 * color, a selected label's spark or a disabled one's, an ink shadow a texel down and right of each lit texel where
 * the glyph leaves it, clear elsewhere.
 */
class ChromeIconsTest {
    private final ChromeIcons icons = ChromeIcons.of();

    private int at(int x, int y) {
        return icons.pixels()[y * icons.width() + x];
    }

    @Test
    void eachGlyphIsNineByNineAndEveryOneItsOwn() {
        Set<String> seen = new HashSet<>();
        for (Icon icon : Icon.values()) {
            assertEquals(ChromeIcons.GLYPH, icon.rows().size(), icon.name());
            assertTrue(icon.rows().stream().allMatch(row -> row.length() == ChromeIcons.GLYPH
                && row.chars().allMatch(c -> c == 'X' || c == '.')), icon.name());
            assertTrue(seen.add(String.join("", icon.rows())), icon + " is like another");
        }
    }

    /** Each effect shows an icon of its own, none another control's. */
    @Test
    void eachEffectHasItsOwnIcon() {
        Set<Icon> shown = new HashSet<>();
        for (Effect effect : Effect.values()) {
            assertTrue(shown.add(ChromeIcons.of(effect)), effect + " shares an icon");
        }
        assertFalse(shown.contains(Icon.THIN) || shown.contains(Icon.SMALLER));
    }

    /**
     * Each delay shows a dial of its own, none empty but no delay's, each lit wherever the one a twelfth shorter is and
     * more; each speed a gauge of its own.
     */
    @Test
    void eachDelayFillsItsDialFurtherThanTheOneBeforeAndEachSpeedHasItsOwnGauge() {
        for (int twelfths = 1; twelfths < Timing.STEPS; twelfths++) {
            Icon shorter = ChromeIcons.delay(twelfths - 1);
            Icon longer = ChromeIcons.delay(twelfths);
            assertTrue(lit(longer) > lit(shorter), twelfths + " twelfths fill more");
            assertLitWherever(shorter, longer);
        }
        assertEquals(Speed.values().length, Arrays.stream(Speed.values()).map(ChromeIcons::of).distinct().count());
    }

    private static void assertLitWherever(Icon shorter, Icon longer) {
        for (int y = 0; y < ChromeIcons.GLYPH; y++) {
            for (int x = 0; x < ChromeIcons.GLYPH; x++) {
                assertTrue(!shorter.lit(x, y) || longer.lit(x, y), longer + " keeps " + shorter + "'s " + x + "," + y);
            }
        }
    }

    private static long lit(Icon icon) {
        return icon.rows().stream().mapToLong(row -> row.chars().filter(c -> c == 'X').count()).sum();
    }

    /**
     * What each icon draws, its glyph and its shadow, measured on the picture: as many clear rows of its cell above it
     * as below, so centered in a button it stands in the middle exactly; as many columns left as right, or, where its
     * ink is an even number of units wide and the units can't split evenly, one more on its right.
     */
    @Test
    void everyIconsInkStandsInItsCellsMiddle() {
        for (Icon icon : Icon.values()) {
            int[] ink = ink(ChromeIcons.u(icon));
            assertEquals(ink[1], ChromeIcons.CELL - 1 - ink[3], icon + "'s rows clear above it and below");
            int over = (ChromeIcons.CELL - (ink[2] - ink[0] + 1)) % 2;
            assertEquals(ink[0] + over, ChromeIcons.CELL - 1 - ink[2], icon + "'s columns clear left of it and right");
        }
    }

    /** Each lettering style shows a sample letter of its own, neither the text tool's T. */
    @Test
    void eachLetteringStyleHasItsOwnSampleLetter() {
        Set<Icon> shown = Arrays.stream(Lettering.Style.values()).map(ChromeIcons::of).collect(Collectors.toSet());
        assertEquals(Lettering.Style.values().length, shown.size());
        assertFalse(shown.contains(Icon.TEXT));
    }

    /** Each way of answering redstone shows a torch of its own. */
    @Test
    void eachRedstoneModeHasItsOwnTorch() {
        assertEquals(Switching.values().length,
            Arrays.stream(Switching.values()).map(ChromeIcons::of).distinct().count());
    }

    /** Each frame's style shows an outline of its own, none the board's, nor the ring struck through for no frame. */
    @Test
    void eachFrameHasItsOwnOutline() {
        Set<List<String>> shown = Arrays.stream(Frames.Style.values()).map(ChromeIcons::of).map(Icon::rows)
            .collect(Collectors.toSet());
        assertEquals(Frames.Style.values().length, shown.size());
        assertFalse(shown.contains(Icon.BOARD.rows()), "the board's");
        assertFalse(shown.contains(Icon.NO_FRAME.rows()), "no frame's");
    }

    // The first and last columns and rows of a cell, from its left, that the idle row's picture draws in: x0, y0, x1,
    // y1.
    private int[] ink(int left) {
        int[] drawn = IntStream.range(0, ChromeIcons.CELL * ChromeIcons.CELL)
            .filter(i -> at(left + i % ChromeIcons.CELL, i / ChromeIcons.CELL) != 0).toArray();
        IntSummaryStatistics across = Arrays.stream(drawn).map(i -> i % ChromeIcons.CELL).summaryStatistics();
        IntSummaryStatistics down = Arrays.stream(drawn).map(i -> i / ChromeIcons.CELL).summaryStatistics();
        return new int[] {across.getMin(), down.getMin(), across.getMax(), down.getMax()};
    }

    @Test
    void anIconIsInItsStatesTintWithAnInkShadowDownAndRight() {
        int left = ChromeIcons.u(Icon.TEXT);
        // The T's bar stands on its top row.
        assertEquals(Chrome.TEXT, at(left, ChromeIcons.v(Chrome.State.IDLE)), "the T's top left, a label's color");
        assertEquals(Chrome.TEXT, at(left, ChromeIcons.v(Chrome.State.HOVER)), "the same under the mouse");
        assertEquals(Chrome.SPARK, at(left, ChromeIcons.v(Chrome.State.SELECTED)), "spark when selected");
        assertEquals(Chrome.DISABLED, at(left, ChromeIcons.v(Chrome.State.DISABLED)));
        assertEquals(0, at(left, ChromeIcons.CELL - 1), "the cell's last row clear under the T's left");
        assertEquals(Chrome.INK, at(left + 1, 2), "its shadow, where the glyph leaves the texel");
        assertEquals(Chrome.INK, at(left + 9, 2), "past the glyph, in the cell's last column");
        assertEquals(0, at(left + 2, 3), "clear where neither is");
        assertNotEquals(Chrome.INK, at(left + 4, 1), "the glyph over the shadow of the texel up and left");
    }

    @Test
    void theCellsTileThePicture() {
        assertEquals(Icon.values().length * ChromeIcons.CELL, icons.width());
        assertEquals(3 * ChromeIcons.CELL, icons.height());
        assertEquals(icons.width() * icons.height(), icons.pixels().length);
        assertEquals(2 * ChromeIcons.CELL, ChromeIcons.v(Chrome.State.DISABLED));
    }
}
