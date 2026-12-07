package dev.neonart.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A design round-trips through both codecs, and each refuses one past the limits. */
class DesignCodecsTest {
    private static final Design HEART_AND_LINE = Design.blank(2, 1).withBacking(Backing.BOARD).withTubes(List.of(
        new Tube(List.of(Point.sharp(8, 2), Point.smooth(2, 9), Point.sharp(8, 11), Point.smooth(14, 9)), true,
            0xFF2D95, Thickness.BOLD, Effect.STEADY),
        Tube.open(0x40E0FF, List.of(Point.sharp(18, 4), Point.smooth(32, 16)))));

    private static JsonElement saved(Design design) {
        return DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow();
    }

    private static boolean loads(JsonElement json) {
        return DesignCodecs.CODEC.parse(JsonOps.INSTANCE, json).result().isPresent();
    }

    @Test
    void aDesignRoundTripsThroughTheSavedForm() {
        Design loaded = DesignCodecs.CODEC.parse(JsonOps.INSTANCE, saved(HEART_AND_LINE)).getOrThrow();
        assertEquals(HEART_AND_LINE, loaded);
    }

    @Test
    void kindsAreSavedByNameInLowerCaseAndDefaultsLeftOut() {
        JsonObject json = saved(HEART_AND_LINE).getAsJsonObject();
        assertEquals("board", json.get("backing").getAsString());
        JsonObject tube = json.getAsJsonArray("tubes").get(0).getAsJsonObject();
        assertEquals("bold", tube.get("thickness").getAsString());
        assertTrue(!tube.has("effect"), "steady, the default, is left out");
        assertTrue(!json.getAsJsonArray("tubes").get(1).getAsJsonObject().has("thickness"), "regular is left out");
    }

    @Test
    void aNameNotKnownReadsAsTheDefaultAndTheRestStillLoads() {
        JsonObject json = saved(HEART_AND_LINE).getAsJsonObject();
        JsonObject tube = json.getAsJsonArray("tubes").get(0).getAsJsonObject();
        tube.addProperty("effect", "disco");
        tube.addProperty("thickness", "enormous");
        json.addProperty("backing", "velvet");
        Design loaded = DesignCodecs.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(Effect.STEADY, loaded.tubes().get(0).effect());
        assertEquals(Thickness.REGULAR, loaded.tubes().get(0).thickness());
        assertEquals(Backing.NONE, loaded.backing());
        assertEquals(HEART_AND_LINE.tubes().get(0).points(), loaded.tubes().get(0).points());
    }

    @Test
    void aSizePastTheLimitsIsRefused() {
        JsonObject json = saved(Design.blank(1, 1)).getAsJsonObject();
        json.addProperty("width", 9);
        assertTrue(!loads(json));
        json.addProperty("width", 5);
        json.addProperty("height", 5);
        assertTrue(!loads(json));
    }

    @Test
    void aPointOffTheGridIsRefused() {
        JsonObject json = saved(HEART_AND_LINE).getAsJsonObject();
        JsonArray points = json.getAsJsonArray("tubes").get(1).getAsJsonObject().getAsJsonArray("points");
        points.set(1, JsonParser.parseString(Integer.toString(DesignCodecs.pack(Point.smooth(33, 16)))));
        assertTrue(!loads(json));
    }

    @Test
    void aPackedPointWithUnknownBitsIsRefused() {
        JsonObject json = saved(HEART_AND_LINE).getAsJsonObject();
        JsonArray points = json.getAsJsonArray("tubes").get(1).getAsJsonObject().getAsJsonArray("points");
        points.set(0, JsonParser.parseString(Integer.toString(1 << 20)));
        assertTrue(!loads(json));
    }

    @Test
    void tooManyTubesAreRefused() {
        JsonObject json = saved(HEART_AND_LINE).getAsJsonObject();
        JsonArray tubes = json.getAsJsonArray("tubes");
        JsonElement one = tubes.get(1);
        for (int more = tubes.size(); more <= 64; more++) {
            tubes.add(one);
        }
        assertTrue(!loads(json));
    }

    @Test
    void aPackedPointHoldsItsPlaceAndItsCorner() {
        for (Point point : List.of(Point.sharp(0, 0), Point.smooth(128, 96), Point.sharp(17, 3))) {
            int packed = DesignCodecs.pack(point);
            assertTrue(DesignCodecs.isPacked(packed));
            assertEquals(point, DesignCodecs.unpack(packed));
        }
    }

    @Test
    void aDesignRoundTripsOverTheNetwork() {
        ByteBuf buffer = Unpooled.buffer();
        DesignCodecs.STREAM_CODEC.encode(buffer, HEART_AND_LINE);
        assertEquals(HEART_AND_LINE, DesignCodecs.STREAM_CODEC.decode(buffer));
    }

    @Test
    void aDesignPastTheLimitsIsRefusedOverTheNetwork() {
        JsonObject json = saved(HEART_AND_LINE).getAsJsonObject();
        json.addProperty("height", 7);
        ByteBuf buffer = Unpooled.buffer();
        com.mojang.serialization.Codec<JsonElement> raw = com.mojang.serialization.Codec.PASSTHROUGH
            .xmap(dynamic -> dynamic.convert(JsonOps.INSTANCE).getValue(),
                element -> new com.mojang.serialization.Dynamic<>(JsonOps.INSTANCE, element));
        net.minecraft.network.codec.ByteBufCodecs.fromCodec(raw).encode(buffer, json);
        assertThrows(RuntimeException.class, () -> DesignCodecs.STREAM_CODEC.decode(buffer));
    }
}
