package dev.neonart.sign;

import dev.neonart.sign.rules.Mount;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How a sign placed on a block's face is held, and the way it faces: toward the player (docs/backlog/15-mounts.md). On
 * a block's side it hangs flat on the wall, or, looked at {@link #GLANCING} or more off straight, stands out from it on
 * a bracket, facing along the wall back toward the player; on top of a fence or wall it stands on a post, on top of
 * another block on a small base, and under a block it hangs on chains, each facing back along the player's look,
 * snapped to the four ways.
 */
public record Mounting(Mount mount, Direction facing) {
    /** How far off straight at a wall a player looks at the least for a sign placed on it to stand out on a bracket. */
    public static final double GLANCING = Math.toRadians(60);

    /** How a sign placed on a face, by a player looking the way given, is held; on a post where the block is one. */
    public static Mounting of(Direction face, Vec3 look, boolean post) {
        if (face == Direction.UP) {
            return new Mounting(post ? Mount.POST : Mount.BASE, backAlong(look));
        }
        if (face == Direction.DOWN) {
            return new Mounting(Mount.HANGING, backAlong(look));
        }
        double across = Math.hypot(look.x, look.z);
        double straight = across == 0 ? 1 : -(look.x * face.getStepX() + look.z * face.getStepZ()) / across;
        if (straight > Math.cos(GLANCING)) {
            return new Mounting(Mount.WALL, face);
        }
        Direction along = face.getClockWise();
        boolean lookingAlong = look.x * along.getStepX() + look.z * along.getStepZ() > 0;
        Direction facing = lookingAlong ? along.getOpposite() : along;
        return new Mounting(Lie.upright(facing).right() == face ? Mount.BRACKET_LEFT : Mount.BRACKET_RIGHT, facing);
    }

    /** How the sign lies: upright, facing its way. */
    public Lie lie() {
        return Lie.upright(facing);
    }

    /**
     * How a sign used on a block is held, by where the player looks, from their eyes to the point clicked ({@link
     * #look}), or for one of none, as a machine using it, as by one looking straight at the face; on a post where the
     * block clicked is a fence or a wall. Placing a sign and showing where it would go both ask it.
     */
    public static Mounting clicked(BlockState clicked, Direction face, Vec3 point, @Nullable Player player) {
        Vec3 look = player != null ? look(player.getEyePosition(), point, player.getLookAngle())
            : new Vec3(-face.getStepX(), -face.getStepY(), -face.getStepZ());
        return of(face, look, clicked.is(BlockTags.FENCES) || clicked.is(BlockTags.WALLS));
    }

    /**
     * The way a player looks at the point they clicked: from their eyes to it, as their client aimed the click, which
     * reaches the server before the turn that aimed it, so the way it last heard them face may be a tick old; that way
     * only where the point is as good as at their eyes.
     */
    public static Vec3 look(Vec3 eyes, Vec3 clicked, Vec3 facing) {
        Vec3 toward = clicked.subtract(eyes);
        return toward.lengthSqr() < 1e-6 ? facing : toward;
    }

    /** The way of the four back toward a player looking the way given: north for one looking straight up or down. */
    static Direction backAlong(Vec3 look) {
        if (Math.abs(look.x) > Math.abs(look.z)) {
            return look.x > 0 ? Direction.WEST : Direction.EAST;
        }
        return look.z < 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
