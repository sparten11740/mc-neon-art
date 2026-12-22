package dev.neonart.templates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Palette;
import dev.neonart.templates.rules.Templates;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.EnumMap;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * The designs that come with the mod load, which the designer's library is the first to ask of in the game, and are
 * designs like any other: saved, sent and within the bytes a design takes, and drawn in the palette's colors alone.
 */
class TemplatesTest {
    // The cocktails sign's circle and glasses, before its word: two arcs, seven tubes of the hurricane and five of the
    // martini.
    private static final int GLASSES = 14;

    @Test
    void eachIsDrawnInThePalettesColorsAlone() {
        for (Design template : Templates.ALL) {
            template.tubes().forEach(tube -> assertTrue(Palette.has(tube.color()), () -> Palette.hex(tube.color())));
        }
    }

    @Test
    void eachIsDrawnOnAndTravelsAsAnyDesign() throws IOException {
        for (Design template : Templates.ALL) {
            assertFalse(template.isBlank(), template::toString);
            var saved = DesignCodecs.json(template);
            assertEquals(template, DesignCodecs.fromJson(saved));
            ByteBuf buffer = Unpooled.buffer();
            try {
                DesignCodecs.STREAM_CODEC.encode(buffer, template);
                assertEquals(template, DesignCodecs.STREAM_CODEC.decode(buffer));
            } finally {
                buffer.release();
            }
            assertTrue(DesignCodecs.bytes(template) <= DesignCodecs.MOST_BYTES, template::toString);
        }
    }

    @Test
    void eachIsNamedOnItsGrid() {
        List<String> grids = Templates.NAMED.stream().map(template -> template.id() + " " + template.design().width()
            + "x" + template.design().height()).toList();
        assertEquals(List.of("open 4x2", "open_lever 6x2", "closed_lever 6x2", "shop_frame 4x2", "hello 8x3",
            "arrow 3x1", "barber_pole 2x4", "cocktail 2x2", "cocktails 5x4", "beer 2x2", "coffee 2x2", "pizza 2x2",
            "heart 2x2", "music 2x2", "rocket 2x3", "moon_and_stars 2x2", "storm_cloud 2x2"), grids);
        assertEquals(Templates.ALL, Templates.NAMED.stream().map(Templates.Template::design).toList());
    }

    /** Between them the templates light every effect, write-on on one of them and each other on two or more. */
    @Test
    void theTemplatesShowEveryEffect() {
        Map<Effect, Long> shownOn = Templates.ALL.stream().flatMap(design -> design.tubes().stream().map(Tube::effect)
            .distinct()).collect(Collectors.groupingBy(effect -> effect, () -> new EnumMap<>(Effect.class),
            Collectors.counting()));
        assertEquals(Map.of(Effect.STEADY, 15L, Effect.CHASE, 4L, Effect.BLINK, 2L, Effect.FLICKER, 3L,
            Effect.WRITE_ON, 1L, Effect.PULSE, 4L), shownOn);
        List<String> steady = Templates.NAMED.stream().filter(template -> template.design().tubes().stream()
            .allMatch(tube -> tube.effect() == Effect.STEADY)).map(Templates.Template::id).toList();
        assertEquals(List.of("closed_lever", "shop_frame", "hello", "beer"), steady,
            "the closed sign, the frame to letter in, the greeting, and beer, which burns steady");
    }

