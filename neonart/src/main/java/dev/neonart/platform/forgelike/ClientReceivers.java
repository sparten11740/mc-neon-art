package dev.neonart.platform.forgelike;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * What the client does with each packet the server sends it, as the client half gives it: on NeoForge and on Forge a
 * packet's handler is registered with the packet, on both sides, where the client half's is not yet known.
 */
public final class ClientReceivers {
    private static final Map<CustomPacketPayload.Type<?>, Consumer<?>> HANDLERS = new ConcurrentHashMap<>();

    private ClientReceivers() {
    }

    /** What the client does with a packet the server sends, given by the client half as the client starts. */
    public static <T extends CustomPacketPayload> void on(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        HANDLERS.put(type, handler);
    }

    /** A packet from the server, handed to what the client half gave for its type, if it gave anything. */
    @SuppressWarnings("unchecked")
    public static <T extends CustomPacketPayload> void received(T payload) {
        Consumer<T> handler = (Consumer<T>) HANDLERS.get(payload.type());
        if (handler != null) {
            handler.accept(payload);
        }
    }
}
