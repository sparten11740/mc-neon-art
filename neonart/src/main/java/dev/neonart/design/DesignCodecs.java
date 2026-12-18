package dev.neonart.design;

import static dev.neonart.design.SavedFields.atMost;
import static dev.neonart.design.SavedFields.lenient;
import static dev.neonart.design.SavedFields.optional;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.LitHours;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How a design is saved, in a world, an item or a file ({@link #CODEC}), and sent over the network
 * ({@link #STREAM_CODEC}). Both make the design through its own checks, so either refuses one past {@link Limits}: a
 * save or a client can never hand the game more. The limits therefore only ever loosen, or a save made under them
 * would no longer load. A tube's points are packed an int
 * each, its x in the low byte, its y in the next and whether it is sharp in the bit above. Sizes and kinds are saved by
 * name, lower case; a name this version does not know (a newer version's effect, say) reads as the default, so the rest
 * of the design still loads; so do lit hours that are not hours of a day, read as all day. A field this version does
 * not know is passed over, so an older version reads a tube's timing as none and saves it so. A field at its default
 * is left out. A field added later must be optional and left out at its default too, so every design saved before it
 * still loads and saves as it was, as the save fixtures check (SaveFixtures).
 */
public final class DesignCodecs {
    /** The bits of a packed point that hold its x, its y, and whether it is sharp; no other bit may be set. */
    private static final int BYTE = 0xFF;
    private static final int Y_SHIFT = 8;
    private static final int SHARP_BIT = 1 << 16;
    private static final int UNUSED_BITS = ~(SHARP_BIT | BYTE << Y_SHIFT | BYTE);

    /** A tube's points, packed an int each. */
    private static final Codec<int[]> PACKED = Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream);

    /** A tube as saved, before its checks. */
    private record SavedTube(int[] points, boolean closed, int color, Thickness thickness, Effect effect, int delay,
        Speed speed) {
    }

    /** A design as saved, before its checks. */
    private record SavedDesign(int width, int height, List<Tube> tubes, Backing backing, Switching switching,
        LitHours litHours) {
    }

    /** The hours a design is lit, as its two hours. */
    private static final Codec<LitHours> LIT_HOURS = RecordCodecBuilder.<int[]>create(fields -> fields.group(
        Codec.INT.fieldOf("from").forGetter(hours -> hours[0]),
        Codec.INT.fieldOf("to").forGetter(hours -> hours[1])
    ).apply(fields, (from, to) -> new int[] {from, to})).comapFlatMap(
        hours -> made(() -> new LitHours(hours[0], hours[1])), hours -> new int[] {hours.from(), hours.to()});

    private static final Codec<Tube> TUBE = RecordCodecBuilder.<SavedTube>create(fields -> fields.group(
        PACKED.fieldOf("points").forGetter(SavedTube::points),
        optional(Codec.BOOL, "closed", false).forGetter(SavedTube::closed),
        Codec.INT.fieldOf("color").forGetter(SavedTube::color),
        optional(byName(Thickness.class, Thickness.REGULAR), "thickness", Thickness.REGULAR)
            .forGetter(SavedTube::thickness),
        optional(byName(Effect.class, Effect.STEADY), "effect", Effect.STEADY).forGetter(SavedTube::effect),
        optional(Codec.INT, "delay", Timing.NONE.delay()).forGetter(SavedTube::delay),
        optional(byName(Speed.class, Speed.NORMAL), "speed", Speed.NORMAL).forGetter(SavedTube::speed)
    ).apply(fields, SavedTube::new)).comapFlatMap(DesignCodecs::tube, DesignCodecs::saved);

    /** A design, as a world, an item or a file keeps it. */
    public static final Codec<Design> CODEC = RecordCodecBuilder.<SavedDesign>create(fields -> fields.group(
        Codec.INT.fieldOf("width").forGetter(SavedDesign::width),
        Codec.INT.fieldOf("height").forGetter(SavedDesign::height),
        optional(atMost(TUBE, Limits.MAX_TUBES), "tubes", List.<Tube>of()).forGetter(SavedDesign::tubes),
        optional(byName(Backing.class, Backing.NONE), "backing", Backing.NONE).forGetter(SavedDesign::backing),
        optional(byName(Switching.class, Switching.ALWAYS_ON), "switching", Switching.ALWAYS_ON)
            .forGetter(SavedDesign::switching),
        lenient(LIT_HOURS, "lit_hours", LitHours.ALL_DAY).forGetter(SavedDesign::litHours)
    ).apply(fields, SavedDesign::new)).comapFlatMap(DesignCodecs::design, DesignCodecs::saved);

    // The most a packet's tags may take up as they are read, the game's own limit.
    private static final long PACKET_TAG_BYTES = 2 * 1024 * 1024;

    /**
     * A design over the network, as its saved form within the game's limit on what a packet's tags may hold, so a
     * client sending more is cut off before the design is made.
     */
    public static final StreamCodec<ByteBuf, Design> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC,
        DesignCodecs::packetTags);

    /**
     * The most bytes a design takes over the network, the largest within the limits (DesignCodecsTest builds it): well
     * within the 32,767 a client may send in one packet. The network form is the saved form's NBT written out, so a
     * design takes as much in a chunk's data and an item's.
     */
    public static final int MOST_BYTES = 12 * 1024;

    private DesignCodecs() {
    }

    // What holds a packet's tags to the limit as they are read.
    private static NbtAccounter packetTags() {
        //? if >=1.21.1 {
        return NbtAccounter.create(PACKET_TAG_BYTES);
        //?} else
        /*return new NbtAccounter(PACKET_TAG_BYTES);*/
    }

    /** How many bytes a design takes over the network, and so in a chunk's data or an item's. */
    public static int bytes(Design design) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            STREAM_CODEC.encode(buffer, design);
            return buffer.readableBytes();
        } finally {
            buffer.release();
        }
    }

    /** A design's saved form as a tag, as a world or an item holds it. */
    public static Tag tag(Design design) {
        return orThrow(CODEC.encodeStart(NbtOps.INSTANCE, design), IllegalStateException::new);
    }

    /** A design's saved form as JSON, as a file or a clip holds it. */
    public static JsonElement json(Design design) {
        return orThrow(CODEC.encodeStart(JsonOps.INSTANCE, design), IllegalStateException::new);
    }

    /** The design JSON holds in its saved form, or why it does not read. */
    public static Design fromJson(JsonElement json) throws IOException {
        return orThrow(CODEC.parse(JsonOps.INSTANCE, json), IOException::new);
    }

    // What a codec made, or why it made nothing thrown.
    private static <T, E extends Exception> T orThrow(DataResult<T> result, Function<String, E> why) throws E {
        Optional<T> made = result.result();
        if (made.isPresent()) {
            return made.get();
        }
        throw why.apply(result.error().map(error -> error.message()).orElse("nothing made"));
    }

    /** An enum by its name in lower case, a name it does not know read as the default given. */
    private static <E extends Enum<E>> Codec<E> byName(Class<E> type, E unknown) {
        return Codec.STRING.xmap(name -> named(type, name, unknown), value -> value.name().toLowerCase(Locale.ROOT));
    }

    private static <E extends Enum<E>> E named(Class<E> type, String name, E unknown) {
        return Arrays.stream(type.getEnumConstants()).filter(value -> value.name().equalsIgnoreCase(name)).findFirst()
            .orElse(unknown);
    }

    /** A point packed into an int. */
    static int pack(Point point) {
        return point.x() | point.y() << Y_SHIFT | (point.sharp() ? SHARP_BIT : 0);
    }

    /** Whether an int is a packed point: it sets no bit a point does not. */
    static boolean isPacked(int packed) {
        return (packed & UNUSED_BITS) == 0;
    }

    /** A point from its packed int. */
    static Point unpack(int packed) {
        return new Point(packed & BYTE, packed >> Y_SHIFT & BYTE, (packed & SHARP_BIT) != 0);
    }

    private static DataResult<Tube> tube(SavedTube saved) {
        if (!Arrays.stream(saved.points()).allMatch(DesignCodecs::isPacked)) {
            return DataResult.error(() -> "a tube with a point that sets unknown bits");
        }
        List<Point> points = Arrays.stream(saved.points()).mapToObj(DesignCodecs::unpack).toList();
        return made(() -> new Tube(points, saved.closed(), saved.color(), saved.thickness(), saved.effect(),
            new Timing(saved.delay(), saved.speed())));
    }

    private static SavedTube saved(Tube tube) {
        int[] points = tube.points().stream().mapToInt(DesignCodecs::pack).toArray();
        return new SavedTube(points, tube.closed(), tube.color(), tube.thickness(), tube.effect(),
            tube.timing().delay(), tube.timing().speed());
    }

    private static DataResult<Design> design(SavedDesign saved) {
        return made(() -> new Design(saved.width(), saved.height(), saved.tubes(), saved.backing(), saved.switching(),
            saved.litHours()));
    }

    private static SavedDesign saved(Design design) {
        return new SavedDesign(design.width(), design.height(), design.tubes(), design.backing(), design.switching(),
            design.litHours());
    }

    /** What a constructor makes, or the reason its checks refused it. */
    private static <T> DataResult<T> made(Supplier<T> constructor) {
        try {
            return DataResult.success(constructor.get());
        } catch (IllegalArgumentException refused) {
            return DataResult.error(refused::getMessage);
        }
    }
}