    /**
     * OPEN and CLOSED for a lever hung between them: OPEN lit only while powered, CLOSED dark while powered, OPEN's
     * colors the other way round, its letters set in its frame and in its middle as OPEN's are.
     */
    @Test
    void openAndClosedSwapOnALever() {
        assertEquals(Switching.ON_WHILE_POWERED, Templates.OPEN_LEVER.switching());
        assertEquals(List.of(6, 2, 6, 2), List.of(Templates.OPEN_LEVER.width(), Templates.OPEN_LEVER.height(),
            Templates.CLOSED_LEVER.width(), Templates.CLOSED_LEVER.height()), "a matched pair, each six blocks by two");
        assertEquals(Templates.CLOSED_LEVER.tubes().get(0).points(),
            Templates.OPEN_LEVER.tubes().get(0).points(), "their frames alike");
        assertEquals("2E6BFF CHASE", looks(Templates.OPEN_LEVER).get(0), "OPEN's argon blue chasing frame");
        assertEquals(Templates.OPEN.tubes().size(), Templates.OPEN_LEVER.tubes().size(), "a frame and OPEN's letters");
        assertEquals(Switching.OFF_WHILE_POWERED, Templates.CLOSED_LEVER.switching());
        assertEquals(Switching.ALWAYS_ON, Templates.OPEN.switching());
        List<Tube> tubes = Templates.CLOSED_LEVER.tubes();
        assertEquals("FF3A1A STEADY", looks(Templates.CLOSED_LEVER).get(0), "a neon red frame");
        assertEquals(94, tubes.get(0).points().stream().mapToInt(Point::x).max().orElseThrow(),
            "the frame across all six blocks, two pixels in");
        assertTrue(tubes.size() >= 7, () -> tubes.size() + " tubes: a frame and CLOSED's six letters");
        for (String letter : looks(Templates.CLOSED_LEVER).subList(1, tubes.size())) {
            assertEquals("2E6BFF STEADY", letter, "argon blue letters");
        }
        assertMiddle(tubes.subList(1, tubes.size()), 96, 32);
    }

    /** Hello is one word set in pink bold Script, steady, in the middle of its eight blocks by three. */
    @Test
    void helloIsOneWordInPinkScript() {
        List<Tube> tubes = Templates.HELLO.tubes();
        assertEquals(4, tubes.size(), "the H's two strokes, and runs welded where its letters join");
        for (Tube run : tubes) {
            assertEquals("FF5CB4 STEADY BOLD", Palette.hex(run.color()).substring(1) + " " + run.effect() + " "
                + run.thickness());
        }
        assertMiddle(tubes, 128, 48);
    }

