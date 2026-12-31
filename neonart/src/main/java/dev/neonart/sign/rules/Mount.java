package dev.neonart.sign.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.Arrays;
import javax.annotation.Nullable;

/**
 * How a sign is held (docs/backlog/15-mounts.md): flat on its wall, or free of one, on a bracket standing out from a
 * wall to the sign's left or right as seen from the front, hanging on chains, on a post or on a small base, inside
 * glass, or against a pane, before it or behind it. A free sign shows both sides. A mount holds a sign by some of its
 * cells ({@link #hold}), the others hanging on their neighbors.
 */
public enum Mount {
    /** Flat on a wall: every cell held by the wall behind it. */
    WALL("wall", Slab.ON_WALL),
    /** On a bracket out from a wall at the sign's left: its left column held by that wall. */
    BRACKET_LEFT("bracket_left", Slab.THROUGH_MIDDLE),
    /** On a bracket out from a wall at the sign's right: its right column held by that wall. */
    BRACKET_RIGHT("bracket_right", Slab.THROUGH_MIDDLE),
    /** Hanging on chains from the blocks over its two top corners. */
    HANGING("hanging", Slab.THROUGH_MIDDLE),
    /** On a post under its middle. */
    POST("post", Slab.THROUGH_MIDDLE),
    /** On a small base, standing on the block under its middle. */
    BASE("base", Slab.THROUGH_MIDDLE),
    /** Inside glass: its cells in place of the glass blocks it was placed in, held by none. */
    GLASS("glass", Slab.WHOLE),
    /** Flat against a pane, its back to the glass: every cell held by the pane behind it. */
    ON_PANE("on_pane", Slab.BEFORE_PANE),
    /** Flat against a pane, its front to the glass, read through it: every cell held by the pane before it. */
    BEHIND_PANE("behind_pane", Slab.BEHIND_PANE);

    private final String id;
    private final Slab slab;

    Mount(String id, Slab slab) {
        this.id = id;
        this.slab = slab;
    }

    /** The name it is saved by. */
    public String id() {
        return id;
    }

    /** The mount saved by a name; the wall for none or one this version doesn't know, as signs were before mounts. */
    public static Mount byId(@Nullable String id) {
        return Arrays.stream(values()).filter(mount -> mount.id.equals(id)).findFirst().orElse(WALL);
    }

    /** Whether it stands free of a wall, seen from both sides, each showing the design as it reads from there. */
    public boolean twoSided() {
        return this != WALL;
    }

    /** The slab it takes up across its blocks. */
    public Slab slab() {
        return slab;
    }

    /**
     * How far out of its blocks' middle a free sign on a backing is drawn, in pixels: against a pane, as near the glass
     * as what faces it lets it, crossing tubes on a board or an acrylic panel, the panel's back, or bare tubes.
     */
    public float shift(Backing backing) {
        boolean frontToGlass = this == BEHIND_PANE;
        if (this != ON_PANE && !frontToGlass) {
            return 0;
        }
        float clear = switch (backing) {
            case BOARD -> 3;
            case ACRYLIC -> frontToGlass ? 3.5F : 1;
            case NONE -> 2;
        };
        return (frontToGlass ? slab.front() - clear : slab.back() + clear) - MountParts.MIDDLE;
    }

    /**
     * The cell of a sign of a size that takes the place in front of the face it is placed on: its middle on a wall, the
     * end of its middle row against a bracket's wall, the middle of its bottom row on a post or base, and of its top
     * row under chains; in glass, its middle takes the place of the glass block clicked itself, and behind a pane, the
     * place behind the pane clicked.
     */
    public Cell clicked(int width, int height) {
        Cell middle = SignCells.clicked(width, height);
        return switch (this) {
            case WALL, GLASS, ON_PANE, BEHIND_PANE -> middle;
            case BRACKET_LEFT -> new Cell(0, middle.row());
            case BRACKET_RIGHT -> new Cell(width - 1, middle.row());
            case POST, BASE -> new Cell(middle.col(), 0);
            case HANGING -> new Cell(middle.col(), height - 1);
        };
    }

    /** Where a cell of a sign of a size is held from, or none where its neighbors hold it. */
    @Nullable
    public Hold hold(Cell cell, int width, int height) {
        Cell middle = SignCells.clicked(width, height);
        boolean top = cell.row() == height - 1;
        return switch (this) {
            case WALL -> Hold.BEHIND;
            case BRACKET_LEFT -> cell.col() == 0 ? Hold.LEFT : null;
            case BRACKET_RIGHT -> cell.col() == width - 1 ? Hold.RIGHT : null;
            case HANGING -> top && (cell.col() == 0 || cell.col() == width - 1) ? Hold.ABOVE : null;
            case POST, BASE -> cell.row() == 0 && cell.col() == middle.col() ? Hold.BELOW : null;
            case GLASS -> null;
            case ON_PANE -> Hold.PANE_BEHIND;
            case BEHIND_PANE -> Hold.PANE_BEFORE;
        };
    }

    /**
     * Where a held cell's support is, as seen from the sign's front: behind it, beside it, over it or under it, or a
     * pane behind it or before it. A wall holds by a full face; a block over or under by its middle, as a hanging
     * sign's or a torch's does; a pane by running across the cell.
     */
    public enum Hold {
        /** The wall behind the cell. */
        BEHIND,
        /** A wall to the cell's left. */
        LEFT,
        /** A wall to the cell's right. */
        RIGHT,
        /** The block over the cell, by the middle of its underside. */
        ABOVE,
        /** The block under the cell, by the middle of its top. */
        BELOW,
        /** The pane behind the cell. */
        PANE_BEHIND,
        /** The pane before the cell. */
        PANE_BEFORE
    }
}
