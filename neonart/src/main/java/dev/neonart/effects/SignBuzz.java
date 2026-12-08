package dev.neonart.effects;

import dev.neonart.design.rules.Design;
import dev.neonart.effects.rules.Effects;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignSpace;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Flicker's buzz: a sign with a flickering tube buzzing now and then, as a stutter of its first flickering tube starts
 * ({@link Effects#signBuzzes}), quietly, on the client alone, from the sign's middle, at most once a tick a sign. Heard
 * only near it: played only with the client's own player within {@link #HEARD} blocks, and falling away to nothing
 * there (the sound's attenuation, in the generated sounds.json).
 */
public final class SignBuzz {
    /** How far off a sign's buzz is played at all, in blocks. */
    public static final double HEARD = 8;
    // How loud the buzz is, of the sound's own loudness.
    private static final float VOLUME = 0.35F;
    private static final SoundEvent BUZZ = SoundEvent.createVariableRangeEvent(Mc.id("sign.buzz"));
    // How many buzzes this client has played, for the play tests.
    private static int played;
    // Who hears the signs: the client's own player, once the client has started.
    private static volatile Supplier<? extends Entity> listener = () -> null;

    private SignBuzz() {
    }

    /** Tells the signs who hears them: the client's own player, as the client starts; others' never play a buzz. */
    public static void heardBy(Supplier<? extends Entity> player) {
        listener = player;
    }

    /** Buzzes a sign this client tick where its first flickering tube stutters into a buzz now, near the player. */
    public static void tick(SignBlockEntity sign) {
        Level level = sign.getLevel();
        Design design = sign.design();
        if (level == null || !level.isClientSide() || design == null || !sign.switchedOn()
            || !Effects.signBuzzes(design.tubes(), EffectClock.drawn(level), sign.getBlockPos().asLong())) {
            return;
        }
        Vec3 middle = SignSpace.inWorld(sign.getBlockPos(), sign.getBlockState().getValue(SignBlock.FACING),
            design.width() / 2.0, design.height() / 2.0, 0.1);
        Entity player = listener.get();
        if (player != null && player.level() == level && player.distanceToSqr(middle) < HEARD * HEARD) {
            level.playLocalSound(middle.x, middle.y, middle.z, BUZZ, SoundSource.BLOCKS, VOLUME, 1, false);
            played++;
        }
    }

    /** How many buzzes this client has played. */
    public static int played() {
        return played;
    }
}
