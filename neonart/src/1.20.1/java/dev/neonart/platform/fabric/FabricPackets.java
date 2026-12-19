package dev.neonart.platform.fabric;

import dev.neonart.mc.codec.StreamCodec;
import dev.neonart.mc.packet.CustomPacketPayload;
import dev.neonart.mc.packet.RegistryFriendlyByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;

/** Fabric 1.20.1 sends a channel id and a buffer. Each id has one payload type and codec. */
public final class FabricPackets {
    private static final Map<CustomPacketPayload.Type<?>, StreamCodec<? super RegistryFriendlyByteBuf, ?>> CODECS =
        new HashMap<>();

    private FabricPackets() {
    }

    /** Registered by the common entry point before the client registers its receivers. */
    static <T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T> type,
        StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        CODECS.put(type, codec);
    }

    /** Decode before the networking callback returns and releases the buffer. */
    public static <T extends CustomPacketPayload> T read(CustomPacketPayload.Type<T> type, FriendlyByteBuf buffer) {
        return codec(type).decode(new RegistryFriendlyByteBuf(buffer));
    }

    /** Encode the payload on its own channel. Fabric takes ownership of the returned buffer. */
    public static FriendlyByteBuf write(CustomPacketPayload payload) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        try {
            FabricPackets.<CustomPacketPayload>codec(payload.type())
                .encode(new RegistryFriendlyByteBuf(buffer), payload);
            return buffer;
        } catch (RuntimeException | Error failure) {
            buffer.release();
            throw failure;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> StreamCodec<? super RegistryFriendlyByteBuf, T> codec(
        CustomPacketPayload.Type<? extends T> type) {
        return (StreamCodec<? super RegistryFriendlyByteBuf, T>) CODECS.get(type);
    }
}
