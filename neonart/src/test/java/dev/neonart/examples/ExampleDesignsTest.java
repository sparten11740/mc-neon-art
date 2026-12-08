package dev.neonart.examples;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.examples.rules.ExampleDesigns;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The designs that come with the mod load, which the creative tab is the first to ask of in the game, and are designs
 * like any other: saved, sent and within the bytes a design takes.
 */
class ExampleDesignsTest {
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
    void eachIsOnAGridOfItsOwn() {
        List<String> grids = ExampleDesigns.ALL.stream().map(design -> design.width() + "x" + design.height()).toList();
        assertEquals(List.of("1x1", "2x1", "3x2"), grids);
    }
}
