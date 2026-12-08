package dev.neonart.examples.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.List;

/**
 * Designs that come with the mod, listed in its creative tab beside the blank sign, so a sign can be hung without
 * drawing one: a pink heart on one block, a blue arrow on two, and a yellow star in a white frame on six.
 */
public final class ExampleDesigns {
    private static final int HOT_PINK = 0xFF2D95;
    private static final int ICE_BLUE = 0x40E0FF;
    private static final int YELLOW = 0xFFE14D;
    private static final int WARM_WHITE = 0xFFD8A8;

    /** A pink heart, one block. */
    public static final Design HEART = Design.blank(1, 1).withTube(Tube.loop(HOT_PINK, List.of(Point.sharp(8, 2),
        Point.smooth(2, 9), Point.smooth(4, 13), Point.sharp(8, 11), Point.smooth(12, 13), Point.smooth(14, 9))));
    /** A blue arrow pointing right, two blocks across. */
    public static final Design ARROW = Design.blank(2, 1).withTubes(List.of(
        Tube.open(ICE_BLUE, List.of(Point.sharp(3, 8), Point.sharp(28, 8))),
        Tube.open(ICE_BLUE, List.of(Point.sharp(21, 14), Point.sharp(28, 8), Point.sharp(21, 2)))));
    /** A yellow five-pointed star in a warm white frame, three blocks across and two up, on a dark board. */
    public static final Design FRAMED_STAR = Design.blank(3, 2).withBacking(Backing.BOARD).withTubes(List.of(
        Tube.loop(WARM_WHITE, List.of(Point.sharp(2, 2), Point.sharp(46, 2), Point.sharp(46, 30), Point.sharp(2, 30))),
        Tube.loop(YELLOW, star(24, 16, 12, 5))));

    /** Every example, in the order the creative tab lists them. */
    public static final List<Design> ALL = List.of(HEART, ARROW, FRAMED_STAR);

    private ExampleDesigns() {
    }

    /** A five-pointed star's corners round a middle, its points so far out and the corners between them so far. */
    private static List<Point> star(int x, int y, int outer, int inner) {
        List<Point> corners = new ArrayList<>();
        for (int corner = 0; corner < 10; corner++) {
            double angle = Math.PI / 2 + corner * Math.PI / 5;
            int radius = corner % 2 == 0 ? outer : inner;
            corners.add(Point.sharp((int) Math.round(x + radius * Math.cos(angle)),
                (int) Math.round(y + radius * Math.sin(angle))));
        }
        return corners;
    }
}
