package dev.neonart.sign.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * The dark metal a free sign is held by, drawn with it, as boxes in its own space (in blocks: x to its right as seen
 * from the front, y up, z out from where a wall would be), all inside its blocks: a bracket's plates against the wall,
 * arms and the rail its tubes hang on; chains from the blocks over the top corners to a rail along the top; a post's
 * socket and a base's plinth under the middle cell, with a rail along the bottom. Rails and chains lie in the blocks'
 * middle, between the two faces' tubes; a sign on a wall has none.
 */
public final class MountParts {
    /** The color of the metal: a dark iron gray, as ARGB. */
    public static final int IRON = 0xFF34343A;
    /** The color of the chains, a little lighter, as ARGB. */
    public static final int CHAIN = 0xFF4E4E57;
    /** How long a hanging sign's chains are, in pixels, down from the blocks over it. */
    static final float CHAIN_LENGTH = 3;
    /** Where a free sign's two faces meet, in pixels out from where a wall would be: the blocks' middle. */
    private static final float MIDDLE = 8;
    private static final float PIXELS = 16;

    /** A box of metal from one corner to the other, in its color as ARGB. */
    public record Box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
    }

    private MountParts() {
    }

    /** The metal a sign of a size is held by as its mount has it; none on a wall. */
    public static List<Box> of(Mount mount, int width, int height) {
        float right = width * PIXELS;
        float top = height * PIXELS;
        float middle = (SignCells.clicked(width, height).col() + 0.5F) * PIXELS;
        List<Box> boxes = new ArrayList<>();
        switch (mount) {
            case WALL, GLASS -> { }
            case BRACKET_LEFT -> bracket(boxes, 0, 1, top);
            case BRACKET_RIGHT -> bracket(boxes, right, -1, top);
            case HANGING -> {
                rail(boxes, right, top - CHAIN_LENGTH - 1);
                chain(boxes, 2, top);
                chain(boxes, right - 3, top);
            }
            case POST -> {
                boxes.add(box(middle - 2, 0, MIDDLE - 2, middle + 2, 3, MIDDLE + 2, IRON));
                rail(boxes, right, 3);
            }
            case BASE -> {
                boxes.add(box(middle - 6, 0, MIDDLE - 3, middle + 6, 2, MIDDLE + 3, IRON));
                boxes.add(box(middle - 1, 2, MIDDLE - 1, middle + 1, 4, MIDDLE + 1, IRON));
                rail(boxes, right, 4);
            }
        }
        return List.copyOf(boxes);
    }

    // A bracket against a wall at x, the sign standing out from it the way given: a plate and an arm near the top and
    // the bottom, and the rail its tubes hang on, a little out from the wall.
    private static void bracket(List<Box> boxes, float wall, int out, float top) {
        for (float y : new float[] {top - 3, 1}) {
            boxes.add(box(wall, y, MIDDLE - 2, wall + out * 0.5F, y + 2, MIDDLE + 2, IRON));
            boxes.add(box(wall, y + 0.5F, MIDDLE - 0.5F, wall + out * 4, y + 1.5F, MIDDLE + 0.5F, IRON));
        }
        boxes.add(box(wall + out * 3, 1, MIDDLE - 0.5F, wall + out * 4, top - 1, MIDDLE + 0.5F, IRON));
    }

    // A rail across the sign, a pixel tall, its bottom so high.
    private static void rail(List<Box> boxes, float right, float y) {
        boxes.add(box(1, y, MIDDLE - 0.5F, right - 1, y + 1, MIDDLE + 0.5F, IRON));
    }

    // A chain a pixel thick from the rail up to the block over the sign, its left side at x.
    private static void chain(List<Box> boxes, float x, float top) {
        boxes.add(box(x, top - CHAIN_LENGTH - 1, MIDDLE - 0.5F, x + 1, top, MIDDLE + 0.5F, CHAIN));
    }

    // A box between two corners given in pixels, in either order, kept in blocks.
    private static Box box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        return new Box(Math.min(x1, x2) / PIXELS, Math.min(y1, y2) / PIXELS, Math.min(z1, z2) / PIXELS,
            Math.max(x1, x2) / PIXELS, Math.max(y1, y2) / PIXELS, Math.max(z1, z2) / PIXELS, argb);
    }
}
