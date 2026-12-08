package dev.neonart.light;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.light.SignLights.Key;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.LightFit;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.Signs;
import dev.neonart.tube.rules.TubeMesh;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A sign's lights placed in the world: along its tubes' axis, facing out of its wall, keyed, standing in. */
class SignLightsTest {
    private static final int PINK = 0xFF2D95;
    private static final BlockPos ANCHOR = new BlockPos(100, 64, -20);
    /** A pink bar across a sign two blocks wide, half way up. */
    private static final Design BAR = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(4, 8),
        Point.sharp(28, 8))));

    /** Facing south, its right to the east, a sign's bar lights from 4 px to 28 px east, 1.5 px off its wall. */
    @Test
    void aSignFacingSouthLightsAlongItsBar() {
        Placed light = SignLights.placed(ANCHOR, Direction.SOUTH, LightFit.fit(BAR)).get(0);
        double off = TubeMesh.AXIS / 16;
        assertEquals(100 + 4 / 16.0, Math.min(light.x1(), light.x2()), 1e-6);
        assertEquals(100 + 28 / 16.0, Math.max(light.x1(), light.x2()), 1e-6);
        assertEquals(64.5, light.y1(), 1e-6);
        assertEquals(64.5, light.y2(), 1e-6);
        assertEquals(-20 + off, light.z1(), 1e-6, "off the wall at the anchor's north face");
        assertEquals(-20 + off, light.z2(), 1e-6);
        assertEquals(0, light.facingX());
        assertEquals(1, light.facingZ(), "out of the wall, south");
        assertEquals(new Key(PINK, 0), light.key());
        assertEquals(PINK, light.color());
        assertEquals(Signs.LIGHT, light.light(), "standing in for the sign's game light");
    }

    /** Facing any way, a sign's light lies where SignSpace puts its tube and faces the way the sign does. */
    @Test
    void aSignLightsWhereItsTubesLieFacingAnyWay() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Placed light = SignLights.placed(ANCHOR, facing, LightFit.fit(BAR)).get(0);
            Vec3 left = SignSpace.inWorld(ANCHOR, facing, 4 / 16.0, 0.5, TubeMesh.AXIS / 16);
            Vec3 right = SignSpace.inWorld(ANCHOR, facing, 28 / 16.0, 0.5, TubeMesh.AXIS / 16);
            Vec3 one = new Vec3(light.x1(), light.y1(), light.z1());
            Vec3 other = new Vec3(light.x2(), light.y2(), light.z2());
            double apart = Math.min(one.distanceTo(left) + other.distanceTo(right),
                one.distanceTo(right) + other.distanceTo(left));
            assertEquals(0, apart, 1e-6, facing + ": along its tube");
            assertEquals(facing.getStepX(), light.facingX(), facing + ": facing out");
            assertEquals(facing.getStepZ(), light.facingZ(), facing + ": facing out");
        }
    }
}
