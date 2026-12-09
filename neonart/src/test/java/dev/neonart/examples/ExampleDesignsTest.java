package dev.neonart.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Palette;
import dev.neonart.examples.rules.ExampleDesigns;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The designs that come with the mod load, which the designer's library is the first to ask of in the game, and are
 * designs like any other: saved, sent and within the bytes a design takes, and drawn in the palette's colors alone.
 */
class ExampleDesignsTest {
    @Test
    void eachIsDrawnInThePalettesColorsAlone() {
        for (Design example : ExampleDesigns.ALL) {
            example.tubes().forEach(tube -> assertTrue(Palette.has(tube.color()), () -> Palette.hex(tube.color())));
        }
    }

    @Test
    void eachIsDrawnOnAndTravelsAsAnyDesign() {
        for (Design example : ExampleDesigns.ALL) {
            assertFalse(example.isBlank(), example::toString);
            var saved = DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, example).getOrThrow();
            assertEquals(example, DesignCodecs.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
            ByteBuf buffer = Unpooled.buffer();
            try {
                DesignCodecs.STREAM_CODEC.encode(buffer, example);
                assertEquals(example, DesignCodecs.STREAM_CODEC.decode(buffer));
            } finally {
                buffer.release();
            }
            assertTrue(DesignCodecs.bytes(example) <= DesignCodecs.MOST_BYTES, example::toString);
        }
    }

    @Test
    void eachIsNamedOnItsGrid() {
        List<String> grids = ExampleDesigns.NAMED.stream().map(example -> example.id() + " " + example.design().width()
            + "x" + example.design().height()).toList();
        assertEquals(List.of("open 4x2", "heart 1x1", "cocktail_glass 2x2", "arrow 2x1", "shop_frame 4x2",
            "framed_star 3x2"), grids);
        assertEquals(ExampleDesigns.ALL, ExampleDesigns.NAMED.stream().map(ExampleDesigns.Example::design).toList());
    }

    /** OPEN's letters are set in its frame, the text tool's way: the frame, then a tube for each letter's stroke. */
    @Test
    void openIsLetteredInsideItsFrame() {
        List<Tube> tubes = ExampleDesigns.OPEN.tubes();
        Tube frame = tubes.get(0);
        assertTrue(tubes.size() >= 5, () -> tubes.size() + " tubes");
        for (Tube letter : tubes.subList(1, tubes.size())) {
            assertEquals(0xFF3A1A, letter.color(), "in neon red");
            for (Point point : letter.points()) {
                assertTrue(point.x() > 2 && point.x() < 62 && point.y() > 2 && point.y() < 30, point::toString);
            }
        }
        assertEquals(0x1FE6FF, frame.color(), "a cyan frame");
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

    /** The glass is the shapes panel's, its three strokes, with a straw in it, every point on the grid. */
    @Test
    void theCocktailGlassIsTheShapesWithAStraw() {
        List<Tube> tubes = ExampleDesigns.COCKTAIL_GLASS.tubes();
        assertEquals(4, tubes.size());
        assertEquals(0xFF2D6E, tubes.get(3).color(), "a rose straw");
        for (Tube tube : tubes) {
            for (Point point : tube.points()) {
                assertTrue(point.x() >= 0 && point.x() <= 32 && point.y() >= 0 && point.y() <= 32, point::toString);
            }
        }
    }
}
