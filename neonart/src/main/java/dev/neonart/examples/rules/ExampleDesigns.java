package dev.neonart.examples.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.shapes.rules.Shapes.Box;
import java.util.ArrayList;
import java.util.List;

/**
 * Designs that come with the mod (docs/backlog/12-saved-designs.md), listed in its creative tab beside the blank sign
 * and first in the designer's library, so a sign can be hung, or begun, without drawing one: OPEN in a blue frame, a
 * pink heart, a cocktail glass, a blue arrow, a shop frame to letter a name in, and a yellow star in a white frame.
 * Each is named by an id, which the library's words name it by. OPEN's letters are set by {@link Lettering} and the
 * glass is the shapes panel's ({@link Shapes}), as the designer would set and place them.
 */
public final class ExampleDesigns {
    private static final int HOT_PINK = 0xFF2D95;
    private static final int ICE_BLUE = 0x40E0FF;
    private static final int YELLOW = 0xFFE14D;
    private static final int WARM_WHITE = 0xFFD8A8;
    private static final int RED = 0xFF2A2A;
    // The room a frame keeps from the grid's edge, and a rounded frame's corner, in pixels.
    private static final int INSET = 2;
    private static final int CORNER = 3;

    /** An example design and the id its name goes by. */
    public record Example(String id, Design design) {
    }

    /** OPEN in red bold letters in a blue rounded frame, four blocks across and two up. */
    public static final Design OPEN = lettered(Design.blank(4, 2).withTube(rounded(ICE_BLUE, INSET, INSET, 64 - INSET,
        32 - INSET)), "OPEN", 16, RED);
    /** A pink heart, one block. */
    public static final Design HEART = Design.blank(1, 1).withTube(Tube.loop(HOT_PINK, List.of(Point.sharp(8, 2),
        Point.smooth(2, 9), Point.smooth(4, 13), Point.sharp(8, 11), Point.smooth(12, 13), Point.smooth(14, 9))));
    /** A blue cocktail glass with a pink straw, two blocks across and two up. */
    public static final Design COCKTAIL_GLASS = Design.blank(2, 2).withTubes(cocktail());
    /** A blue arrow pointing right, two blocks across. */
    public static final Design ARROW = Design.blank(2, 1).withTubes(List.of(
        Tube.open(ICE_BLUE, List.of(Point.sharp(3, 8), Point.sharp(28, 8))),
        Tube.open(ICE_BLUE, List.of(Point.sharp(21, 14), Point.sharp(28, 8), Point.sharp(21, 2)))));
    /**
     * A shop frame on a dark board, four blocks across and two up: a warm white rounded frame round a thin pink one,
     * the room inside for a name.
     */
    public static final Design SHOP_FRAME = Design.blank(4, 2).withBacking(Backing.BOARD).withTubes(List.of(
        rounded(WARM_WHITE, INSET, INSET, 64 - INSET, 32 - INSET),
        Tube.loop(HOT_PINK, List.of(Point.sharp(6, 6), Point.sharp(58, 6), Point.sharp(58, 26), Point.sharp(6, 26)))
            .withThickness(Thickness.THIN)));
    /** A yellow five-pointed star in a warm white frame, three blocks across and two up, on a dark board. */
    public static final Design FRAMED_STAR = Design.blank(3, 2).withBacking(Backing.BOARD).withTubes(List.of(
        Tube.loop(WARM_WHITE, List.of(Point.sharp(2, 2), Point.sharp(46, 2), Point.sharp(46, 30), Point.sharp(2, 30))),
        Tube.loop(YELLOW, star(24, 16, 12, 5))));

    /** Every example with its id, in the order the creative tab and the library list them. */
    public static final List<Example> NAMED = List.of(new Example("open", OPEN), new Example("heart", HEART),
        new Example("cocktail_glass", COCKTAIL_GLASS), new Example("arrow", ARROW),
        new Example("shop_frame", SHOP_FRAME), new Example("framed_star", FRAMED_STAR));
    /** Every example, in the order the creative tab lists them. */
    public static final List<Design> ALL = NAMED.stream().map(Example::design).toList();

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

    /**
     * A rectangle's loop with its corners rounded as the shapes panel's rounded rectangle's are, between a left,
     * bottom, right and top.
     */
    private static Tube rounded(int color, int left, int bottom, int right, int top) {
        return Tube.loop(color, List.of(Point.sharp(left + CORNER, bottom), Point.sharp(right - CORNER, bottom),
            Point.smooth(right - 1, bottom + 1), Point.sharp(right, bottom + CORNER), Point.sharp(right, top - CORNER),
            Point.smooth(right - 1, top - 1), Point.sharp(right - CORNER, top), Point.sharp(left + CORNER, top),
            Point.smooth(left + 1, top - 1), Point.sharp(left, top - CORNER), Point.sharp(left, bottom + CORNER),
            Point.smooth(left + 1, bottom + 1)));
    }

    /** A design with a line set in bold in its middle, so many pixels high, as the text tool sets it. */
    private static Design lettered(Design design, String line, int height, int color) {
        Lettering.Bounds box = Lettering.bounds(line, height, 0, 0).orElseThrow();
        int x = (design.pixelsAcross() - box.left() - box.right()) / 2;
        int y = (design.pixelsUp() - box.bottom() - box.top()) / 2;
        List<Tube> tubes = new ArrayList<>(design.tubes());
        tubes.addAll(Lettering.set(design, line, height, x, y, color, Thickness.BOLD));
        return design.withTubes(tubes);
    }

    /** The cocktail glass from the shapes panel, three pixels in from a two-block grid's edges, and a straw in it. */
    private static List<Tube> cocktail() {
        Box room = Shapes.centered(Shape.COCKTAIL_GLASS, 26, 26);
        Box glass = new Box(room.fromX() + 3, room.fromY() + 3, room.toX() + 3, room.toY() + 3);
        List<Tube> tubes = new ArrayList<>(Shapes.filled(Shape.COCKTAIL_GLASS, glass, ICE_BLUE, Thickness.REGULAR));
        tubes.add(Tube.open(HOT_PINK, List.of(Point.sharp(13, 21), Point.sharp(22, 31))).withThickness(Thickness.THIN));
        return tubes;
    }
}
