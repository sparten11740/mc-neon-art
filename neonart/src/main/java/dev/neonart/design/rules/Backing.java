package dev.neonart.design.rules;

/** What stands behind a design's tubes (docs/backlog/28-acrylic-and-wire-frame.md). Saved by name. */
public enum Backing {
    /** Nothing: the tubes alone on the wall, or on a free sign in a wire frame clipped to them. */
    NONE,
    /** A dark board behind the whole grid. */
    BOARD,
    /** A clear acrylic panel cut to the tubes' outline, standing off a wall or held by a free sign's mount. */
    ACRYLIC
}
