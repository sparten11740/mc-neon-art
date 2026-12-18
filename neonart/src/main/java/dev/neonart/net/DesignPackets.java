package dev.neonart.net;

import dev.neonart.NeonArt;
import dev.neonart.Platform;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.mc.Mc;
import dev.neonart.net.rules.Edits;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignDesigns;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.survival.SignCosts;
import dev.neonart.survival.rules.Bill;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The designer's packets, registered through the platform: {@link EditHeldSign}, a design for the Neon Sign in one of
 * a player's hands; {@link OpenPlacedSign}, the server opening the designer on a placed sign as a player sneak-uses
 * it, and keeping an editing session for them; and {@link EditPlacedSign}, that designer closing, with the design Done
 * saved or none. Each design is checked by {@link Edits}, paid for where the player pays ({@link SignCosts}: the
 * design's bill after less its bill before, read on the server), and saved on the server thread. Nothing the designer
 * does reaches the server before it closes.
 */
public final class DesignPackets {
    // Each player's last saved edit, by the server's tick, which counts on while /tick freeze stops the levels'.
    private static final Map<ServerPlayer, Long> LAST_SAVED = new WeakHashMap<>();
    // When each player last opened a placed sign's designer, by the server's tick.
    private static final Map<ServerPlayer, Long> LAST_OPENED = new WeakHashMap<>();
    // Each player's open editing session: closed as their designer closes, as a new one opens, or as they leave, a
    // player coming back being another ServerPlayer. A session keeps its level's dimension, not the level, so one left
    // by a player who dropped holds no stopped world.
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    // The platform the packets were registered through, which sends the client theirs and asks the loader's checks.
    @Nullable
    private static Platform platform;

    /** A placed sign a player's designer is open on: the dimension it hangs in, its anchor, the design it opened on. */
    private record Session(ResourceKey<Level> dimension, BlockPos anchor, Design opened) {
    }

    /** A design for the Neon Sign in a player's main hand, or their off hand. */
    public record EditHeldSign(boolean offHand, Design design) implements CustomPacketPayload {
        /** The packet's type. */
        public static final Type<EditHeldSign> TYPE = new Type<>(Mc.id("edit_held_sign"));
        /** How it is written: the hand, and the design as a sign's item carries it, refused past the limits. */
        public static final StreamCodec<ByteBuf, EditHeldSign> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL,
            EditHeldSign::offHand, DesignCodecs.STREAM_CODEC, EditHeldSign::design, EditHeldSign::new);

        /** The hand the sign is in. */
        public InteractionHand hand() {
            return offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        }

        @Override
        public Type<EditHeldSign> type() {
            return TYPE;
        }
    }

    /**
     * The server opening the designer on a placed sign's design, its size fixed, for the client to show: the sign by
     * its anchor, which the client knows it by again, and its design.
     */
    public record OpenPlacedSign(BlockPos anchor, Design design) implements CustomPacketPayload {
        /** The packet's type. */
        public static final Type<OpenPlacedSign> TYPE = new Type<>(Mc.id("open_placed_sign"));
        /** How it is written: the anchor, then the design as a sign's item carries it. */
        public static final StreamCodec<ByteBuf, OpenPlacedSign> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
            OpenPlacedSign::anchor, DesignCodecs.STREAM_CODEC, OpenPlacedSign::design, OpenPlacedSign::new);

        @Override
        public Type<OpenPlacedSign> type() {
            return TYPE;
        }
    }

    /**
     * The server telling a player's client that the design their Done last sent was turned down
     * ({@link Edits.Outcome#refused}), so the client keeps the drawing for the next designer opening on the same sign.
     */
    public record EditRefused() implements CustomPacketPayload {
        /** The packet's type. */
        public static final Type<EditRefused> TYPE = new Type<>(Mc.id("edit_refused"));
        /** The one there is: the packet says nothing more. */
        public static final EditRefused REFUSED = new EditRefused();
        /** How it is written: as nothing. */
        public static final StreamCodec<ByteBuf, EditRefused> CODEC = StreamCodec.unit(REFUSED);

        @Override
        public Type<EditRefused> type() {
            return TYPE;
        }
    }

    /** The designer on a placed sign closing: the design its Done saved, or none where it closed without one. */
    public record EditPlacedSign(Optional<Design> design) implements CustomPacketPayload {
        /** The packet's type. */
        public static final Type<EditPlacedSign> TYPE = new Type<>(Mc.id("edit_placed_sign"));
        /** How it is written: whether a design follows, and the design, refused past the limits. */
        public static final StreamCodec<ByteBuf, EditPlacedSign> CODEC = ByteBufCodecs
            .optional(DesignCodecs.STREAM_CODEC).map(EditPlacedSign::new, EditPlacedSign::design);

        @Override
        public Type<EditPlacedSign> type() {
            return TYPE;
        }
    }

    private DesignPackets() {
    }

    /** Registers the designer's packets through the loader's platform. */
    public static void register(Platform platform) {
        DesignPackets.platform = platform;
        platform.serverbound(EditHeldSign.TYPE, EditHeldSign.CODEC,
            (edit, player) -> answered(player, () -> editHeldSign(edit, player)));
        platform.clientbound(OpenPlacedSign.TYPE, OpenPlacedSign.CODEC);
        platform.serverbound(EditPlacedSign.TYPE, EditPlacedSign.CODEC,
            (edit, player) -> answered(player, () -> editPlacedSign(edit, player)));
        platform.clientbound(EditRefused.TYPE, EditRefused.CODEC);
    }

    // Makes a player's edit, their client told where it was turned down, so it keeps their drawing. None is made once
    // they have left: the loaders still hand on what waited for the server's tick, when the player is saved already, so
    // signs given back would be there twice.
    private static void answered(ServerPlayer player, Supplier<Edits.Outcome> edit) {
        if (!player.hasDisconnected() && edit.get().refused() && platform != null) {
            platform.sendToPlayer(player, EditRefused.REFUSED);
        }
    }

    /**
     * Forgets a player's last saved edit, last opening and editing session, as if they had none: for a player standing
     * in for another, as the GameTests' make-believe one does from test to test.
     */
    public static void forget(ServerPlayer player) {
        LAST_SAVED.remove(player);
        LAST_OPENED.remove(player);
        SESSIONS.remove(player);
    }

    /**
     * Saves a design sent into one sign of the stack in the player's hand, where {@link Edits} takes it and the player
     * pays its bill: that sign kept in the hand, the rest of the stack, as it was, given back. What became of it.
     */
    public static Edits.Outcome editHeldSign(EditHeldSign edit, ServerPlayer player) {
        ItemStack stack = player.getItemInHand(edit.hand());
        // The server's tick, which counts on while /tick freeze stops the levels'.
        long now = Mc.server(player).getTickCount();
        Design before = SignDesigns.of(stack);
        Edits.Outcome outcome = Edits.held(stack.is(Signs.item()), before, edit.design(), now, LAST_SAVED.get(player));
        if (outcome != Edits.Outcome.SAVED || !paid(player, edit.design(), before)) {
            return outcome == Edits.Outcome.SAVED ? Edits.Outcome.UNPAID : outcome;
        }
        // The rest copied off first, so only the sign kept takes the design.
        ItemStack rest = stack.copyWithCount(stack.getCount() - 1);
        stack.setCount(1);
        SignDesigns.set(stack, edit.design());
        if (!rest.isEmpty()) {
            Mc.give(player, rest);
        }
        LAST_SAVED.put(player, now);
        return outcome;
    }

    /**
     * Opens the designer on a placed sign for a player, by its anchor, where it holds a design, they may change it,
     * and their last opening was at least {@link Edits#APART} ticks before: their editing session kept, in place of any
     * before, and their client sent the design. Whether it opened.
     */
    public static boolean openPlaced(ServerPlayer player, BlockPos anchor) {
        long now = Mc.server(player).getTickCount();
        if (Edits.tooSoon(now, LAST_OPENED.get(player))) {
            return false;
        }
        Level level = player.level();
        BlockState state = level.getBlockState(anchor);
        Design design = state.getBlock() instanceof SignBlock ? SignBlock.designAt(level, state, anchor) : null;
        if (design == null || platform == null) {
            return false;
        }
        if (!allowed(player, level, anchor, state)) {
            told(Edits.Outcome.NOT_ALLOWED).ifPresent(message -> Mc.tell(player, message));
            return false;
        }
        SESSIONS.put(player, new Session(level.dimension(), anchor, design));
        LAST_OPENED.put(player, now);
        platform.sendToPlayer(player, new OpenPlacedSign(anchor, design));
        return true;
    }

    /**
     * Closes a player's editing session, saving the design sent into its sign where {@link Edits} takes it, every cell
     * lit anew; what became of it. A designer closed without a design leaves the sign unchanged.
     */
    public static Edits.Outcome editPlacedSign(EditPlacedSign edit, ServerPlayer player) {
        Session session = SESSIONS.remove(player);
        if (session == null || edit.design().isEmpty()) {
            return session == null ? Edits.Outcome.NO_SESSION : Edits.Outcome.UNCHANGED;
        }
        Design sent = edit.design().get();
        // The server's tick, which counts on while /tick freeze stops the levels'.
        long now = Mc.server(player).getTickCount();
        Level level = Mc.server(player).getLevel(session.dimension());
        Edits.Outcome outcome = Edits.placed(atSign(player, level, session, sent), sent, now, LAST_SAVED.get(player));
        if (outcome == Edits.Outcome.SAVED && !paid(player, sent, session.opened())) {
            return Edits.Outcome.UNPAID;
        }
        if (outcome == Edits.Outcome.SAVED) {
            SignBlock.redesign(level, session.anchor(), sent);
            LAST_SAVED.put(player, now);
        }
        told(outcome).ifPresent(message -> Mc.tell(player, message));
        return outcome;
    }

    /**
     * Pays for a design taking the place of the one before, none for a blank sign, where the player pays: whether it
     * is paid (or free), the player told what they lack where it is not.
     */
    private static boolean paid(ServerPlayer player, Design design, @Nullable Design before) {
        Bill lacking = SignCosts.paid(player, Bill.of(design).minus(before == null ? Bill.NONE : Bill.of(before)));
        if (!lacking.isEmpty()) {
            Mc.tell(player, SignCosts.lacking(lacking));
        }
        return lacking.isEmpty();
    }

    /**
     * What a player is told, over the hotbar, of a placed sign's designer not opened or an edit their Done made not
     * saved, if anything: the sign gone or changed since it opened, the player too far or not allowed there, or its
     * chunk full. The rest a real client never meets.
     */
    private static Optional<Component> told(Edits.Outcome outcome) {
        String why = switch (outcome) {
            case NOT_A_SIGN -> "edit_refused.gone";
            case CHANGED -> "edit_refused.changed";
            case TOO_FAR -> "edit_refused.too_far";
            case NOT_ALLOWED -> "refused.not_allowed";
            case CHUNK_FULL -> "refused.chunk_full";
            default -> null;
        };
        return Optional.ofNullable(why).map(key -> Component.translatable(NeonArt.MOD_ID + ".sign." + key));
    }

    // What the server finds of a session's sign in its level, none where that is not loaded, as a design arrives.
    private static Edits.AtSign atSign(ServerPlayer player, @Nullable Level level, Session session, Design sent) {
        BlockPos anchor = session.anchor();
        BlockState state = level != null && level.isLoaded(anchor) ? level.getBlockState(anchor) : null;
        boolean anchored = state != null && state.getBlock() instanceof SignBlock && SignBlock.isAnchor(state);
        Design onWall = anchored ? SignBlock.designAt(level, state, anchor) : null;
        if (onWall == null) {
            return new Edits.AtSign(session.opened(), null, false, false, false);
        }
        Lie lie = SignBlock.lieOf(state);
        boolean inReach = player.level() == level && SignCells.cells(onWall.width(), onWall.height()).stream()
            .anyMatch(cell -> Mc.inReach(player, SignBlock.cellPos(anchor, lie, cell)));
        int bytes = SignPlacing.bytesInChunk(level, anchor) - DesignCodecs.bytes(onWall) + DesignCodecs.bytes(sent);
        return new Edits.AtSign(session.opened(), onWall, inReach, allowed(player, level, anchor, state),
            bytes <= SignPlacing.CHUNK_BUDGET);
    }

    /**
     * Whether a player may change a placed sign: they may build, may build at its anchor, and the loader, and claims
     * hearing it, would let them break its anchor, as taking the sign down asks.
     */
    private static boolean allowed(ServerPlayer player, Level level, BlockPos anchor, BlockState state) {
        return player.mayBuild() && level.mayInteract(player, anchor) && platform != null
            && platform.mayBreak(level, player, anchor, state);
    }
}
