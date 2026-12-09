package dev.neonart.effects;

import dev.neonart.design.rules.Design;
import dev.neonart.effects.rules.Effects;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignSpace;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The signs' buzz: flicker's, a sign with a flickering tube buzzing now and then, as a stutter of its first flickering
 * tube starts ({@link Effects#signBuzzes}), and a sign going out with a failing buzz and a click as it is switched
 * off, though not one coming into sight switched off; quietly, on the client alone, from the sign's middle, at most
 * once a tick a sign. Heard only near it: played only with the client's own player within {@link #HEARD} blocks, and
 * falling away to nothing there (the sounds' attenuation, in the generated sounds.json).
 */
public final class SignBuzz {
    /** How far off a sign's buzz is played at all, in blocks. */
    public static final double HEARD = 8;
    // How loud flicker's buzz is, of the sound's own loudness, and a sign going out, heard once, so a little louder.
    private static final float VOLUME = 0.35F;
    private static final float OUT_VOLUME = 0.45F;
    private static final SoundEvent BUZZ = SoundEvent.createVariableRangeEvent(Mc.id("sign.buzz"));
    private static final SoundEvent OUT = SoundEvent.createVariableRangeEvent(Mc.id("sign.out"));
    // Whether each sign this client ticks was switched on at its last tick, on the client's thread alone.
    private static final Map<SignBlockEntity, Boolean> WAS_ON = new WeakHashMap<>();
    // How many buzzes and how many signs going out this client has played, for the play tests.
    private static int played;
    private static int outs;
    // Who hears the signs: the client's own player, once the client has started.
    private static volatile Supplier<? extends Entity> listener = () -> null;

    private SignBuzz() {
    }

    /** Tells the signs who hears them: the client's own player, as the client starts; others' never play a buzz. */
    public static void heardBy(Supplier<? extends Entity> player) {
        listener = player;
    }

    /**
     * Plays a sign's sound this client tick, near the player: its going out where it was switched on at its last tick
     * and is off now, or its buzz where its first flickering tube stutters into one now.
     */
    public static void tick(SignBlockEntity sign) {
        Level level = sign.getLevel();
        Design design = sign.design();
        if (level == null || !level.isClientSide() || design == null || design.tubes().isEmpty()) {
            return;
        }
        boolean on = sign.switchedOn();
        boolean goesOut = Boolean.TRUE.equals(WAS_ON.put(sign, on)) && !on;
        if (goesOut && heard(sign, level, design, OUT, OUT_VOLUME)) {
            outs++;
        } else if (on && Effects.signBuzzes(design.tubes(), EffectClock.drawn(level), sign.getBlockPos().asLong())
            && heard(sign, level, design, BUZZ, VOLUME)) {
            played++;
        }
    }

    // Plays a sound from a sign's middle where the client's own player is near enough to hear it; whether it did.
    private static boolean heard(SignBlockEntity sign, Level level, Design design, SoundEvent sound, float volume) {
        Vec3 middle = SignSpace.inWorld(sign.getBlockPos(), sign.getBlockState().getValue(SignBlock.FACING),
            design.width() / 2.0, design.height() / 2.0, 0.1);
        Entity player = listener.get();
        if (player == null || player.level() != level || player.distanceToSqr(middle) >= HEARD * HEARD) {
            return false;
        }
        level.playLocalSound(middle.x, middle.y, middle.z, sound, SoundSource.BLOCKS, volume, 1, false);
        return true;
    }

    /** How many buzzes this client has played. */
    public static int played() {
        return played;
    }

    /** How many signs this client has heard go out. */
    public static int outs() {
        return outs;
    }
}
