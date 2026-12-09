package dev.neonart.sign.rules;

import dev.neonart.sign.rules.SignCells.Cell;
import java.util.Arrays;
import javax.annotation.Nullable;

/**
 * How a sign is held (docs/backlog/15-mounts.md): flat on its wall, or free of one, on a bracket standing out from a
 * wall to the sign's left or right as seen from the front, hanging on chains, on a post or on a small base. A free sign
 * shows both sides. A mount holds a sign by some of its cells ({@link #hold}), the others hanging on their neighbors.
 */
public enum Mount {
    /** Flat on a wall: every cell held by the wall behind it. */
    WALL("wall"),
    /** On a bracket out from a wall at the sign's left: its left column held by that wall. */
    BRACKET_LEFT("bracket_left"),
    /** On a bracket out from a wall at the sign's right: its right column held by that wall. */
    BRACKET_RIGHT("bracket_right"),
    /** Hanging on chains from the blocks over its two top corners. */
    HANGING("hanging"),
    /** On a post under its middle. */
    POST("post"),
    /** On a small base, standing on the block under its middle. */
    BASE("base"),
    /** Inside glass: its cells in place of the glass blocks it was placed in, held by none. */
    GLASS("glass");

    private final String id;

    Mount(String id) {
        this.id = id;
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

    /**
     * The cell of a sign of a size that takes the place in front of the face it is placed on: its middle on a wall, the
     * end of its middle row against a bracket's wall, the middle of its bottom row on a post or base, and of its top
     * row under chains; in glass, its middle takes the place of the glass block clicked itself.
     */
    public Cell clicked(int width, int height) {
        Cell middle = SignCells.clicked(width, height);
        return switch (this) {
            case WALL, GLASS -> middle;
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
        };
    }

    /**
     * Where a held cell's support is, as seen from the sign's front: behind it, beside it, over it or under it. A wall
     * holds by a full face; a block over or under by its middle, as a hanging sign's or a torch's does.
     */
    public enum Hold {
        /** The wall behind the cell. */
        BEHIND(false),
        /** A wall to the cell's left. */
        LEFT(false),
        /** A wall to the cell's right. */
        RIGHT(false),
        /** The block over the cell, by the middle of its underside. */
        ABOVE(true),
        /** The block under the cell, by the middle of its top. */
        BELOW(true);

        private final boolean middle;

        Hold(boolean middle) {
            this.middle = middle;
        }

        /** Whether the support needs only the middle of its face to be solid, not the whole face. */
        public boolean middle() {
            return middle;
        }
    }
}
