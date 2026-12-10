package dev.neonart.designer.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Text set in a room so many units wide, by the width a font gives each piece of it: cut short with an ellipsis where
 * it is wider, or wrapped by words onto lines, a word wider than the room broken where it reaches the room's end, and
 * what the last line leaves cut short.
 */
public final class Words {
    /** What stands for the text cut off. */
    public static final String ELLIPSIS = "…";

    private Words() {
    }

    /** Text as wide as a room at most, cut short with an ellipsis where it is wider. */
    public static String fitted(String text, int room, ToIntFunction<String> width) {
        if (width.applyAsInt(text) <= room) {
            return text;
        }
        int kept = 0;
        while (kept < text.length() && width.applyAsInt(text.substring(0, kept + 1) + ELLIPSIS) <= room) {
            kept++;
        }
        return text.substring(0, kept).stripTrailing() + ELLIPSIS;
    }

    /**
     * Text wrapped by words onto lines as wide as a room at most, as many lines as it takes up to the most given, the
     * last cut short with an ellipsis where the text takes more; none for blank text.
     */
    public static List<String> wrapped(String text, int room, int most, ToIntFunction<String> width) {
        List<String> lines = new ArrayList<>();
        String rest = text.strip();
        while (!rest.isEmpty() && lines.size() < most - 1) {
            int end = lineEnd(rest, room, width);
            lines.add(rest.substring(0, end).stripTrailing());
            rest = rest.substring(end).stripLeading();
        }
        if (!rest.isEmpty() && most > 0) {
            lines.add(fitted(rest, room, width));
        }
        return lines;
    }

    /**
     * The whole words every text of a set begins with, with the space after them: "Effect: " for "Effect: Steady" and
     * "Effect: Blink", and "Font: " for "Font: Script" and "Font: Stencil", never part of a word; nothing where the
     * texts share no first word, or for none. Words are told apart by spaces, so texts in a language written without
     * them share nothing.
     */
    public static String shared(List<String> texts) {
        if (texts.isEmpty()) {
            return "";
        }
        String first = texts.get(0);
        int alike = first.length();
        for (String other : texts) {
            int length = 0;
            while (length < Math.min(alike, other.length()) && first.charAt(length) == other.charAt(length)) {
                length++;
            }
            alike = length;
        }
        return alike == 0 ? "" : first.substring(0, first.lastIndexOf(' ', alike - 1) + 1);
    }

    // Where the first line of a text ends: the whole where it fits, else at the last space before the room's end, or
    // at the room's end within a word wider than the room; never before its first letter.
    private static int lineEnd(String rest, int room, ToIntFunction<String> width) {
        if (width.applyAsInt(rest) <= room) {
            return rest.length();
        }
        int fits = 1;
        while (fits < rest.length() && width.applyAsInt(rest.substring(0, fits + 1)) <= room) {
            fits++;
        }
        int space = rest.lastIndexOf(' ', fits);
        return space > 0 ? space : fits;
    }
}
