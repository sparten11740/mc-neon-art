package dev.neonart.designer.rules;

import dev.neonart.design.rules.Numbers;
import dev.neonart.lettering.rules.TubeFont;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Text typed on the board with the text tool: its lines, parted by a line break, and the caret's place in it, counted
 * in characters. Each change gives the next, keeping only what the Tube style has ({@link TubeFont#typed}), each line
 * at most {@link #LINE_LENGTH} long; one that would leave a line longer changes nothing.
 */
public record Typing(String text, int caret) {
    /** The most characters a line holds. */
    public static final int LINE_LENGTH = 32;
    /** Nothing typed. */
    public static final Typing NONE = new Typing("", 0);

    /** The text typed, the caret at its end. */
    public static Typing of(String text) {
        return new Typing(text, text.length());
    }

    /** The lines typed, one at least, a blank one for nothing typed. */
    public List<String> lines() {
        return List.of(text.split("\n", -1));
    }

    /** The line the caret is on, counted from the first, 0. */
    public int row() {
        return (int) text.substring(0, caret).chars().filter(c -> c == '\n').count();
    }

    /** How many characters of its line lie before the caret. */
    public int column() {
        return caret - text.lastIndexOf('\n', caret - 1) - 1;
    }

    /** Whether nothing but spaces and line breaks is typed. */
    public boolean isBlank() {
        return text.isBlank();
    }

    /** Characters typed at the caret, the caret after them; a line break among them starts a new line. */
    public Typing typed(String characters) {
        return edited(text.substring(0, caret) + characters + text.substring(caret), caret + characters.length());
    }

    /** A new line started at the caret, what follows it on its line moved down with it. */
    public Typing newLine() {
        return typed("\n");
    }

    /** Backspace: the character before the caret taken away, a line break joining its line to the one above. */
    public Typing backspaced() {
        return caret == 0 ? this : edited(text.substring(0, caret - 1) + text.substring(caret), caret - 1);
    }

    /** Delete: the character after the caret taken away, a line break joining the next line to its own. */
    public Typing deleted() {
        return caret == text.length() ? this : edited(text.substring(0, caret) + text.substring(caret + 1), caret);
    }

    /** The caret a character left, onto the end of the line above from a line's start; at the very start, kept. */
    public Typing left() {
        return new Typing(text, Math.max(0, caret - 1));
    }

    /** The caret a character right, as {@link #left} moves it. */
    public Typing right() {
        return new Typing(text, Math.min(text.length(), caret + 1));
    }

    /** The caret a line up, as many characters into it as it is into its own, or at its end; on the first, kept. */
    public Typing up() {
        return row() == 0 ? this : onRow(row() - 1);
    }

    /** The caret a line down, as {@link #up} moves it; on the last, kept. */
    public Typing down() {
        return row() == lines().size() - 1 ? this : onRow(row() + 1);
    }

    /** The caret at its line's start. */
    public Typing home() {
        return new Typing(text, caret - column());
    }

    /** The caret at its line's end. */
    public Typing end() {
        return new Typing(text, caret - column() + lines().get(row()).length());
    }

    // The caret on a line, as far into it as it is into its own, or at its end.
    private Typing onRow(int row) {
        List<String> lines = lines();
        int start = lines.subList(0, row).stream().mapToInt(line -> line.length() + 1).sum();
        return new Typing(text, start + Math.min(column(), lines.get(row).length()));
    }

    // The text as edited, kept to the style, the caret where it was put moved back by what was kept out before it; as
    // it was where a line would grow past its length.
    private Typing edited(String edited, int at) {
        String kept = Arrays.stream(edited.split("\n", -1)).map(TubeFont::typed).collect(Collectors.joining("\n"));
        boolean tooLong = Arrays.stream(kept.split("\n", -1)).anyMatch(line -> line.length() > LINE_LENGTH);
        return tooLong ? this : new Typing(kept, Numbers.clamp(at + kept.length() - edited.length(), 0, kept.length()));
    }
}
