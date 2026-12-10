package dev.neonart.lettering.rules;

import dev.neonart.shapes.rules.Strokes;
import dev.neonart.shapes.rules.Strokes.Stroke;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Tube style of neon lettering (F07): rounded single-line capitals, figures and marks, as a neon bender bends them.
 * Each glyph is a few strokes, written as {@link Strokes} are, on the 4 by 6 grid in half steps: 8 across and
 * {@link #CAP} up from the baseline, a descender reaching 2 below it, a mark above the capitals 2 over them. A glyph
 * is as wide as its rightmost key point and spaced from the next by {@link #GAP}; a space is {@link #SPACE} wide.
 * Where a diagonal meets the cap line or the baseline it turns along it for a step or two, as a bender's tight bend
 * does, rather than coming to a point: a hung sign bends a point round and it would fall short of the line, or
 * stand past it once pushed out. Lowercase is set as the capitals, and "&lt;3" as the heart.
 */
public final class TubeFont {
    /** The capitals' height on the grid. */
    public static final int CAP = 12;
    /** The room between a glyph and the next, on the grid. */
    public static final int GAP = 3;
    /** A space's width, on the grid. */
    public static final int SPACE = 4;
    /** The heart's code point. */
    public static final int HEART = 0x2665;
    private static final Glyph BLANK = new Glyph(List.of(), SPACE);
    private static final Map<Integer, Glyph> GLYPHS = Map.ofEntries(
        entry('A', "o 0,0 0,8 1,11~ 4,12~ 7,11~ 8,8 8,0 / o 0,5 8,5"),
        entry('B', "o 0,0 0,12 5,12 7,11~ 8,9~ 7,7~ 5,6 0,6 / o 5,6 7,5~ 8,3~ 7,1~ 5,0 0,0"),
        entry('C', "o 8,10 7,11~ 4,12~ 1,11~ 0,8~ 0,4~ 1,1~ 4,0~ 7,1~ 8,2"),
        entry('D', "c 0,0 0,12 4,12 7,11~ 8,8~ 8,4~ 7,1~ 4,0"),
        entry('E', "o 8,12 0,12 0,0 8,0 / o 0,6 6,6"),
        entry('F', "o 8,12 0,12 0,0 / o 0,6 6,6"),
        entry('G', "o 8,10 7,11~ 4,12~ 1,11~ 0,8~ 0,4~ 1,1~ 4,0~ 7,1~ 8,4 8,6 4,6"),
        entry('H', "o 0,0 0,12 / o 8,0 8,12 / o 0,6 8,6"),
        entry('I', "o 0,0 0,12"),
        entry('J', "o 8,12 8,4 7,1~ 4,0~ 1,1~ 0,3"),
        entry('K', "o 0,0 0,12 / o 8,12 1,6 8,0"),
        entry('L', "o 0,12 0,0 8,0"),
        entry('M', "o 0,0 0,12 1,12 5,5 9,12 10,12 10,0"),
        entry('N', "o 0,0 0,12 1,12 7,0 8,0 8,12"),
        entry('O', "c 4,12~ 7,11~ 8,8~ 8,4~ 7,1~ 4,0~ 1,1~ 0,4~ 0,8~ 1,11~"),
        entry('P', "o 0,0 0,12 5,12 7,11~ 8,9~ 7,7~ 5,6 0,6"),
        entry('Q', "c 4,12~ 7,11~ 8,8~ 8,4~ 7,1~ 4,0~ 1,1~ 0,4~ 0,8~ 1,11~ / o 5,3 8,0"),
        entry('R', "o 0,0 0,12 5,12 7,11~ 8,9~ 7,7~ 5,6 0,6 / o 4,6 8,0"),
        entry('S', "o 8,10 7,11~ 4,12~ 1,11~ 0,9~ 1,7~ 4,6~ 7,5~ 8,3~ 7,1~ 4,0~ 1,1~ 0,2"),
        entry('T', "o 0,12 8,12 / o 4,12 4,0"),
        entry('U', "o 0,12 0,4 1,1~ 4,0~ 7,1~ 8,4 8,12"),
        entry('V', "o 0,12 3,0 5,0 8,12"),
        entry('W', "o 0,12 1,0 3,0 5,8 7,0 9,0 10,12"),
        entry('X', "o 0,12 8,0 / o 0,0 8,12"),
        entry('Y', "o 0,12 4,6 8,12 / o 4,6 4,0"),
        entry('Z', "o 0,12 8,12 0,0 8,0"),
        entry('0', "c 3,12~ 5,11~ 6,8~ 6,4~ 5,1~ 3,0~ 1,1~ 0,4~ 0,8~ 1,11~"),
        entry('1', "o 0,9 2,12 3,12 3,0"),
        entry('2', "o 0,10 1,11~ 4,12~ 7,11~ 8,9~ 7,7~ 0,0 8,0"),
        entry('3', "o 0,10 1,11~ 4,12~ 7,11~ 8,9~ 7,7~ 4,6 7,5~ 8,3~ 7,1~ 4,0~ 1,1~ 0,2"),
        entry('4', "o 6,0 6,12 4,12 0,4 8,4"),
        entry('5', "o 8,12 1,12 0,7 4,8~ 7,7~ 8,4~ 7,1~ 4,0~ 1,1~ 0,2"),
        entry('6', "o 7,11 4,12~ 1,10~ 0,6~ 0,3~ 1,1~ 4,0~ 7,1~ 8,3~ 7,6~ 4,7~ 1,6~ 0,4"),
        entry('7', "o 0,12 8,12 3,0"),
        entry('8', "c 4,12~ 6,11~ 7,9~ 6,7~ 2,5~ 0,3~ 1,1~ 4,0~ 7,1~ 8,3~ 6,5~ 2,7~ 1,9~ 2,11~"),
        entry('9', "o 1,1 4,0~ 7,2~ 8,6~ 8,9~ 7,11~ 4,12~ 1,11~ 0,9~ 1,6~ 4,5~ 7,6~ 8,8"),
        entry('&', "o 8,0 2,10~ 4,12~ 6,10~ 1,5~ 0,2~ 3,0~ 6,2~ 8,4"),
        entry('!', "o 0,12 0,4 / o 0,1 0,0"),
        entry('?', "o 0,10 1,11~ 4,12~ 7,11~ 8,9~ 7,7~ 4,5 4,3 / o 4,1 4,0"),
        entry('.', "o 0,1 0,0"),
        entry(',', "o 1,1 1,0 0,-2"),
        entry('\'', "o 0,12 0,9"),
        entry('"', "o 0,12 0,9 / o 3,12 3,9"),
        entry('-', "o 0,6 6,6"),
        entry('+', "o 0,6 8,6 / o 4,2 4,10"),
        entry('#', "o 2,0 3,12 / o 5,0 6,12 / o 0,4 8,4 / o 0,8 8,8"),
        entry('@', "o 6,8 6,4 7,3~ 8,5~ 8,8~ 7,10~ 4,12~ 1,10~ 0,6~ 1,2~ 3,0 6,0 / c 3,8~ 5,6~ 3,4~ 1,6~"),
        entry('$', "o 8,10 7,11~ 4,12~ 1,11~ 0,9~ 1,7~ 4,6~ 7,5~ 8,3~ 7,1~ 4,0~ 1,1~ 0,2 / o 4,14 4,-2"),
        entry('%', "o 0,0 8,12 / c 1,12~ 2,11~ 1,10~ 0,11~ / c 7,2~ 8,1~ 7,0~ 6,1~"),
        entry(':', "o 0,9 0,8 / o 0,4 0,3"),
        entry('/', "o 0,0 6,12"),
        entry('(', "o 3,12 1,10~ 0,6~ 1,2~ 3,0"),
        entry(')', "o 0,12 2,10~ 3,6~ 2,2~ 0,0"),
        entry('*', "o 3,6 3,12 / o 0,11 6,7 / o 0,7 6,11"),
        entry(HEART, "c 3,0 0,6~ 2,10~ 4,8 6,10~ 8,6~ 5,0"));

    private TubeFont() {
    }

    /** A glyph: its strokes, and its width on the grid. */
    public record Glyph(List<Stroke> strokes, int width) {
        public Glyph {
            strokes = List.copyOf(strokes);
        }
    }

    private static Map.Entry<Integer, Glyph> entry(int codePoint, String strokes) {
        List<Stroke> parsed = Strokes.parsed(strokes);
        return Map.entry(codePoint, new Glyph(parsed, Strokes.right(parsed)));
    }

    /** The glyph a character is set as: lowercase as the capital, a space as a blank; none for one not in the style. */
    public static Optional<Glyph> glyph(int codePoint) {
        return codePoint == ' ' ? Optional.of(BLANK)
            : Optional.ofNullable(GLYPHS.get(Character.toUpperCase(codePoint)));
    }

    /** The glyphs a line is set as, in order: "&lt;3" a heart, a character not in the style left out. */
    public static List<Glyph> glyphs(String line) {
        return line.replace("<3", Character.toString(HEART)).codePoints().mapToObj(TubeFont::glyph)
            .flatMap(Optional::stream).toList();
    }

    /**
     * A line as it may be typed for the style: every character the style hasn't taken out, and every "&lt;" but one
     * beginning "&lt;3", a heart, or ending the line, a heart being typed.
     */
    public static String typed(String line) {
        int[] codePoints = line.codePoints().toArray();
        StringBuilder kept = new StringBuilder();
        for (int i = 0; i < codePoints.length; i++) {
            boolean heart = codePoints[i] == '<' && (i == codePoints.length - 1 || codePoints[i + 1] == '3');
            if (heart || glyph(codePoints[i]).isPresent()) {
                kept.appendCodePoint(codePoints[i]);
            }
        }
        return kept.toString();
    }

    /** Whether a line may be typed for the style as it is: nothing in it that {@link #typed} takes out. */
    public static boolean typable(String line) {
        return typed(line).equals(line);
    }
}
