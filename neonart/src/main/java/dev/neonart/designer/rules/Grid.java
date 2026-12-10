package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;

/**
 * Where the designer shows a design's grid on the screen, in the screen's units: its top left corner, and how many
 * units each of the design's pixels takes, a whole number so its pixels stay crisp: the most that fits the room given,
 * however large, so the design fills its stage on a wide screen as on a small one, and one at the least; centered in
 * that room. The design's pixels count from its bottom left corner, up and to the right, as the sign
 * shows them; the screen's from its top left, down.
 */
public record Grid(int left, int top, int scale, int pixelsAcross, int pixelsUp) {
    /** A design's grid at the largest scale that fits a room, in the screen's units, centered in it. */
    public static Grid fit(Design design, int x, int y, int width, int height) {
        int across = design.pixelsAcross();
        int up = design.pixelsUp();
        int scale = Math.max(1, Math.min(width / across, height / up));
        return new Grid(x + (width - across * scale) / 2, y + (height - up * scale) / 2, scale, across, up);
    }

    /** How wide it is on the screen. */
    public int width() {
        return pixelsAcross * scale;
    }

    /** How high it is on the screen. */
    public int height() {
        return pixelsUp * scale;
    }

    /** The design's pixels across at a place on the screen, from the grid's left side. */
    public double pixelX(double screenX) {
        return (screenX - left) / scale;
    }

    /** The design's pixels up at a place on the screen, from the grid's bottom. */
    public double pixelY(double screenY) {
        return pixelsUp - (screenY - top) / scale;
    }

    /** Where a place on the design, pixels across, lies across the screen. */
    public int screenX(double pixelX) {
        return left + (int) Math.round(pixelX * scale);
    }

    /** Where a place on the design, pixels up, lies down the screen. */
    public int screenY(double pixelY) {
        return top + (int) Math.round((pixelsUp - pixelY) * scale);
    }

    /**
     * A place across the screen held so far inside the grid's left and right sides, as a mark drawn that far outside
     * a box stays on the grid.
     */
    public int heldAcross(int screenX, int inset) {
        return Math.max(left + inset, Math.min(left + width() - inset, screenX));
    }

    /** A place down the screen held so far inside the grid's top and bottom. */
    public int heldDown(int screenY, int inset) {
        return Math.max(top + inset, Math.min(top + height() - inset, screenY));
    }

    /** Whether a place on the screen lies on the grid, or within a margin round it, in the screen's units. */
    public boolean contains(double screenX, double screenY, double margin) {
        return screenX >= left - margin && screenX <= left + width() + margin && screenY >= top - margin
            && screenY <= top + height() + margin;
    }
}
