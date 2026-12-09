package dev.neonart.templates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Palette;
import dev.neonart.templates.rules.Templates;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * The designs that come with the mod load, which the designer's library is the first to ask of in the game, and are
 * designs like any other: saved, sent and within the bytes a design takes, and drawn in the palette's colors alone.
 */
class TemplatesTest {
    @Test
    void eachIsDrawnInThePalettesColorsAlone() {
        for (Design template : Templates.ALL) {
            template.tubes().forEach(tube -> assertTrue(Palette.has(tube.color()), () -> Palette.hex(tube.color())));
        }
    }

    @Test
    void eachIsDrawnOnAndTravelsAsAnyDesign() {
        for (Design template : Templates.ALL) {
            assertFalse(template.isBlank(), template::toString);
            var saved = DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, template).getOrThrow();
            assertEquals(template, DesignCodecs.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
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
        assertEquals(List.of("open 4x2", "shop_frame 4x2", "arrow 3x1", "cocktail 2x2", "beer 2x2", "coffee 2x2",
            "pizza 2x2", "heart 2x2", "moon_and_stars 2x2", "storm_cloud 2x2"), grids);
        assertEquals(Templates.ALL, Templates.NAMED.stream().map(Templates.Template::design).toList());
    }

    /** Between them the templates light every effect, each but pulse on two of them, and none of them is all steady. */
    @Test
    void theTemplatesShowEveryEffect() {
        Map<Effect, Long> shownOn = Templates.ALL.stream().flatMap(design -> design.tubes().stream().map(Tube::effect)
            .distinct()).collect(Collectors.groupingBy(effect -> effect, () -> new EnumMap<>(Effect.class),
            Collectors.counting()));
        assertEquals(Map.of(Effect.STEADY, 8L, Effect.CHASE, 2L, Effect.BLINK, 2L, Effect.FLICKER, 2L,
            Effect.WRITE_ON, 1L, Effect.PULSE, 1L), shownOn);
        List<String> steady = Templates.NAMED.stream().filter(template -> template.design().tubes().stream()
            .allMatch(tube -> tube.effect() == Effect.STEADY)).map(Templates.Template::id).toList();
        assertEquals(List.of("shop_frame", "beer"), steady, "the frame to letter in, and beer, which burns steady");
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

    // Each tube's color and effect, in order.
    private static List<String> looks(Design design) {
        return design.tubes().stream().map(tube -> Palette.hex(tube.color()).substring(1) + " " + tube.effect())
            .toList();
    }
}
