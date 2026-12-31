package dev.neonart.sign;

import dev.neonart.sign.rules.Mount;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How a sign placed on a block's face is held, the way it faces, toward the player, and the plane it lies in
 * (docs/backlog/15-mounts.md). On a block's side it hangs flat on the wall, or, looked at {@link #GLANCING} or more off
 * straight, stands out from it on a bracket, facing along the wall back toward the player; on top of a fence or wall it
 * stands on a post, on top of another block on a small base, or, looked down at {@link #STEEP} or more, lies flat on
 * it; under a block it hangs on chains, or, looked up at as steeply, lies flat under it; each facing back along the
 * player's look, snapped to the four ways. Placed on any face of a glass block ({@link SignGlass#BLOCKS}), it takes
 * that glass's place, facing the face clicked. Placed on a side of a pane ({@link Panes}), it hangs against it, facing
 * the player: on their side of the glass, or, as they sneak, on the far side, read through it.
 */
public record Mounting(Mount mount, Direction facing, Plane plane) {
    /** How far off straight at a wall a player looks at the least for a sign placed on it to stand out on a bracket. */
    public static final double GLANCING = Math.toRadians(60);
    /**
     * How steeply, from level, a player looks down at a block's top or up at its underside at the least for a sign
     * placed there to lie flat on it.
     */
    public static final double STEEP = Math.toRadians(60);

    /** A sign held by a mount, standing upright, facing a way. */
    public Mounting(Mount mount, Direction facing) {
        this(mount, facing, Plane.UPRIGHT);
    }

    /** How a sign placed on a face, by a player looking the way given, is held; on a post where the block is one. */
    public static Mounting of(Direction face, Vec3 look, boolean post) {
        if (face == Direction.UP && !post && steep(-look.y, look)) {
            return new Mounting(Mount.WALL, backAlong(look), Plane.FLOOR);
        }
        if (face == Direction.UP) {
            return new Mounting(post ? Mount.POST : Mount.BASE, backAlong(look));
        }
        if (face == Direction.DOWN) {
            return steep(look.y, look) ? new Mounting(Mount.WALL, backAlong(look), Plane.CEILING)
                : new Mounting(Mount.HANGING, backAlong(look));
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

    /**
     * How a sign placed on a face of a glass block is held: inside it, upright, facing the face clicked, or for its top
     * or underside back along the player's look.
     */
    public static Mounting inGlass(Direction face, Vec3 look) {
        return new Mounting(Mount.GLASS, face.getAxis().isHorizontal() ? face : backAlong(look));
    }

    /** How a sign placed on a side of a pane is held: before the pane, or behind it, facing the side clicked. */
    public static Mounting onPane(Direction face, boolean farSide) {
        return new Mounting(farSide ? Mount.BEHIND_PANE : Mount.ON_PANE, face);
    }

    /** How the sign lies: facing its way, on its plane. */
    public Lie lie() {
        return new Lie(facing, plane);
    }

    // Whether a look runs at least as steeply as STEEP the way its part given does, up or down.
    private static boolean steep(double toward, Vec3 look) {
        return toward > 0 && toward >= look.length() * Math.sin(STEEP);
    }

    /**
     * How a sign used on a block is held, by where the player looks, from their eyes to the point clicked ({@link
     * #look}), or for one of none, as a machine using it, as by one looking straight at the face; on a post where the
     * block clicked is a fence or a wall, inside it where it is glass, against it where it is a pane. Placing a sign
     * and showing where it would go both ask it.
     */
    public static Mounting clicked(BlockState clicked, Direction face, Vec3 point, @Nullable Player player) {
        if (Panes.is(clicked) && face.getAxis().isHorizontal()) {
            return onPane(face, player != null && player.isSecondaryUseActive());
        }
        Vec3 look = player != null ? look(player.getEyePosition(), point, player.getLookAngle())
            : new Vec3(-face.getStepX(), -face.getStepY(), -face.getStepZ());
        return clicked.is(SignGlass.BLOCKS) ? inGlass(face, look)
            : of(face, look, clicked.is(BlockTags.FENCES) || clicked.is(BlockTags.WALLS));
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
