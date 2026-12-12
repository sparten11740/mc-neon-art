package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.designer.rules.Editor.Tool;

/** The colors, the blank design and the editors the designer's rules tests share. */
final class EditorFixtures {
    static final int BLUE = 0x2E6BFF;
    static final int RED = 0xFF3A1A;
    static final Design BLANK = Design.blank(2, 2);

    // The points laid one by one, x and y in turn, the tube being drawn kept.
    static Editor drawn(Editor editor, int... xy) {
        Editor next = editor;
        for (int i = 0; i < xy.length; i += 2) {
            next = next.laid(Point.sharp(xy[i], xy[i + 1]));
        }
        return next;
    }

    // Three bars across a 2×2 grid, at 8, 16 and 24 pixels up, in Edit, none selected.
    static Editor threeBars() {
        return drawn(drawn(drawn(Editor.of(BLANK), 4, 8, 28, 8).finished(), 4, 16, 28, 16).finished(), 4, 24, 28, 24)
            .finished().using(Tool.EDIT).selecting(Editor.NONE);
    }

    private EditorFixtures() {
    }
}
