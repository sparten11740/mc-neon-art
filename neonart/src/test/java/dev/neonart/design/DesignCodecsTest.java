package dev.neonart.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.LitHours;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
//? if >=1.21.1 {
import net.minecraft.network.codec.ByteBufCodecs;
//?} else {
/*import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
*///?}
import org.junit.jupiter.api.Test;

/** A design round-trips through both codecs, each refuses one past the limits, and the largest stays small. */
class DesignCodecsTest {
    /** The most bytes a client may send in one packet of a mod's own (ServerboundCustomPayloadPacket). */
    private static final int MOST_A_CLIENT_SENDS = 32_767;

    private static final Design HEART_AND_LINE = Design.blank(2, 1).withBacking(Backing.BOARD)
        .withSwitching(Switching.ON_WHILE_POWERED).withTubes(List.of(
        new Tube(List.of(Point.sharp(8, 2), Point.smooth(2, 9), Point.sharp(8, 11), Point.smooth(14, 9)), true,
            0xFF2D95, Thickness.BOLD, Effect.STEADY, Timing.NONE),
        Tube.open(0x40E0FF, List.of(Point.sharp(18, 4), Point.smooth(32, 16)))));

    private static JsonObject saved(Design design) {
        return DesignCodecs.json(design).getAsJsonObject();
    }

    private static boolean loads(JsonElement json) {
        return DesignCodecs.CODEC.parse(JsonOps.INSTANCE, json).result().isPresent();
    }

