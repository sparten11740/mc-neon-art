package dev.neonart.design.rules;

/** How thick a tube is, in the game's pixels across. Saved by name. */
public enum Thickness {
    THIN(1F),
    REGULAR(1.5F),
    BOLD(2F);

    private final float pixels;

    Thickness(float pixels) {
        this.pixels = pixels;
    }

    /** The tube's thickness, in pixels across. */
    public float pixels() {
        return pixels;
    }

    /** How many whole pixels the tube reaches to each side of its points: half its thickness, rounded up. */
    public int reach() {
        return (int) Math.ceil(pixels / 2);
    }
}
