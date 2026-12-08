package dev.neonart.effects;

import dev.neonart.design.rules.Design;
import dev.neonart.effects.rules.Effects;
import dev.neonart.mc.Mc;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignSpace;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Flicker's buzz: a sign with a flickering tube buzzing now and then, as one of its stutters starts
 * ({@link Effects#buzzes}), quietly, on the client alone, from the sign's middle, at most once a tick a sign. Heard
 * only near it: played only with a player within {@link #HEARD} blocks, and falling away to nothing there (the sound's
 * attenuation, in the generated sounds.json).
 */
public final class SignBuzz {
    /** How far off a sign's buzz is played at all, in blocks. */
    public static final double HEARD = 8;
    // How loud the buzz is, of the sound's own loudness.
    private static final float VOLUME = 0.35F;
    private static final SoundEvent BUZZ = SoundEvent.createVariableRangeEvent(Mc.id("sign.buzz"));
    // How many buzzes this client has played, for the play tests.
    private static int played;

    private SignBuzz() {
    }

    /** Buzzes a sign this client tick where one of its flickering tubes stutters into a buzz now, near a player. */
    public static void tick(SignBlockEntity sign) {
        Level level = sign.getLevel();
        Design design = sign.design();
        if (level == null || !level.isClientSide() || design == null || !buzzes(design, EffectClock.drawn(level),
            sign.getBlockPos().asLong())) {
            return;
        }
        Vec3 middle = SignSpace.inWorld(sign.getBlockPos(), sign.getBlockState().getValue(SignBlock.FACING),
            design.width() / 2.0, design.height() / 2.0, 0.1);
        boolean near = level.players().stream().anyMatch(player -> player.distanceToSqr(middle) < HEARD * HEARD);
        if (near) {
            level.playLocalSound(middle.x, middle.y, middle.z, BUZZ, SoundSource.BLOCKS, VOLUME, 1, false);
            played++;
        }
    }

    /** How many buzzes this client has played. */
    public static int played() {
        return played;
    }

    // Whether any of a design's tubes buzzes at a tick, on a sign at a place packed as a long.
    private static boolean buzzes(Design design, long tick, long place) {
        for (int tube = 0; tube < design.tubes().size(); tube++) {
            if (Effects.buzzes(design.tubes().get(tube).effect(), tick, Effects.seed(place, tube))) {
                return true;
            }
        }
        return false;
    }
}
