package dev.neonart.sign;

import dev.neonart.sign.rules.Mount;
import net.minecraft.core.Direction;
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
        return new Mounting(SignSpace.right(facing) == face ? Mount.BRACKET_LEFT : Mount.BRACKET_RIGHT, facing);
    }

    /** The way of the four back toward a player looking the way given: north for one looking straight up or down. */
    static Direction backAlong(Vec3 look) {
        if (Math.abs(look.x) > Math.abs(look.z)) {
            return look.x > 0 ? Direction.WEST : Direction.EAST;
        }
        return look.z < 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
