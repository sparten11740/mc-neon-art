package dev.neonart.sign.rules;

/**
 * The slab a sign takes up across its blocks, which it is solid in, outlined by and drawn in: from its back to its
 * front, in pixels out from where a wall behind it would be. One against a pane reaches past its own blocks, over to
 * the glass, as a pane stands in the middle of its block.
 */
public record Slab(float back, float front) {
    private static final float DEPTH = (float) SignCells.DEPTH;
    // How far a pane's face lies from the side of its block: a pane is two pixels thick.
    private static final float PANE = 7;

    /** Against the wall, floor or ceiling it lies on. */
    static final Slab ON_WALL = new Slab(0, DEPTH);
    /** Through its blocks' middle, a side of it each way. */
    static final Slab THROUGH_MIDDLE = new Slab(8 - DEPTH, 8 + DEPTH);
    /** Its blocks whole, as the glass was it stands in. */
    static final Slab WHOLE = new Slab(0, 16);
    /** Its back to a pane in the block behind. */
    static final Slab BEFORE_PANE = new Slab(-PANE, 2 * DEPTH - PANE);
    /** Its front to a pane in the block before it. */
    static final Slab BEHIND_PANE = new Slab(16 + PANE - 2 * DEPTH, 16 + PANE);

    /** Halfway from its back to its front. */
    public float middle() {
        return (back + front) / 2;
    }

    /** Whether it stands across its blocks' middle, where a mob walks. */
    public boolean acrossMiddle() {
        return back < 8 && front > 8;
    }
}
