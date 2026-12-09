package dev.neonart.templates.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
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
 * The templates that come with the mod (docs/backlog/12-saved-designs.md), listed in the designer's library under
 * Templates, so a sign can be hung, or begun, without drawing one: ten common neon signs in the palette's colors, each
 * lit with its effects, shop fronts first, then food and drink, then decor. Each is named by an id, which the library's
 * words name it by. OPEN's letters are set by {@link Lettering}, and the pictures are the shapes panel's
 * ({@link Shapes}), as the designer would set and place them.
 */
public final class Templates {
    // The palette's colors the templates are drawn in.
    private static final int WARM_WHITE = 0xFFD8A8;
    private static final int NEON_RED = 0xFF3A1A;
    private static final int ORANGE = 0xFF7A10;
    private static final int AMBER = 0xFFB000;
    private static final int LEMON = 0xFFE81A;
    private static final int TURQUOISE = 0x00FFC4;
    private static final int CYAN = 0x1FE6FF;
    private static final int ARGON_BLUE = 0x2E6BFF;
    private static final int BLACKLIGHT = 0x6A1BFF;
    private static final int MAGENTA = 0xFF2BD6;
    private static final int PINK = 0xFF5CB4;
    // The room a frame keeps from the grid's edge, and a rounded frame's corner, in pixels.
    private static final int INSET = 2;
    private static final int CORNER = 3;
    // The pixels across and up of a two-block square grid, and the room inside its inset.
    private static final int SQUARE = 32;
    private static final int ROOM = SQUARE - 2 * INSET;

    /** A template and the id its name goes by. */
    public record Template(String id, Design design) {
    }

    /** OPEN in neon red bold letters in an argon blue rounded frame that chases, four blocks across and two up. */
    public static final Design OPEN = lettered(Design.blank(4, 2).withTube(rounded(ARGON_BLUE, INSET, INSET,
        64 - INSET, 32 - INSET).withEffect(Effect.CHASE)), "OPEN", 16, NEON_RED);
    /**
     * A shop frame on a dark board, four blocks across and two up: a warm white rounded frame round a thin pink one,
     * the room inside for a name.
     */
    public static final Design SHOP_FRAME = Design.blank(4, 2).withBacking(Backing.BOARD).withTubes(List.of(
        rounded(WARM_WHITE, INSET, INSET, 64 - INSET, 32 - INSET),
        Tube.loop(PINK, List.of(Point.sharp(6, 6), Point.sharp(58, 6), Point.sharp(58, 26), Point.sharp(6, 26)))
            .withThickness(Thickness.THIN)));
    /** A magenta arrow pointing right that chases toward its tip, three blocks across. */
    public static final Design ARROW = Design.blank(3, 1).withTubes(List.of(
        Tube.open(MAGENTA, List.of(Point.sharp(3, 8), Point.sharp(44, 8))).withEffect(Effect.CHASE),
        Tube.open(MAGENTA, List.of(Point.sharp(37, 14), Point.sharp(44, 8), Point.sharp(37, 2)))
            .withEffect(Effect.CHASE)));
    /** A pink cocktail glass with a lemon straw in it that blinks, two blocks across and two up. */
    public static final Design COCKTAIL = Design.blank(2, 2).withTubes(cocktail());
    /** An amber beer mug under warm white foam, two blocks across and two up. */
    public static final Design BEER = Design.blank(2, 2).withTubes(restyled(shape(Shape.BEER_MUG, INSET, INSET, ROOM,
        ROOM, AMBER), 2, WARM_WHITE, Effect.STEADY));
    /** A turquoise coffee cup with warm white steam that writes on, two blocks across and two up. */
    public static final Design COFFEE = Design.blank(2, 2).withTubes(restyled(shape(Shape.COFFEE_CUP, INSET, INSET,
        ROOM, ROOM, TURQUOISE), 2, WARM_WHITE, Effect.WRITE_ON));
    /** A lemon pizza slice with an orange crust and neon red pepperoni that blinks, two blocks across and two up. */
    public static final Design PIZZA = Design.blank(2, 2).withTubes(restyled(restyled(shape(Shape.PIZZA_SLICE, INSET,
        INSET, ROOM, ROOM, LEMON), 1, ORANGE, Effect.STEADY), 2, NEON_RED, Effect.BLINK));
    /** A pink heart that pulses, two blocks across and two up. */
    public static final Design HEART = Design.blank(2, 2).withTubes(lit(shape(Shape.HEART, INSET, INSET, ROOM, ROOM,
        PINK), Effect.PULSE));
    /** A blacklight crescent moon with two lemon stars by it that flicker, two blocks across and two up. */
    public static final Design MOON_AND_STARS = Design.blank(2, 2).withTubes(moonAndStars());
    /** A cyan cloud with a lemon lightning bolt under it that flickers, two blocks across and two up. */
    public static final Design STORM_CLOUD = Design.blank(2, 2).withTubes(stormCloud());

