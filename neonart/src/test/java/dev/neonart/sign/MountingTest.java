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

    /**
     * Looked down at sixty degrees or more from level, a block's top takes a sign lying flat on it, and looked up at as
     * steeply its underside one flat under it, each facing the player, held as on a wall; less steeply, a base or
     * chains; a fence's top a post at any look.
     */
    @Test
    void lookedAtSteeplyATopOrUndersideTakesASignLyingFlat() {
        assertEquals(new Mounting(Mount.WALL, Direction.NORTH, Plane.FLOOR), Mounting.of(Direction.UP, below(61),
            false));
        assertEquals(new Mounting(Mount.WALL, Direction.NORTH, Plane.FLOOR), Mounting.of(Direction.UP, below(89),
            false));
        assertEquals(new Mounting(Mount.BASE, Direction.NORTH), Mounting.of(Direction.UP, below(59), false));
        assertEquals(new Mounting(Mount.POST, Direction.NORTH), Mounting.of(Direction.UP, below(80), true));
        assertEquals(new Mounting(Mount.WALL, Direction.NORTH, Plane.CEILING), Mounting.of(Direction.DOWN, below(-61),
            false));
        assertEquals(new Mounting(Mount.HANGING, Direction.NORTH), Mounting.of(Direction.DOWN, below(-59), false));
        assertEquals(new Mounting(Mount.WALL, Direction.NORTH, Plane.FLOOR), Mounting.of(Direction.UP,
            new Vec3(0, -1, 0), false), "straight down, facing north as backAlong has it");
        assertEquals(new Lie(Direction.NORTH, Plane.CEILING), Mounting.of(Direction.DOWN, new Vec3(0, 1, 0), false)
            .lie(), "straight up");
    }

    // A look south, so a sign faces back north, the degrees given below level; above it for less than none.
    /** Placed on glass, a sign stands inside it facing the face clicked, or for a top or underside the player. */
    @Test
    void onGlassItStandsInsideFacingTheFaceClickedOrForATopThePlayer() {
        assertEquals(new Mounting(Mount.GLASS, Direction.SOUTH), Mounting.inGlass(Direction.SOUTH, offStraight(70)),
            "glancing along it as well");
        assertEquals(new Mounting(Mount.GLASS, Direction.EAST), Mounting.inGlass(Direction.EAST, new Vec3(-1, 0, 0)));
        assertEquals(new Mounting(Mount.GLASS, Direction.NORTH), Mounting.inGlass(Direction.UP, below(80)),
            "its top looked down at from the north, upright");
        assertEquals(new Mounting(Mount.GLASS, Direction.WEST), Mounting.inGlass(Direction.DOWN, new Vec3(1, 0.9, 0)));
    }

    /** Placed on a side of a pane, a sign faces the side clicked, before the pane or behind it. */
    @Test
    void onAPaneItFacesTheSideClickedOnEitherSideOfTheGlass() {
        assertEquals(new Mounting(Mount.ON_PANE, Direction.SOUTH), Mounting.onPane(Direction.SOUTH, false));
        assertEquals(new Mounting(Mount.BEHIND_PANE, Direction.EAST), Mounting.onPane(Direction.EAST, true));
    }

    private static Vec3 below(double degrees) {
        double angle = Math.toRadians(degrees);
        return new Vec3(0, -Math.sin(angle), Math.cos(angle));
    }

    @Test
    void itFacesBackAlongTheLookSnappedToTheFourWays() {
        assertEquals(Direction.NORTH, Mounting.backAlong(new Vec3(0.4, 0, 0.5)));
        assertEquals(Direction.WEST, Mounting.backAlong(new Vec3(0.6, 0, 0.5)));
        assertEquals(Direction.SOUTH, Mounting.backAlong(new Vec3(0.1, 0, -0.5)));
        assertEquals(Direction.EAST, Mounting.backAlong(new Vec3(-0.6, 0, -0.5)));
        assertEquals(Direction.NORTH, Mounting.backAlong(new Vec3(0, -1, 0)), "straight down");
    }

    /**
     * A click's look runs from the eyes to the point clicked, whichever way the server last heard them face: here
     * straight at a wall's west face, where the click, from well along the wall, lands a bracket.
     */
    @Test
    void aClicksLookRunsFromTheEyesToThePointClicked() {
        Vec3 eyes = new Vec3(4.5, 2.5, 1.5);
        Vec3 east = new Vec3(1, 0, 0);
        Vec3 look = Mounting.look(eyes, new Vec3(6, 1.5, 5.5), east);
        assertEquals(1.5, look.x, 1e-9);
        assertEquals(-1, look.y, 1e-9);
        assertEquals(4, look.z, 1e-9);
        assertEquals(new Mounting(Mount.BRACKET_LEFT, Direction.NORTH), Mounting.of(Direction.WEST, look, false));
        assertEquals(east, Mounting.look(eyes, eyes.add(0, 0.0001, 0), east), "a point at the eyes");
    }
}
