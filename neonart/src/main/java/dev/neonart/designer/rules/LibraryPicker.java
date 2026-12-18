package dev.neonart.designer.rules;

import dev.neonart.design.rules.Numbers;
import dev.neonart.designer.rules.DesignerLayout.Box;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The designer's library panel: every design kept, the templates first, a card each, its picture in a border as the
 * canvas's over its name of up to {@link #LINES} lines, in as many columns as cards at least {@link #CARD} wide fit
 * across the room, from its left, the cards sharing out the room; scrolled by rows where they are more than the room
 * shows. A picture keeps its design's proportions within a square as large as its card leaves room for, and two rows
 * of cards where the room is that high, down to {@link #SMALLEST}, up to the largest given; standing on its name's
 * line, so the names of a row line up, each name kept {@link #NAME_INSET} in from its card's sides so a row's names
 * read apart. Where the rows are more than the room shows, the cards give way at the room's right to a thin track,
 * against the room's right edge, its thumb as long and as far down as the rows shown are among them all. From its top
 * left corner to the room's right, on the screen.
 */
public record LibraryPicker(int left, int top, int right, int across, int card, int picture, int count, int scroll,
    int rowsShown) {
    /** A card's least width, in the screen's units: most names of two words on a line. */
    public static final int CARD = 72;
    /** The gap between cards, across and down. */
    public static final int GAP = 4;
    /** The border round a picture, as the canvas's bezel: ink, the rule, ink. */
    public static final int BORDER = 3;
    /** The height of a line of a card's name. */
    public static final int NAME = 10;
    /** The lines a card's name takes at most. */
    public static final int LINES = 2;
    /** How far a card's name keeps in from its card's sides. */
    public static final int NAME_INSET = 3;
    /** The scroll track's width, and the gap between it and the cards. */
    public static final int TRACK = 2;
    /** The least a picture's square gives way to two rows of cards. */
    public static final int SMALLEST = 24;
    // The room between a picture's border and its name, and the least a scroll thumb is long.
    private static final int UNDER = 2;
    private static final int THUMB = 8;

    /**
     * The panel of so many designs in a room on the screen, from its top left, its cards as wide as share the room out
     * among the columns that fit, their pictures up to the largest given and as large as two rows leave room for, as
     * many rows shown as fit, at least one, scrolled so many rows down, held to the rows there are.
     */
    public static LibraryPicker fit(int left, int top, int right, int bottom, int largest, int count, int scroll) {
        LibraryPicker whole = laid(left, top, right, right, bottom, largest, count, scroll);
        return whole.scrolls() ? laid(left, top, right - 2 * TRACK, right, bottom, largest, count, scroll) : whole;
    }

    // The panel in a room, its cards laid out across it up to a right of their own.
    private static LibraryPicker laid(int left, int top, int cardsRight, int right, int bottom, int largest, int count,
        int scroll) {
        int width = cardsRight - left;
        int across = Math.max(1, (width + GAP) / (CARD + GAP));
        int card = Math.max(1, (width - (across - 1) * GAP) / across);
        int twoRows = Math.max(SMALLEST, (bottom - top + GAP) / 2 - GAP - cardHeight(0));
        int picture = Math.max(1, Math.min(Math.min(largest, twoRows), card - 2 * BORDER));
        int shown = Math.max(1, (bottom - top + GAP) / (cardHeight(picture) + GAP));
        return new LibraryPicker(left, top, right, across, card, picture, count, held(scroll, count, across, shown),
            shown);
    }

    /** The same panel scrolled so many rows further down, or up for fewer than none, held to the rows there are. */
    public LibraryPicker scrolled(int rows) {
        return new LibraryPicker(left, top, right, across, card, picture, count, held(scroll + rows, count, across,
            rowsShown), rowsShown);
    }

    /** Whether the rows are more than the panel shows, so it scrolls. */
    public boolean scrolls() {
        return rows(count, across) > rowsShown;
    }

    /** The scroll track, against the room's right edge, while the panel scrolls. */
    public Optional<Box> track() {
        return scrolls() ? Optional.of(new Box(right - TRACK, top, TRACK, height())) : Optional.empty();
    }

    /** The track's thumb, as long and as far down as the rows shown are among them all, while the panel scrolls. */
    public Optional<Box> thumb() {
        int rows = rows(count, across);
        int length = Math.max(THUMB, height() * rowsShown / Math.max(1, rows));
        int down = (height() - length) * scroll / Math.max(1, rows - rowsShown);
        return track().map(track -> new Box(track.x(), top + down, TRACK, length));
    }

    /** How wide a card's name is at most: its card less a keep at each side. */
    public int nameRoom() {
        return card - 2 * NAME_INSET;
    }

    /** How high a card is: its picture's square in its border, then its name's lines. */
    public int cardHeight() {
        return cardHeight(picture);
    }

    /** How wide it is on the screen. */
    public int width() {
        return across * card + (across - 1) * GAP;
    }

    /** How high it is on the screen: the rows it shows. */
    public int height() {
        return rowsShown * cardHeight() + (rowsShown - 1) * GAP;
    }

    /** Whether a place on the screen lies on the panel. */
    public boolean contains(double screenX, double screenY) {
        return screenX >= left && screenX < left + width() && screenY >= top && screenY < top + height();
    }

    /** Whether a design, by its place among them, is in a row shown. */
    public boolean shown(int index) {
        int row = index / across - scroll;
        return index >= 0 && index < count && row >= 0 && row < rowsShown;
    }

    /** The design, by its place among them, whose card is at a place on the screen; none between cards or past them. */
    public OptionalInt entryAt(double screenX, double screenY) {
        if (!contains(screenX, screenY)) {
            return OptionalInt.empty();
        }
        int column = (int) ((screenX - left) / (card + GAP));
        int row = (int) ((screenY - top) / (cardHeight() + GAP));
        boolean onCard = screenX - left - column * (card + GAP) < card
            && screenY - top - row * (cardHeight() + GAP) < cardHeight();
        int index = (row + scroll) * across + column;
        return onCard && index < count ? OptionalInt.of(index) : OptionalInt.empty();
    }

    /** The left of a design's card on the screen, by its place among them. */
    public int cardLeft(int index) {
        return left + index % across * (card + GAP);
    }

    /** The top of a design's card on the screen, by its place among them, as scrolled. */
    public int cardTop(int index) {
        return top + (index / across - scroll) * (cardHeight() + GAP);
    }

    /**
     * Where a design's picture lies on the screen, inside its border, by its place among them and its size in blocks:
     * its proportions kept, across the middle of its card, standing on the foot of its square.
     */
    public DesignerLayout.Box picture(int index, int blocksAcross, int blocksUp) {
        int by = Math.max(1, Math.max(blocksAcross, blocksUp));
        int width = Math.max(1, picture * blocksAcross / by);
        int height = Math.max(1, picture * blocksUp / by);
        return new DesignerLayout.Box(cardLeft(index) + (card - width) / 2, cardTop(index) + BORDER + picture - height,
            width, height);
    }

    /** The top of a design's name's first line on the screen, by its place among them, as scrolled. */
    public int nameTop(int index) {
        return cardTop(index) + 2 * BORDER + picture + UNDER;
    }

    // A card's height for a picture's side.
    private static int cardHeight(int picture) {
        return 2 * BORDER + picture + UNDER + LINES * NAME;
    }

    // Rows scrolled held between none and the last rows shown.
    private static int held(int scroll, int count, int across, int shown) {
        return Numbers.clamp(scroll, 0, Math.max(0, rows(count, across) - shown));
    }

    // The rows so many cards take, so many to a row.
    private static int rows(int count, int across) {
        return (count + across - 1) / across;
    }
}