    /** Whether a design in its saved form, sent as a client would send it, is taken over the network. */
    private static boolean arrives(JsonElement json) {
        ByteBuf buffer = Unpooled.buffer();
        Tag tag = JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, json);
        //? if >=1.21.1 {
        ByteBufCodecs.TAG.encode(buffer, tag);
        //?} else
        /*new FriendlyByteBuf(buffer).writeNbt((CompoundTag) tag);*/
        try {
            DesignCodecs.STREAM_CODEC.decode(buffer);
            return true;
        } catch (RuntimeException refused) {
            return false;
        }
    }

    private static JsonObject tube(JsonObject design, int index) {
        return design.getAsJsonArray("tubes").get(index).getAsJsonObject();
    }

    private static JsonArray packed(List<Point> points) {
        JsonArray array = new JsonArray();
        points.forEach(point -> array.add(DesignCodecs.pack(point)));
        return array;
    }

    /** So many points zigzagging between two places, none in a row in the same place. */
    private static List<Point> zigzag(int count) {
        return IntStream.range(0, count).mapToObj(i -> Point.smooth(1 + i % 2, 1)).toList();
    }

    /**
     * The largest design: 8 by 3 blocks, 64 closed tubes of 16 points making 1,024, every point far out on the grid,
     * and every field that can be left out as its default set otherwise, each tube's effect and speed and its switching
     * the one with the longest name, as names are saved in full, each tube's delay its longest, and its lit hours two
     * of two digits.
     */
    private static Design largest() {
        List<Tube> tubes = new ArrayList<>();
        int perTube = Limits.MAX_POINTS / Limits.MAX_TUBES;
        Effect longest = Arrays.stream(Effect.values()).max(Comparator.comparingInt(effect -> effect.name().length()))
            .orElseThrow();
        Speed fastest = Arrays.stream(Speed.values()).filter(speed -> speed != Speed.NORMAL)
            .max(Comparator.comparingInt(speed -> speed.name().length())).orElseThrow();
        Timing timing = new Timing(Timing.STEPS - 1, fastest);
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < perTube; i++) {
                points.add(Point.sharp(127 - i % 2, 47 - i / 2));
            }
            tubes.add(new Tube(points, true, 0xFFFFFF - tube, Thickness.BOLD, longest, timing));
        }
        Switching switching = Arrays.stream(Switching.values())
            .max(Comparator.comparingInt(each -> each.name().length())).orElseThrow();
        return Design.blank(8, 3).withBacking(Backing.BOARD).withSwitching(switching)
            .withLitHours(new LitHours(18, 23)).withTubes(tubes);
    }

    @Test
    void aDesignRoundTripsThroughTheSavedForm() throws IOException {
        Design loaded = DesignCodecs.fromJson(saved(HEART_AND_LINE));
        assertEquals(HEART_AND_LINE, loaded);
    }

    @Test
    void aDesignRoundTripsOverTheNetwork() {
        ByteBuf buffer = Unpooled.buffer();
        DesignCodecs.STREAM_CODEC.encode(buffer, HEART_AND_LINE);
        assertEquals(HEART_AND_LINE, DesignCodecs.STREAM_CODEC.decode(buffer));
    }

    /**
     * The largest design within {@link DesignCodecs#MOST_BYTES} over the network, which is its saved form's NBT written
     * out, so one number serves both: well within what a client may send in one packet.
     */
    @Test
    void theLargestDesignRoundTripsWithinItsBytes() {
        Design largest = largest();
        assertEquals(Limits.MAX_POINTS, largest.pointCount());
        ByteBuf buffer = Unpooled.buffer();
        DesignCodecs.STREAM_CODEC.encode(buffer, largest);
        int bytes = buffer.readableBytes();
        assertEquals(largest, DesignCodecs.STREAM_CODEC.decode(buffer));
        assertTrue(bytes <= DesignCodecs.MOST_BYTES, "the largest design takes " + bytes + " bytes");
        assertEquals(bytes, DesignCodecs.bytes(largest));
        assertTrue(DesignCodecs.MOST_BYTES < MOST_A_CLIENT_SENDS);
        assertTrue(DesignCodecs.bytes(HEART_AND_LINE) < 200, "a small design is small");
    }

    @Test
    void kindsAreSavedByNameInLowerCaseAndDefaultsLeftOut() {
        JsonObject json = saved(HEART_AND_LINE);
        assertEquals("board", json.get("backing").getAsString());
        assertEquals("on_while_powered", json.get("switching").getAsString());
        assertFalse(saved(Design.blank(1, 1)).has("switching"), "always on, the default, is left out");
        assertEquals("bold", tube(json, 0).get("thickness").getAsString());
        assertFalse(tube(json, 0).has("effect"), "steady, the default, is left out");
        assertFalse(tube(json, 1).has("thickness"), "regular is left out");
        assertFalse(tube(json, 1).has("closed"), "open is left out");
        assertFalse(tube(json, 0).has("delay") || tube(json, 0).has("speed"), "no timing is left out");
    }

    @Test
    void everyTimingIsSavedAndLoadsAsItselfItsSpeedByName() throws IOException {
        for (Speed speed : Speed.values()) {
            for (int delay = 0; delay < Timing.STEPS; delay++) {
                Tube tube = HEART_AND_LINE.tubes().get(0).withEffect(Effect.BLINK).withTiming(new Timing(delay, speed));
                Design design = HEART_AND_LINE.withTubes(List.of(tube));
                JsonObject json = saved(design);
                assertEquals(speed == Speed.NORMAL ? null : speed.name().toLowerCase(Locale.ROOT),
                    tube(json, 0).has("speed") ? tube(json, 0).get("speed").getAsString() : null);
                Integer saved = tube(json, 0).has("delay") ? tube(json, 0).get("delay").getAsInt() : null;
                assertEquals(delay == 0 ? null : delay, saved);
                assertEquals(design, DesignCodecs.fromJson(json));
                assertTrue(arrives(json), speed + " at " + delay + " over the network");
            }
        }
    }

    /**
     * A clear acrylic backing is saved as acrylic and loads as itself; read by a version before it, as a name it does
     * not know is, it is no backing (docs/backlog/28-acrylic-and-wire-frame.md).
     */
    @Test
    void acrylicIsSavedByNameAndAnOlderVersionReadsItAsNoBacking() throws IOException {
        Design acrylic = HEART_AND_LINE.withBacking(Backing.ACRYLIC);
        JsonObject json = saved(acrylic);
        assertEquals("acrylic", json.get("backing").getAsString());
        assertEquals(acrylic, DesignCodecs.fromJson(json));
        assertTrue(arrives(json), "over the network");
        json.addProperty("backing", "velvet");
        assertEquals(Backing.NONE, DesignCodecs.fromJson(json).backing(), "a backing not known, as acrylic was");
    }

    /** As an older version meets a newer one's design: a field it does not know is passed over, the rest loaded. */
    @Test
    void aFieldNotKnownIsPassedOver() throws IOException {
        JsonObject json = saved(HEART_AND_LINE);
        tube(json, 0).addProperty("sparkle", 3);
        json.addProperty("frame", "gold");
        assertEquals(HEART_AND_LINE, DesignCodecs.fromJson(json));
        assertTrue(arrives(json));
    }

    @Test
    void everyEffectIsSavedByItsNameAndLoadsAsItself() throws IOException {
        for (Effect effect : Effect.values()) {
            Tube tube = HEART_AND_LINE.tubes().get(0).withEffect(effect);
            Design design = HEART_AND_LINE.withTubes(List.of(tube));
            JsonObject json = saved(design);
            String name = effect == Effect.STEADY ? null : effect.name().toLowerCase(Locale.ROOT);
            assertEquals(name, tube(json, 0).has("effect") ? tube(json, 0).get("effect").getAsString() : null);
            assertEquals(design, DesignCodecs.fromJson(json));
            assertTrue(arrives(json), effect + " over the network");
        }
        Design writing = HEART_AND_LINE.withTubes(List.of(HEART_AND_LINE.tubes().get(0).withEffect(Effect.WRITE_ON)));
        assertEquals("write_on", tube(saved(writing), 0).get("effect").getAsString(), "as saved, whatever the enum");
    }

    @Test
    void everySwitchingIsSavedByItsNameAndLoadsAsItself() throws IOException {
        for (Switching switching : Switching.values()) {
            Design design = HEART_AND_LINE.withSwitching(switching);
            JsonObject json = saved(design);
            assertEquals(design, DesignCodecs.fromJson(json));
            assertTrue(arrives(json), switching + " over the network");
        }
    }

    /** Lit hours are saved as their two hours, all day left out, and a design saved before them loads lit all day. */
    @Test
    void litHoursAreSavedAsTheirTwoHoursAllDayLeftOut() throws IOException {
        Design night = HEART_AND_LINE.withLitHours(new LitHours(18, 6));
        JsonObject json = saved(night);
        assertEquals(18, json.getAsJsonObject("lit_hours").get("from").getAsInt());
        assertEquals(6, json.getAsJsonObject("lit_hours").get("to").getAsInt());
        assertEquals(night, DesignCodecs.fromJson(json));
        assertTrue(arrives(json), "over the network");
        assertFalse(saved(HEART_AND_LINE).has("lit_hours"), "all day, the default, is left out");
        assertFalse(saved(HEART_AND_LINE.withLitHours(new LitHours(5, 5))).has("lit_hours"), "so is all day by 5 to 5");
        assertEquals(LitHours.ALL_DAY,
            DesignCodecs.fromJson(saved(HEART_AND_LINE)).litHours());
    }

    /** Lit hours not of a day read as all day, as an unknown name reads as its default, the rest of the design kept. */
    @Test
    void litHoursNotOfADayReadAsAllDayAndTheRestStillLoads() throws IOException {
        for (JsonObject hours : List.of(hours(24, 6), hours(18, -1), hours(18, null))) {
            JsonObject json = saved(HEART_AND_LINE.withLitHours(new LitHours(18, 6)));
            json.add("lit_hours", hours);
            Design loaded = DesignCodecs.fromJson(json);
            assertEquals(HEART_AND_LINE, loaded, "lit " + hours);
            assertTrue(arrives(json), "over the network, lit " + hours);
        }
    }

    @Test
    void aNameNotKnownReadsAsTheDefaultAndTheRestStillLoads() throws IOException {
        JsonObject json = saved(HEART_AND_LINE);
        tube(json, 0).addProperty("effect", "disco");
        tube(json, 0).addProperty("thickness", "enormous");
        tube(json, 0).addProperty("speed", "warp");
        json.addProperty("backing", "velvet");
        json.addProperty("switching", "by_moonlight");
        Design loaded = DesignCodecs.fromJson(json);
        assertEquals(Effect.STEADY, loaded.tubes().get(0).effect());
        assertEquals(Thickness.REGULAR, loaded.tubes().get(0).thickness());
        assertEquals(Speed.NORMAL, loaded.tubes().get(0).timing().speed());
        assertEquals(Backing.NONE, loaded.backing());
        assertEquals(Switching.ALWAYS_ON, loaded.switching());
        assertEquals(HEART_AND_LINE.tubes().get(0).points(), loaded.tubes().get(0).points());
        assertTrue(arrives(json));
    }

    /** Every way of breaking the limits, each made from a good design's saved form, refused by both codecs. */
    @Test
    void everyLimitBrokenIsRefusedByBothCodecs() {
        Map<String, Consumer<JsonObject>> broken = new LinkedHashMap<>();
        broken.put("9 across", json -> json.addProperty("width", 9));
        broken.put("7 up", json -> json.addProperty("height", 7));
        broken.put("25 blocks", DesignCodecsTest::twentyFiveBlocks);
        broken.put("no width", json -> json.addProperty("width", 0));
        broken.put("a negative width", json -> json.addProperty("width", -1));
        broken.put("65 tubes", DesignCodecsTest::sixtyFiveTubes);
        broken.put("1,152 points", DesignCodecsTest::elevenHundredPoints);
        broken.put("a tube of one point", json -> tube(json, 1).add("points", packed(List.of(Point.sharp(1, 1)))));
        broken.put("a tube of 129 points",
            json -> tube(json, 1).add("points", packed(zigzag(Limits.MAX_TUBE_POINTS + 1))));
        broken.put("a loop of two points", DesignCodecsTest::loopOfTwo);
        broken.put("two points in a row in one place",
            json -> tube(json, 1).add("points", packed(List.of(Point.sharp(1, 1), Point.smooth(1, 1)))));
        broken.put("a loop's last point on its first", json -> tube(json, 0).add("points",
            packed(List.of(Point.sharp(1, 1), Point.sharp(4, 1), Point.sharp(4, 4), Point.sharp(1, 1)))));
        broken.put("a color past 24 bits", json -> tube(json, 1).addProperty("color", 0x1000000));
        broken.put("a negative color", json -> tube(json, 1).addProperty("color", -1));
        broken.put("a delay of a whole cycle", json -> tube(json, 1).addProperty("delay", Timing.STEPS));
        broken.put("a negative delay", json -> tube(json, 1).addProperty("delay", -1));
        broken.put("a point off the grid",
            json -> tube(json, 1).add("points", packed(List.of(Point.sharp(1, 1), Point.smooth(33, 16)))));
        broken.put("a point with unknown bits",
            json -> tube(json, 1).getAsJsonArray("points").set(0, new JsonPrimitive(1 << 20)));
        assertTrue(loads(saved(HEART_AND_LINE)) && arrives(saved(HEART_AND_LINE)), "the good design");
        for (Map.Entry<String, Consumer<JsonObject>> breaking : broken.entrySet()) {
            JsonObject json = saved(HEART_AND_LINE);
            breaking.getValue().accept(json);
            assertFalse(loads(json), "saved form took " + breaking.getKey());
            assertFalse(arrives(json), "network form took " + breaking.getKey());
        }
    }

    // Lit hours as saved, from an hour to another, the second left out where none.
    private static JsonObject hours(int from, Integer to) {
        JsonObject hours = new JsonObject();
        hours.addProperty("from", from);
        if (to != null) {
            hours.addProperty("to", to);
        }
        return hours;
    }

    private static void twentyFiveBlocks(JsonObject json) {
        json.addProperty("width", 5);
        json.addProperty("height", 5);
    }

    private static void sixtyFiveTubes(JsonObject json) {
        JsonArray tubes = json.getAsJsonArray("tubes");
        while (tubes.size() <= Limits.MAX_TUBES) {
            tubes.add(tubes.get(1).deepCopy());
        }
    }

    /** Nine tubes of 128 points. */
    private static void elevenHundredPoints(JsonObject json) {
        JsonArray tubes = json.getAsJsonArray("tubes");
        tubes.remove(0);
        tube(json, 0).add("points", packed(zigzag(Limits.MAX_TUBE_POINTS)));
        while (tubes.size() < 9) {
            tubes.add(tubes.get(0).deepCopy());
        }
    }

    private static void loopOfTwo(JsonObject json) {
        tube(json, 1).addProperty("closed", true);
        tube(json, 1).add("points", packed(List.of(Point.sharp(1, 1), Point.sharp(4, 4))));
    }

    @Test
    void aPackedPointHoldsItsPlaceAndItsCorner() {
        for (Point point : List.of(Point.sharp(0, 0), Point.smooth(128, 96), Point.sharp(17, 3))) {
            int packed = DesignCodecs.pack(point);
            assertTrue(DesignCodecs.isPacked(packed));
            assertEquals(point, DesignCodecs.unpack(packed));
        }
        assertFalse(DesignCodecs.isPacked(1 << 20));
        assertThrows(IllegalArgumentException.class, () -> Point.sharp(-1, 0));
    }
}
