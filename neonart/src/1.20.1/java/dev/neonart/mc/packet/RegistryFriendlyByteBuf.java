package dev.neonart.mc.packet;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;

/** The buffer a packet is written to: from 1.20.5 one with the game's registries, never asked by Neon Art's. */
public final class RegistryFriendlyByteBuf extends FriendlyByteBuf {
    public RegistryFriendlyByteBuf(ByteBuf buffer) {
        super(buffer);
    }
}
