package dev.neonart.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.sign.rules.Mount;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** How a sign placed on a face is held and faced, by where the player looks: toward the player, always. */
class MountingTest {
    /** A look turned so many degrees from straight at a wall facing south (looking north), to the east, level. */
    private static Vec3 offStraight(double degrees) {
        double turn = Math.toRadians(degrees);
        return new Vec3(Math.sin(turn), 0, -Math.cos(turn));
    }

    @Test
    void lookedAtUnderSixtyDegreesOffStraightASignLiesFlatOnTheWall() {
        assertEquals(new Mounting(Mount.WALL, Direction.SOUTH), Mounting.of(Direction.SOUTH, offStraight(0), false));
        assertEquals(new Mounting(Mount.WALL, Direction.SOUTH), Mounting.of(Direction.SOUTH, offStraight(59), false));
        assertEquals(new Mounting(Mount.WALL, Direction.SOUTH), Mounting.of(Direction.SOUTH, offStraight(-59), false));
        assertEquals(Mount.WALL, Mounting.of(Direction.SOUTH, new Vec3(0, -1, 0), false).mount(),
            "looking straight down at a side, as from on top of the wall");
    }

    @Test
    void lookedAtSixtyDegreesOrMoreOffStraightItStandsOutOnABracketFacingThePlayer() {
        // Looking north-east along a wall facing south: the player stands to the west, so the sign faces west, and its
        // right, seen from the west, is south: out from the wall, which is at its left.
        assertEquals(new Mounting(Mount.BRACKET_LEFT, Direction.WEST), Mounting.of(Direction.SOUTH, offStraight(61),
            false));
        // Looking north-west: the player stands to the east, the sign faces east, its right is north, the wall's side.
        assertEquals(new Mounting(Mount.BRACKET_RIGHT, Direction.EAST), Mounting.of(Direction.SOUTH,
            offStraight(-75), false));
        assertEquals(new Mounting(Mount.BRACKET_RIGHT, Direction.NORTH), Mounting.of(Direction.EAST,
            new Vec3(-0.3, 0, 1), false), "a wall facing east, looked at from its north: the wall on the right");
    }

    @Test
    void onTopItStandsOnAPostOrABaseAndUnderneathItHangsEachFacingThePlayer() {
        Vec3 southDown = new Vec3(0.2, -0.5, 1);
        assertEquals(new Mounting(Mount.POST, Direction.NORTH), Mounting.of(Direction.UP, southDown, true));
        assertEquals(new Mounting(Mount.BASE, Direction.NORTH), Mounting.of(Direction.UP, southDown, false));
        assertEquals(new Mounting(Mount.HANGING, Direction.EAST), Mounting.of(Direction.DOWN, new Vec3(-1, 0.4, 0.3),
            true), "a post's fence above is no matter");
    }

    @Test
    void itFacesBackAlongTheLookSnappedToTheFourWays() {
        assertEquals(Direction.NORTH, Mounting.backAlong(new Vec3(0.4, 0, 0.5)));
        assertEquals(Direction.WEST, Mounting.backAlong(new Vec3(0.6, 0, 0.5)));
        assertEquals(Direction.SOUTH, Mounting.backAlong(new Vec3(0.1, 0, -0.5)));
        assertEquals(Direction.EAST, Mounting.backAlong(new Vec3(-0.6, 0, -0.5)));
        assertEquals(Direction.NORTH, Mounting.backAlong(new Vec3(0, -1, 0)), "straight down");
    }
}
