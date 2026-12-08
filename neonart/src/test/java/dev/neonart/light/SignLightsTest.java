package dev.neonart.light;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.SignLights.Key;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.LightFit;
import dev.neonart.light.rules.LightFit.Segment;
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

    /** A blinking bar's light is keyed by its effect, placed lit whole, and snaps from tick to tick; a steady eases. */
    @Test
    void aLightIsKeyedByItsEffectAndSnapsWhereItDoes() {
        Design blinking = BAR.withTubes(List.of(BAR.tubes().get(0).withEffect(Effect.BLINK)));
        Placed light = SignLights.placed(ANCHOR, Direction.SOUTH, LightFit.fit(blinking)).get(0);
        assertEquals(new Key(PINK, Effect.BLINK, 0), light.key());
        assertEquals(1, light.intensity());
        assertFalse(light.smooth(), "snapping");
        assertEquals(0.25F, light.withIntensity(0.25F).intensity());
        Placed steady = SignLights.placed(ANCHOR, Direction.SOUTH, LightFit.fit(BAR)).get(0);
        assertTrue(steady.smooth() && steady.intensity() == 1, "eased, lit whole");
    }

    /**
     * A light is set for the tick the coming frames draw: a blinking one as it is then, dark on the tick its tube goes
     * dark; an eased one as it is a tick later, as it eases there over that tick.
     */
    @Test
    void aLightIsSetForTheTickTheFramesDraw() {
        long place = ANCHOR.asLong();
        List<Segment> blinking = LightFit.fit(BAR.withTubes(List.of(BAR.tubes().get(0).withEffect(Effect.BLINK))));
        List<Placed> blinks = SignLights.placed(ANCHOR, Direction.SOUTH, blinking);
        assertEquals(1, SignLights.lit(blinks, blinking, Effects.BLINK - 1, place).get(0).intensity(),
            "its last tick on");
        assertEquals(0, SignLights.lit(blinks, blinking, Effects.BLINK, place).get(0).intensity(),
            "dark with its tube");
        List<Segment> pulsing = LightFit.fit(BAR.withTubes(List.of(BAR.tubes().get(0).withEffect(Effect.PULSE))));
        List<Placed> pulses = SignLights.placed(ANCHOR, Direction.SOUTH, pulsing);
        assertEquals(pulsing.get(0).stretch().brightness(31, place),
            SignLights.lit(pulses, pulsing, 30, place).get(0).intensity(), "eased toward how it is a tick on");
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