    /**
     * The barber pole's stripes, red and white in turn, pulse fast two twelfths of a cycle after the one under them,
     * so a wave climbs it; its caps steady argon blue.
     */
    @Test
    void theBarberPolesStripesPulseUpward() {
        List<Tube> tubes = Templates.BARBER_POLE.tubes();
        assertEquals(List.of("2E6BFF STEADY", "2E6BFF STEADY"), looks(Templates.BARBER_POLE).subList(0, 2));
        List<Tube> stripes = tubes.subList(2, tubes.size());
        assertEquals(9, stripes.size());
        double below = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < stripes.size(); k++) {
            Tube stripe = stripes.get(k);
            double height = stripe.points().stream().mapToInt(Point::y).average().orElseThrow();
            assertTrue(height > below, "each stripe above the one before, its pulse later");
            below = height;
            assertEquals(k % 2 == 0 ? 0xFFD8A8 : 0xFF3A1A, stripe.color(), "white at the foot's stub, then red");
            assertEquals(Effect.PULSE, stripe.effect());
            assertEquals(new Timing(Math.floorMod(2 * (k - 1), Timing.STEPS), Speed.FAST), stripe.timing());
            assertTrue(last(stripe.points()).y() > stripe.points().get(0).y(), "rising to the right");
        }
    }

    /**
     * The beamed notes' heads beat fast in turn on steady stems; the rocket's flames chase fast from its nozzle down to
     * their tip, its core half a cycle after them.
     */
    @Test
    void theMusicBeatsAndTheRocketsFlameChases() {
        assertEquals(List.of("FF2BD6 PULSE", "FF2BD6 PULSE", "FF2BD6 STEADY", "FF2BD6 STEADY", "FF2BD6 STEADY"),
            looks(Templates.MUSIC));
        assertEquals(List.of(0, Timing.STEPS / 2), Templates.MUSIC.tubes().subList(0, 2).stream()
            .map(head -> head.timing().delay()).toList(), "in turn");
        assertEquals(List.of("FFD8A8 STEADY", "FFD8A8 STEADY", "FFD8A8 STEADY", "FFD8A8 STEADY", "FF7A10 CHASE",
            "FF7A10 CHASE", "FFE81A FLICKER"), looks(Templates.ROCKET));
        int nozzle = Templates.ROCKET.tubes().get(0).points().stream().mapToInt(Point::y).min().orElseThrow();
        for (Tube flame : Templates.ROCKET.tubes().subList(4, 6)) {
            assertTrue(flame.points().get(0).y() > last(flame.points()).y(), "chasing down from the nozzle");
            assertEquals(2, nozzle - flame.points().get(0).y(), "two pixels under the body, not floating");
        }
        List<Point> core = Templates.ROCKET.tubes().get(6).points();
        assertTrue(core.get(1).y() < core.get(0).y() && core.get(1).y() < last(core).y(), "a V, its tip down");
        assertEquals(List.of(0, 0), Templates.ROCKET.tubes().subList(4, 6).stream()
            .map(flame -> flame.timing().delay()).toList());
        for (Design design : List.of(Templates.MUSIC, Templates.ROCKET)) {
            design.tubes().stream().filter(tube -> tube.effect() != Effect.STEADY)
                .forEach(tube -> assertEquals(Speed.FAST, tube.timing().speed()));
        }
    }

    // Lettering's points in the middle of a grid so many pixels across and up, to a pixel.
    private static void assertMiddle(List<Tube> letters, int across, int up) {
        IntSummaryStatistics x = letters.stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::x)
            .summaryStatistics();
        IntSummaryStatistics y = letters.stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::y)
            .summaryStatistics();
        assertTrue(Math.abs(x.getMin() + x.getMax() - across) <= 1, () -> "across from " + x);
        assertTrue(Math.abs(y.getMin() + y.getMax() - up) <= 1, () -> "up from " + y);
        assertTrue(x.getMin() > 2 && x.getMax() < across - 2 && y.getMin() > 2 && y.getMax() < up - 2,
            "more than two pixels in from the grid's edges");
    }

    /** OPEN's letters are set in its frame, the text tool's way: the frame, then a tube for each letter's stroke. */
    @Test
    void openIsLetteredInsideItsChasingFrame() {
        List<Tube> tubes = Templates.OPEN.tubes();
        Tube frame = tubes.get(0);
        assertTrue(tubes.size() >= 5, () -> tubes.size() + " tubes");
        for (Tube letter : tubes.subList(1, tubes.size())) {
            assertEquals(0xFF3A1A, letter.color(), "in neon red");
            assertEquals(Effect.STEADY, letter.effect(), "steady");
            for (Point point : letter.points()) {
                assertTrue(point.x() > 2 && point.x() < 62 && point.y() > 2 && point.y() < 30, point::toString);
            }
        }
        assertEquals(0x2E6BFF, frame.color(), "an argon blue frame");
        assertEquals(Effect.CHASE, frame.effect(), "that chases");
        int left = tubes.subList(1, tubes.size()).stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::x)
            .min().orElseThrow();
        int right = tubes.subList(1, tubes.size()).stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::x)
            .max().orElseThrow();
        assertTrue(Math.abs(left + right - 64) <= 1, () -> "letters from " + left + " to " + right);
        int bottom = tubes.subList(1, tubes.size()).stream().flatMap(tube -> tube.points().stream())
            .mapToInt(Point::y).min().orElseThrow();
        int top = tubes.subList(1, tubes.size()).stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::y)
            .max().orElseThrow();
        assertTrue(Math.abs(bottom + top - 32) <= 1, () -> "letters from " + bottom + " up to " + top);
    }

    /** The glass is the shapes panel's, its three strokes in pink, with a lemon straw in it that blinks. */
    @Test
    void theCocktailIsAPinkGlassWithABlinkingLemonStraw() {
        List<Tube> tubes = Templates.COCKTAIL.tubes();
        assertEquals(4, tubes.size());
        for (Tube glass : tubes.subList(0, 3)) {
            assertEquals(0xFF5CB4, glass.color(), "a pink glass");
            assertEquals(Effect.STEADY, glass.effect(), "steady");
        }
        assertEquals(0xFFE81A, tubes.get(3).color(), "a lemon straw");
        assertEquals(Effect.BLINK, tubes.get(3).effect(), "that blinks");
        for (Tube tube : tubes) {
            for (Point point : tube.points()) {
                assertTrue(point.x() >= 0 && point.x() <= 32 && point.y() >= 0 && point.y() <= 32, point::toString);
            }
        }
    }

    /**
     * Cocktails: a purple circle, broken either side of its word, round a hurricane glass and a martini glass leaning
     * in to touch, their cherries pulsing half a cycle apart, and COCKTAILS in pink capitals across the circle's foot,
     * under the glasses and reaching past the circle either side.
     */
    @Test
    void theCocktailsToastInACircleOverTheirWord() {
        List<Tube> tubes = Templates.COCKTAILS.tubes();
        assertEquals(List.of("B13CFF STEADY", "B13CFF STEADY", "2E6BFF STEADY", "2E6BFF STEADY", "FFE81A STEADY",
            "1AFF5C STEADY", "FF3A1A PULSE", "FF2BD6 STEADY", "1FE6FF STEADY", "2E6BFF STEADY", "2E6BFF STEADY",
            "A8FF1A STEADY", "FF3A1A STEADY", "FF3A1A PULSE"), looks(Templates.COCKTAILS).subList(0, GLASSES));
        assertEquals(List.of(0, Timing.STEPS / 2), List.of(tubes.get(6).timing().delay(),
            tubes.get(GLASSES - 1).timing().delay()), "the cherries in turn");
        List<Tube> word = tubes.subList(GLASSES, tubes.size());
        assertTrue(word.size() >= 9, "a stroke or more a letter");
        word.forEach(letter -> assertEquals("FF5CB4 STEADY", Palette.hex(letter.color()).substring(1) + " "
            + letter.effect()));
        IntSummaryStatistics letters = word.stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::x)
            .summaryStatistics();
        IntSummaryStatistics circle = tubes.get(0).points().stream().mapToInt(Point::x).summaryStatistics();
        assertTrue(Math.abs(letters.getMin() + letters.getMax() - 80) <= 1, "the word in the middle across");
        assertTrue(letters.getMin() < circle.getMin() && letters.getMax() > circle.getMax(), "past the circle");
        int top = word.stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::y).max().orElseThrow();
        int glasses = tubes.subList(2, GLASSES).stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::y)
            .min().orElseThrow();
        assertTrue(top < glasses, () -> "the word up to " + top + ", under the glasses from " + glasses);
    }

    /** The foam, steam and toppings are a shape's last strokes, each in its own color, lit their own way. */
    @Test
    void theFoodAndDrinkKeepEveryStrokeOfTheirShapes() {
        assertEquals(List.of("FFB000 STEADY", "FFB000 STEADY", "FFD8A8 STEADY"), looks(Templates.BEER));
        assertEquals(List.of("00FFC4 STEADY", "00FFC4 STEADY", "FFD8A8 WRITE_ON", "FFD8A8 WRITE_ON"),
            looks(Templates.COFFEE));
        assertEquals(List.of("FFE81A STEADY", "FF7A10 STEADY", "FF3A1A BLINK", "FF3A1A BLINK", "FF3A1A BLINK"),
            looks(Templates.PIZZA));
        assertEquals(List.of("6A1BFF STEADY", "FFE81A FLICKER", "FFE81A FLICKER"), looks(Templates.MOON_AND_STARS));
        assertEquals(List.of("1FE6FF STEADY", "FFE81A FLICKER"), looks(Templates.STORM_CLOUD));
    }

    private static Point last(List<Point> points) {
        return points.get(points.size() - 1);
    }

    // Each tube's color and effect, in order.
    private static List<String> looks(Design design) {
        return design.tubes().stream().map(tube -> Palette.hex(tube.color()).substring(1) + " " + tube.effect())
            .toList();
    }
}
