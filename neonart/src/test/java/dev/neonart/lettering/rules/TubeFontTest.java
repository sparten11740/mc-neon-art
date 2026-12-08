package dev.neonart.lettering.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.lettering.rules.TubeFont.Glyph;
import dev.neonart.shapes.rules.Strokes.Key;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The Tube style: every character listed has a glyph of at most 4 strokes on the 4 by 6 grid in half steps, as wide as
 * its rightmost key point; lowercase is set as the capitals and "<3" as the heart; a character not in the style is left
 * out of a line, and a line holding one, or a "<" beginning no heart, may not be typed.
 */
class TubeFontTest {
    private static final String LISTED = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789&!?.,'\"-+#@$%:/()*♥";

    @Test
    void everyCharacterListedHasAGlyphOfAtMostFourStrokesOnTheGrid() {
        for (int codePoint : LISTED.codePoints().toArray()) {
            String name = Character.toString(codePoint);
            Glyph glyph = TubeFont.glyph(codePoint).orElseThrow(() -> new AssertionError(name + " has no glyph"));
            List<Key> keys = glyph.strokes().stream().flatMap(stroke -> stroke.keys().stream()).toList();
            int strokes = glyph.strokes().size();
            assertTrue(strokes >= 1 && strokes <= 4, name + " of " + strokes + " strokes");
            assertTrue(keys.stream().allMatch(TubeFontTest::onGrid), name + " off the grid");
            assertEquals(keys.stream().mapToInt(Key::x).max().orElseThrow(), glyph.width(), name + "'s width");
        }
        assertEquals(55, LISTED.codePoints().count(), "26 capitals, 10 figures, 18 marks and a heart");
    }

    // Whether a key point lies on the grid: 8 across, 10 for the widest, from 2 below the baseline to 2 over the
    // capitals.
    private static boolean onGrid(Key key) {
        return key.x() >= 0 && key.x() <= 10 && key.y() >= -2 && key.y() <= TubeFont.CAP + 2;
    }

    @Test
    void lowercaseIsSetAsTheCapitalsAndLessThanThreeAsTheHeart() {
        assertEquals(TubeFont.glyphs("OPEN"), TubeFont.glyphs("open"));
        assertEquals(TubeFont.glyphs("I ♥ NY"), TubeFont.glyphs("i <3 ny"));
        assertEquals(TubeFont.SPACE, TubeFont.glyph(' ').orElseThrow().width());
        assertTrue(TubeFont.glyph(' ').orElseThrow().strokes().isEmpty(), "a space sets no tube");
    }

    @Test
    void aCharacterNotInTheStyleIsLeftOutAndMayNotBeTyped() {
        assertEquals(Optional.empty(), TubeFont.glyph('é'));
        assertEquals(TubeFont.glyphs("CAFE"), TubeFont.glyphs("CAFÉE"), "the accented E left out");
        assertTrue(TubeFont.typable("Joe's <3 & co."));
        assertTrue(TubeFont.typable("I <"), "a heart being typed");
        assertFalse(TubeFont.typable("A<B"), "a < beginning no heart");
        assertEquals("Cafe <3", TubeFont.typed("Caf\u00e9e <3"), "what the style hasn't taken out, the rest kept");
        assertEquals("AB <", TubeFont.typed("A<B_ <"), "a < kept only for a heart, begun or being typed");
        assertFalse(TubeFont.typable("café"));
        assertFalse(TubeFont.typable("a_b"));
    }
}
