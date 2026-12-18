package dev.neonart.mc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.stream.Stream;

/**
 * A field that may be missing, read as its default then and left out at it, and refused where it is there and does not
 * read, as {@code optionalFieldOf} does after 1.20.1, whose own takes such a field for a missing one.
 */
public final class StrictField<T> extends MapCodec<T> {
    private final Codec<T> codec;
    private final String name;
    private final T fallback;

    public StrictField(Codec<T> codec, String name, T fallback) {
        this.codec = codec;
        this.name = name;
        this.fallback = fallback;
    }

    @Override
    public <S> DataResult<T> decode(DynamicOps<S> ops, MapLike<S> input) {
        S value = input.get(name);
        return value == null ? DataResult.success(fallback) : codec.parse(ops, value);
    }

    @Override
    public <S> RecordBuilder<S> encode(T value, DynamicOps<S> ops, RecordBuilder<S> prefix) {
        return value.equals(fallback) ? prefix : prefix.add(name, codec.encodeStart(ops, value));
    }

    @Override
    public <S> Stream<S> keys(DynamicOps<S> ops) {
        return Stream.of(ops.createString(name));
    }
}
