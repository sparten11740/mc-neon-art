package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.designer.rules.ChromeIcons.Icon;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The chrome's icons: each a glyph of nine by nine, every one its own; painted in a cell a texel larger, in a label's
 * color, a selected control's light or a disabled one's, an ink shadow a texel down and right of each lit texel where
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

    @Test
    void anIconIsInItsStatesTintWithAnInkShadowDownAndRight() {
        int left = ChromeIcons.u(Icon.TEXT);
        assertEquals(Chrome.TEXT, at(left, ChromeIcons.v(Chrome.State.IDLE)), "the T's top left, a label's color");
        assertEquals(Chrome.TEXT, at(left, ChromeIcons.v(Chrome.State.HOVER)), "the same under the mouse");
        assertEquals(Chrome.LIGHT, at(left, ChromeIcons.v(Chrome.State.SELECTED)), "the mod's light when selected");
        assertEquals(Chrome.DISABLED, at(left, ChromeIcons.v(Chrome.State.DISABLED)));
        assertEquals(Chrome.INK, at(left + 1, 1), "its shadow, where the glyph leaves the texel");
        assertEquals(Chrome.INK, at(left + 9, 1), "past the glyph, in the cell's last column");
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
