package dev.neonart.mc.codec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;

/** The stream codecs Neon Art's packets are made of, as the game's own {@code ByteBufCodecs} has them after 1.20.1. */
public final class ByteBufCodecs {
    public static final StreamCodec<ByteBuf, Boolean> BOOL = StreamCodec.of(ByteBuf::readBoolean,
        ByteBuf::writeBoolean);
    /** A block's place, packed into a long. */
    public static final StreamCodec<ByteBuf, BlockPos> BLOCK_POS = StreamCodec.of(
        buffer -> BlockPos.of(buffer.readLong()), (buffer, pos) -> buffer.writeLong(pos.asLong()));

    private ByteBufCodecs() {
    }

    /** A value that may be missing, after whether it is there. */
    public static <B extends ByteBuf, V> StreamCodec<B, Optional<V>> optional(StreamCodec<? super B, V> codec) {
        return StreamCodec.of(buffer -> buffer.readBoolean() ? Optional.of(codec.decode(buffer)) : Optional.empty(),
            (buffer, value) -> writeOptional(codec, buffer, value));
    }

    private static <B extends ByteBuf, V> void writeOptional(StreamCodec<? super B, V> codec, B buffer,
        Optional<V> value) {
        buffer.writeBoolean(value.isPresent());
        value.ifPresent(there -> codec.encode(buffer, there));
    }

    /**
     * A value as a codec saves it, which must be a compound tag, as 1.20.1 sends no other; reading stops where the tags
     * take up more than a fresh accounter allows.
     */
    public static <T> StreamCodec<ByteBuf, T> fromCodec(Codec<T> codec, Supplier<NbtAccounter> accounter) {
        return StreamCodec.of(buffer -> decoded(codec, new FriendlyByteBuf(buffer).readNbt(accounter.get())),
            (buffer, value) -> new FriendlyByteBuf(buffer).writeNbt((CompoundTag) encoded(codec, value)));
    }

    private static <T> T decoded(Codec<T> codec, CompoundTag tag) {
        if (tag == null) {
            throw new DecoderException("Failed to decode: no tag");
        }
        return orThrow(codec.parse(NbtOps.INSTANCE, tag), why -> new DecoderException("Failed to decode: " + why));
    }

    private static <T> Tag encoded(Codec<T> codec, T value) {
        return orThrow(codec.encodeStart(NbtOps.INSTANCE, value),
            why -> new EncoderException("Failed to encode: " + why));
    }

    private static <T, E extends Exception> T orThrow(DataResult<T> result,
        java.util.function.Function<String, E> why) throws E {
        return Util.getOrThrow(result, why);
    }
}