    /** Every template with its id, in the order the library lists them. */
    public static final List<Template> NAMED = List.of(new Template("open", OPEN),
        new Template("shop_frame", SHOP_FRAME), new Template("arrow", ARROW), new Template("cocktail", COCKTAIL),
        new Template("beer", BEER), new Template("coffee", COFFEE), new Template("pizza", PIZZA),
        new Template("heart", HEART), new Template("moon_and_stars", MOON_AND_STARS),
        new Template("storm_cloud", STORM_CLOUD));
    /** Every template, in the order the library lists them. */
    public static final List<Design> ALL = NAMED.stream().map(Template::design).toList();

    private Templates() {
    }

    /**
     * A shape's tubes at its own proportions, as large as fits a room so many pixels across and up from a left and
     * bottom, in its middle, in a color, steady.
     */
    private static List<Tube> shape(Shape shape, int left, int bottom, int across, int up, int color) {
        Box fit = Shapes.centered(shape, across, up);
        Box moved = new Box(fit.fromX() + left, fit.fromY() + bottom, fit.toX() + left, fit.toY() + bottom);
        return Shapes.filled(shape, moved, color, Thickness.REGULAR);
    }

    /** Tubes all lit so. */
    private static List<Tube> lit(List<Tube> tubes, Effect effect) {
        return tubes.stream().map(tube -> tube.withEffect(effect)).toList();
    }

    /** A shape's tubes from one of them on, as its foam, steam or toppings, in another color and lit so. */
    private static List<Tube> restyled(List<Tube> tubes, int from, int color, Effect effect) {
        List<Tube> styled = new ArrayList<>(tubes.subList(0, from));
        tubes.subList(from, tubes.size()).forEach(tube -> styled.add(tube.withColor(color).withEffect(effect)));
        return List.copyOf(styled);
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
        List<Tube> tubes = new ArrayList<>(shape(Shape.COCKTAIL_GLASS, 3, 3, 26, 26, PINK));
        tubes.add(Tube.open(LEMON, List.of(Point.sharp(13, 21), Point.sharp(22, 31))).withThickness(Thickness.THIN)
            .withEffect(Effect.BLINK));
        return tubes;
    }

    /** A crescent moon at the left, steady, and a star above at its right and a smaller one under it, flickering. */
    private static List<Tube> moonAndStars() {
        List<Tube> tubes = new ArrayList<>(shape(Shape.CRESCENT_MOON, 4, 6, 15, 20, BLACKLIGHT));
        tubes.addAll(lit(shape(Shape.SPARKLE, 18, 17, 11, 11, LEMON), Effect.FLICKER));
        tubes.addAll(lit(shape(Shape.SPARKLE, 21, 5, 7, 7, LEMON), Effect.FLICKER));
        return tubes;
    }

    /** A cloud across the top, steady, and a lightning bolt under its middle, flickering. */
    private static List<Tube> stormCloud() {
        List<Tube> tubes = new ArrayList<>(shape(Shape.CLOUD, 3, 13, 26, 17, CYAN));
        tubes.addAll(lit(shape(Shape.LIGHTNING_BOLT, 11, 1, 10, 11, LEMON), Effect.FLICKER));
        return tubes;
    }
}
