package dev.neonart.mc.codec;

import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * How a value is written to a buffer and read back, as much of the game's own {@code StreamCodec}, which came after
 * Minecraft 1.20.1, as Neon Art's packets use.
 */
public interface StreamCodec<B, V> {
    /** Reads a value. */
    V decode(B buffer);

    /** Writes a value. */
    void encode(B buffer, V value);

    /** A codec of two functions. */
    static <B, V> StreamCodec<B, V> of(Function<B, V> read, Writer<B, V> write) {
        return new StreamCodec<>() {
            @Override
            public V decode(B buffer) {
                return read.apply(buffer);
            }

            @Override
            public void encode(B buffer, V value) {
                write.write(buffer, value);
            }
        };
    }

    /** Writes a value to a buffer. */
    @FunctionalInterface
    interface Writer<B, V> {
        void write(B buffer, V value);
    }

    /** The one value there is, written as nothing. */
    static <B, V> StreamCodec<B, V> unit(V value) {
        return of(buffer -> value, (buffer, written) -> { });
    }

    /** A value made of two others, written one after the other. */
    static <B, C, T, U> StreamCodec<B, C> composite(StreamCodec<? super B, T> first, Function<C, T> firstOf,
        StreamCodec<? super B, U> second, Function<C, U> secondOf, BiFunction<T, U, C> made) {
        return new StreamCodec<>() {
            @Override
            public C decode(B buffer) {
                T one = first.decode(buffer);
                return made.apply(one, second.decode(buffer));
            }

            @Override
            public void encode(B buffer, C value) {
                first.encode(buffer, firstOf.apply(value));
                second.encode(buffer, secondOf.apply(value));
            }
        };
    }

    /** A value written as another that stands for it. */
    default <O> StreamCodec<B, O> map(Function<? super V, ? extends O> read, Function<? super O, ? extends V> written) {
        return of(buffer -> read.apply(decode(buffer)), (buffer, value) -> encode(buffer, written.apply(value)));
    }
}
