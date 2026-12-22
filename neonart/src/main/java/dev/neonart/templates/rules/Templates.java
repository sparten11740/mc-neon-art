package dev.neonart.templates.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.shapes.rules.Shapes.Box;
import java.util.ArrayList;
import java.util.List;

/**
 * The templates that come with the mod (docs/backlog/12-saved-designs.md), listed in the designer's library under
 * Templates, so a sign can be hung, or begun, without drawing one: seventeen common neon signs in the palette's
 * colors, each lit with its effects, shop fronts first, then food and drink, then decor
 * (docs/backlog/22-more-templates.md). Each is named by an id, which the library's words name it by. Their words are
 * set by {@link Lettering}, and the pictures are the shapes panel's ({@link Shapes}) where one fits, as the designer
 * would set and place them.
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
    private static final int LIME = 0xA8FF1A;
    private static final int GREEN = 0x1AFF5C;
    private static final int PURPLE = 0xB13CFF;
    private static final int MAGENTA = 0xFF2BD6;
    private static final int PINK = 0xFF5CB4;
    // The room a frame keeps from the grid's edge, and a rounded frame's corner, in pixels.
    private static final int INSET = 2;
    private static final int CORNER = 3;
    // The pixels across and up of a two-block square grid, and the room inside its inset.
    private static final int SQUARE = 32;
    private static final int ROOM = SQUARE - 2 * INSET;
    // The cocktails sign's circle: its middle, across and up, and its radius, in pixels.
    private static final int RING_X = 40;
    private static final int RING_Y = 32;
    private static final int RING = 29;
    // A barber pole's whole stripes, between the two cut short.
    private static final int BARBER_STRIPES = 7;

    /** A template and the id its name goes by. */
    public record Template(String id, Design design) {
    }

    /** OPEN in neon red bold letters in an argon blue rounded frame that chases, four blocks across and two up. */
    public static final Design OPEN = lettered(Design.blank(4, 2).withTube(rounded(ARGON_BLUE, INSET, INSET,
        64 - INSET, 32 - INSET).withEffect(Effect.CHASE)), "OPEN", 16, NEON_RED);
    /**
     * OPEN as {@link #OPEN} letters and frames it, six blocks across and two up as {@link #CLOSED_LEVER} is, lit only
     * while powered: to hang beside or over it, a block apart, a lever between, the two a matched pair.
     */
    public static final Design OPEN_LEVER = lettered(Design.blank(6, 2).withTube(rounded(ARGON_BLUE, INSET, INSET,
        96 - INSET, 32 - INSET).withEffect(Effect.CHASE)), "OPEN", 16, NEON_RED)
        .withSwitching(Switching.ON_WHILE_POWERED);
    /**
     * CLOSED in argon blue bold letters in a neon red rounded frame, steady, six blocks across and two up, dark while
     * powered: OPEN's colors the other way round, so the two tell open from closed by color before they are read.
     */
    public static final Design CLOSED_LEVER = lettered(Design.blank(6, 2).withTube(rounded(NEON_RED, INSET, INSET,
        96 - INSET, 32 - INSET)), "CLOSED", 16, ARGON_BLUE).withSwitching(Switching.OFF_WHILE_POWERED);
    /**
     * A shop frame on a dark board, four blocks across and two up: a warm white rounded frame round a thin pink one,
     * the room inside for a name.
     */
    public static final Design SHOP_FRAME = Design.blank(4, 2).withBacking(Backing.BOARD).withTubes(List.of(
        rounded(WARM_WHITE, INSET, INSET, 64 - INSET, 32 - INSET),
        Tube.loop(PINK, List.of(Point.sharp(6, 6), Point.sharp(58, 6), Point.sharp(58, 26), Point.sharp(6, 26)))
            .withThickness(Thickness.THIN)));
    /**
     * Hello in pink bold Script, steady, 40 pixels high on eight blocks across and three up, large enough that its
     * l's loops stay open: one word in one color, its runs welded where its letters join.
     */
    public static final Design HELLO = lettered(Design.blank(8, 3), Lettering.Style.SCRIPT, "Hello", 40, PINK,
        Thickness.BOLD);
    /** A magenta arrow pointing right that chases toward its tip, three blocks across. */
    public static final Design ARROW = Design.blank(3, 1).withTubes(List.of(
        Tube.open(MAGENTA, List.of(Point.sharp(3, 8), Point.sharp(44, 8))).withEffect(Effect.CHASE),
        Tube.open(MAGENTA, List.of(Point.sharp(37, 14), Point.sharp(44, 8), Point.sharp(37, 2)))
            .withEffect(Effect.CHASE)));
    /**
     * A barber pole two blocks across and four up: neon red and warm white stripes between argon blue caps, pulsing
     * fast one after another from the bottom up, so a wave of light climbs it as a turning pole's stripes do.
     */
    public static final Design BARBER_POLE = Design.blank(2, 4).withTubes(barberPole());
    /** A pink cocktail glass with a lemon straw in it that blinks, two blocks across and two up. */
    public static final Design COCKTAIL = Design.blank(2, 2).withTubes(cocktail());
    /**
     * COCKTAILS in pink capitals across the foot of a purple circle, five blocks across and four up: in the circle a
     * lemon hurricane glass, its straw, cherry and paper umbrella in it, and a lime martini glass with a cherry lean in
     * to touch rims, their cherries pulsing in turn. The circle stops either side of the word, which reaches past it.
     */
    public static final Design COCKTAILS = letteredAt(Design.blank(5, 4).withTubes(cocktails()),
        Lettering.Style.TUBE, "COCKTAILS", 10, 22, PINK, Thickness.REGULAR);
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
    /** Two magenta notes beamed together, their heads beating in turn, fast, two blocks across and two up. */
    public static final Design MUSIC = Design.blank(2, 2).withTubes(music());
    /**
     * A warm white rocket, its orange flame chasing out from under it round a flickering lemon V, fast, two blocks
     * across and three up.
     */
    public static final Design ROCKET = Design.blank(2, 3).withTubes(rocket());
    /** A blacklight crescent moon with two lemon stars by it that flicker, two blocks across and two up. */
    public static final Design MOON_AND_STARS = Design.blank(2, 2).withTubes(moonAndStars());
    /** A cyan cloud with a lemon lightning bolt under it that flickers, two blocks across and two up. */
    public static final Design STORM_CLOUD = Design.blank(2, 2).withTubes(stormCloud());

    /** Every template with its id, in the order the library lists them. */
    public static final List<Template> NAMED = List.of(new Template("open", OPEN),
        new Template("open_lever", OPEN_LEVER), new Template("closed_lever", CLOSED_LEVER),
        new Template("shop_frame", SHOP_FRAME), new Template("hello", HELLO), new Template("arrow", ARROW),
        new Template("barber_pole", BARBER_POLE), new Template("cocktail", COCKTAIL),
        new Template("cocktails", COCKTAILS), new Template("beer", BEER),
        new Template("coffee", COFFEE), new Template("pizza", PIZZA), new Template("heart", HEART),
        new Template("music", MUSIC), new Template("rocket", ROCKET), new Template("moon_and_stars", MOON_AND_STARS),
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

    /** A design with a line set in bold capitals in its middle, so many pixels high, as the text tool sets it. */
    private static Design lettered(Design design, String line, int height, int color) {
        return lettered(design, Lettering.Style.TUBE, line, height, color, Thickness.BOLD);
    }

    /**
     * A design with a line set in a style and thickness in its middle, so many pixels high, as the text tool sets it.
     */
    private static Design lettered(Design design, Lettering.Style style, String line, int height, int color,
        Thickness thickness) {
        Lettering.Bounds box = Lettering.bounds(style, line, height, 0, 0).orElseThrow();
        return letteredAt(design, style, line, height, (design.pixelsUp() - box.bottom() - box.top()) / 2, color,
            thickness);
    }

    /**
     * A design with a line set in a style and thickness in its middle across, so many pixels high, its top so many
     * pixels up, as the text tool sets it.
     */
    private static Design letteredAt(Design design, Lettering.Style style, String line, int height, int top,
        int color, Thickness thickness) {
        Lettering.Bounds box = Lettering.bounds(style, line, height, 0, 0).orElseThrow();
        int x = (design.pixelsAcross() - box.left() - box.right()) / 2;
        List<Tube> tubes = new ArrayList<>(design.tubes());
        tubes.addAll(Lettering.set(style, design, line, height, x, top, color, thickness));
        return design.withTubes(tubes);
    }

    /** The cocktail glass from the shapes panel, three pixels in from a two-block grid's edges, and a straw in it. */
    private static List<Tube> cocktail() {
        List<Tube> tubes = new ArrayList<>(shape(Shape.COCKTAIL_GLASS, 3, 3, 26, 26, PINK));
        tubes.add(Tube.open(LEMON, List.of(Point.sharp(13, 21), Point.sharp(22, 31))).withThickness(Thickness.THIN)
            .withEffect(Effect.BLINK));
        return tubes;
    }

    /**
     * The circle round the cocktails sign, broken either side of its word, and the two glasses toasting in it: the
     * hurricane leaning right, the martini left.
     */
    private static List<Tube> cocktails() {
        List<Tube> tubes = new ArrayList<>(List.of(arc(PURPLE, 72, 288), arc(PURPLE, -36, 36)));
        tubes.addAll(hurricane(new Pose(26, 26, 12)));
        tubes.addAll(martini(new Pose(54, 26, -15)));
        return tubes;
    }

    /**
     * An arc of the cocktails sign's circle, between two angles in degrees counted counterclockwise from its foot,
     * through a point every twenty degrees or so.
     */
    private static Tube arc(int color, int from, int to) {
        int steps = Math.max(2, (to - from) / 20);
        List<Point> points = new ArrayList<>();
        for (int step = 0; step <= steps; step++) {
            double angle = Math.toRadians(from + (to - from) * step / (double) steps);
            points.add(Point.smooth((int) Math.round(RING_X + RING * Math.sin(angle)),
                (int) Math.round(RING_Y - RING * Math.cos(angle))));
        }
        return Tube.open(color, Tube.withoutRepeats(points, false));
    }

    /**
     * A hurricane glass: an argon blue foot and wavy stem, a lemon bowl bulging and pinched, a green straw in it and a
     * neon red cherry on its rim, pulsing, and a paper umbrella, magenta on a cyan stick.
     */
    private static List<Tube> hurricane(Pose pose) {
        return List.of(
            pose.open(ARGON_BLUE, false, -5, 0, 5, 0),
            pose.open(ARGON_BLUE, true, 0, 1, -2, 3, 2, 5, -1, 7, 0, 8),
            pose.loop(LEMON, true, -6, 24, -3, 19, -5, 13, -3, 9, 0, 8, 3, 9, 5, 13, 3, 19, 6, 24),
            pose.open(GREEN, false, 1, 11, -5, 30),
            pose.loop(NEON_RED, true, -8, 22, -10, 24, -8, 26, -6, 24).withEffect(Effect.PULSE),
            pose.loop(MAGENTA, true, 1, 27, 6, 31, 11, 27),
            pose.open(CYAN, false, 6, 29, 3, 20));
    }

    /**
     * A martini glass: an argon blue foot and stem, a lime cone, and a neon red cherry on a stick in it, pulsing half a
     * cycle after the hurricane's.
     */
    private static List<Tube> martini(Pose pose) {
        return List.of(
            pose.open(ARGON_BLUE, false, -6, 0, 6, 0),
            pose.open(ARGON_BLUE, false, 0, 1, 0, 11),
            pose.loop(LIME, false, -9, 23, 9, 23, 0, 11),
            pose.open(NEON_RED, false, -2, 15, 4, 25),
            pose.loop(NEON_RED, true, 4, 25, 2, 27, 4, 29, 6, 27).withEffect(Effect.PULSE)
                .withTiming(Timing.NONE.withDelay(Timing.STEPS / 2)));
    }

    /**
     * Where a glass stands and how it leans: the middle of its foot, in pixels, and the degrees it tips clockwise
     * about it. Its tubes are drawn upright from that middle, x and y in turn, and tipped with it to the nearest pixel.
     */
    private record Pose(int x, int y, double degrees) {
        Tube open(int color, boolean smooth, int... xy) {
            return Tube.open(color, Tube.withoutRepeats(points(smooth, xy), false));
        }

        Tube loop(int color, boolean smooth, int... xy) {
            return Tube.loop(color, Tube.withoutRepeats(points(smooth, xy), true));
        }

        private List<Point> points(boolean smooth, int... xy) {
            double cos = Math.cos(Math.toRadians(degrees));
            double sin = Math.sin(Math.toRadians(degrees));
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < xy.length; i += 2) {
                points.add(new Point((int) Math.round(x + xy[i] * cos + xy[i + 1] * sin),
                    (int) Math.round(y - xy[i] * sin + xy[i + 1] * cos), !smooth));
            }
            return points;
        }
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

    /**
     * A barber pole's caps, a plain one at the foot and a domed one on top, and its stripes rising to the right
     * between them, red and white in turn, the ends of the two beyond them cut short at the pole's middle, so the
     * stripes fill a column: each pulsing fast two twelfths of a cycle after the one under it.
     */
    private static List<Tube> barberPole() {
        List<Tube> tubes = new ArrayList<>();
        tubes.add(Tube.loop(ARGON_BLUE, List.of(Point.sharp(7, 2), Point.sharp(25, 2), Point.sharp(25, 7),
            Point.sharp(7, 7))));
        tubes.add(Tube.loop(ARGON_BLUE, List.of(Point.sharp(7, 55), Point.sharp(25, 55), Point.smooth(24, 58),
            Point.smooth(16, 61), Point.smooth(8, 58))));
        tubes.add(stripe(-1, List.of(Point.sharp(16, 11), Point.sharp(23, 15))));
        for (int k = 0; k < BARBER_STRIPES; k++) {
            tubes.add(stripe(k, List.of(Point.sharp(9, 12 + 5 * k), Point.sharp(23, 20 + 5 * k))));
        }
        tubes.add(stripe(BARBER_STRIPES, List.of(Point.sharp(9, 47), Point.sharp(16, 51))));
        return tubes;
    }

    // A barber pole's stripe, by its place from the foot: red at even places, white at odd, pulsing in its turn.
    private static Tube stripe(int k, List<Point> points) {
        int color = Math.floorMod(k, 2) == 0 ? NEON_RED : WARM_WHITE;
        return Tube.open(color, points).withThickness(Thickness.BOLD).withEffect(Effect.PULSE)
            .withTiming(new Timing(Math.floorMod(2 * k, Timing.STEPS), Speed.FAST));
    }

    /**
     * Two notes' heads, drawn after the shapes panel's music note's, beating in turn half a cycle apart, on their
     * stems, joined at the top by a bold beam.
     */
    private static List<Tube> music() {
        Timing beat = new Timing(0, Speed.FAST);
        return List.of(
            Tube.loop(MAGENTA, List.of(Point.smooth(5, 6), Point.smooth(8, 4), Point.smooth(13, 5),
                Point.smooth(14, 8), Point.smooth(11, 10), Point.smooth(6, 9))).withEffect(Effect.PULSE)
                .withTiming(beat),
            Tube.loop(MAGENTA, List.of(Point.smooth(18, 10), Point.smooth(21, 8), Point.smooth(26, 9),
                Point.smooth(27, 12), Point.smooth(24, 14), Point.smooth(19, 13))).withEffect(Effect.PULSE)
                .withTiming(beat.withDelay(Timing.STEPS / 2)),
            Tube.open(MAGENTA, List.of(Point.sharp(14, 8), Point.sharp(14, 25))),
            Tube.open(MAGENTA, List.of(Point.sharp(27, 12), Point.sharp(27, 28))),
            Tube.open(MAGENTA, List.of(Point.sharp(14, 25), Point.sharp(27, 28))).withThickness(Thickness.BOLD));
    }

    /**
     * A rocket's body with a porthole and two fins, steady, and its flame under it: two orange sides chasing fast
     * out of its nozzle round a lemon V that flickers.
     */
    private static List<Tube> rocket() {
        Timing flame = new Timing(0, Speed.FAST);
        return List.of(
            Tube.loop(WARM_WHITE, List.of(Point.sharp(16, 45), Point.smooth(20, 41), Point.sharp(22, 35),
                Point.sharp(22, 20), Point.sharp(10, 20), Point.sharp(10, 35), Point.smooth(12, 41))),
            Tube.loop(WARM_WHITE, List.of(Point.smooth(18, 32), Point.smooth(16, 34), Point.smooth(14, 32),
                Point.smooth(16, 30))),
            Tube.open(WARM_WHITE, List.of(Point.sharp(10, 27), Point.sharp(5, 20), Point.sharp(5, 15),
                Point.sharp(10, 20))),
            Tube.open(WARM_WHITE, List.of(Point.sharp(22, 27), Point.sharp(27, 20), Point.sharp(27, 15),
                Point.sharp(22, 20))),
            Tube.open(ORANGE, List.of(Point.sharp(12, 18), Point.smooth(12, 11), Point.sharp(16, 3)))
                .withEffect(Effect.CHASE).withTiming(flame),
            Tube.open(ORANGE, List.of(Point.sharp(20, 18), Point.smooth(20, 11), Point.sharp(16, 3)))
                .withEffect(Effect.CHASE).withTiming(flame),
            Tube.open(LEMON, List.of(Point.sharp(14, 16), Point.sharp(16, 9), Point.sharp(18, 16)))
                .withEffect(Effect.FLICKER).withTiming(flame));
    }
}
