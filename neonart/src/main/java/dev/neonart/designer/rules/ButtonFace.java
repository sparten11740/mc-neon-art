package dev.neonart.designer.rules;

/**
 * What a designer's button shows on its face, and where: an icon, words, or an icon with words beside it, all kept
 * {@link #INSET} from the face's edges, across as up and down, the room a button's height leaves round an icon. An
 * icon alone stands in the middle; words alone are centered; an icon with words starts at the inset, the words
 * {@link #ICON_GAP} after it, so the icons of a column of buttons line up. A button as wide as its face's room needs
 * is {@link #width}, an icon alone a button's height square.
 */
public final class ButtonFace {
    /** How far an icon or words keep from a button's edges, on every side: what its height leaves round an icon. */
    public static final int INSET = (DesignerLayout.BUTTON - ChromeIcons.CELL) / 2;
    /** The room between an icon and the words beside it. */
    public static final int ICON_GAP = 3;

    private ButtonFace() {
    }

    /** How wide a button is that shows an icon or not and words so wide, 0 for none, with the inset round them. */
    public static int width(boolean icon, int words) {
        return 2 * INSET + (icon ? ChromeIcons.CELL : 0) + (icon && words > 0 ? ICON_GAP : 0) + words;
    }

    /** How wide words may be on a button so wide that shows an icon or not, the inset and any icon left out. */
    public static int room(int width, boolean icon) {
        return width - 2 * INSET - (icon ? ChromeIcons.CELL + ICON_GAP : 0);
    }

    /** The left of a button's icon, the button from a left so wide: in its middle alone, at the inset with words. */
    public static int iconLeft(int left, int width, boolean words) {
        return words ? left + INSET : left + (width - ChromeIcons.CELL) / 2;
    }

    /** The top of a button's icon, the button from a top so high: in its middle. */
    public static int iconTop(int top, int height) {
        return top + (height - ChromeIcons.CELL) / 2;
    }

    /** The left of a button's words so wide, the button from a left so wide: after its icon where it shows one. */
    public static int wordsLeft(int left, int width, boolean icon, int words) {
        return icon ? left + INSET + ChromeIcons.CELL + ICON_GAP : left + (width - words) / 2;
    }
}
