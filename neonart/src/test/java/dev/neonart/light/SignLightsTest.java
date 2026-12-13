package dev.neonart.light;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Effects;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.DetailLevels;
import dev.neonart.light.rules.HaloShares;
import dev.neonart.light.rules.LightFit;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.light.rules.SignDetail;
import dev.neonart.sign.Lie;
import dev.neonart.sign.Plane;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.Mount;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import dev.neonart.tube.rules.TubeMesh.Quads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
        Placed light = SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), LightFit.fit(BAR).get(0));
        double off = TubeMesh.AXIS / 16;
        assertEquals(100 + 4 / 16.0, Math.min(light.x1(), light.x2()), 1e-6);
        assertEquals(100 + 28 / 16.0, Math.max(light.x1(), light.x2()), 1e-6);
        assertEquals(64.5, light.y1(), 1e-6);
        assertEquals(64.5, light.y2(), 1e-6);
        assertEquals(-20 + off, light.z1(), 1e-6, "off the wall at the anchor's north face");
        assertEquals(-20 + off, light.z2(), 1e-6);
        assertEquals(0, light.facingX());
        assertEquals(0, light.facingY(), "level");
        assertEquals(1, light.facingZ(), "out of the wall, south");
        assertEquals(Effect.STEADY, light.effect());
        assertEquals(PINK, light.color());
        assertEquals(Signs.LIGHT, light.light(), "standing in for the sign's game light");
    }

    /** A free sign's bar lights from its blocks' middle, between its two faces' tubes, facing no way: both sides. */
    @Test
    void aFreeSignLightsFromItsMiddleBothWays() {
        for (Mount mount : List.of(Mount.BRACKET_LEFT, Mount.HANGING, Mount.POST, Mount.BASE)) {
            Placed light = SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), mount, LightFit.fit(BAR).get(0));
            assertEquals(-20 + 0.5, light.z1(), 1e-6, mount + ": in the middle of the anchor's block");
            assertEquals(-20 + 0.5, light.z2(), 1e-6, mount + ": in the middle of the anchor's block");
            assertEquals(64.5, light.y1(), 1e-6, mount + ": along the bar");
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Placed light = SignLights.placed(ANCHOR, Lie.upright(facing), Mount.HANGING, LightFit.fit(BAR).get(0));
            Vec3 left = SignSpace.inWorld(ANCHOR, Lie.upright(facing), 4 / 16.0, 0.5, 0.5);
            assertEquals(0, Math.min(left.distanceTo(new Vec3(light.x1(), light.y1(), light.z1())),
                left.distanceTo(new Vec3(light.x2(), light.y2(), light.z2()))), 1e-6, facing + ": in the middle");
            assertEquals(0, light.facingX(), facing + ": facing no way");
            assertEquals(0, light.facingY(), facing + ": facing no way");
            assertEquals(0, light.facingZ(), facing + ": facing no way");
        }
        assertEquals(SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), LightFit.fit(BAR).get(0)),
            SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), Mount.WALL, LightFit.fit(BAR).get(0)),
            "on a wall as before");
    }

    /** A blinking bar's light carries its effect, placed lit whole, and snaps from tick to tick; a steady eases. */
    @Test
    void aLightCarriesItsEffectAndSnapsWhereItDoes() {
        Design blinking = BAR.withTubes(List.of(BAR.tubes().get(0).withEffect(Effect.BLINK)));
        Placed light = SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), LightFit.fit(blinking).get(0));
        assertEquals(Effect.BLINK, light.effect());
        assertEquals(1, light.intensity());
        assertFalse(light.smooth(), "snapping");
        assertEquals(0.25F, light.withIntensity(0.25F).intensity());
        Placed steady = SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), LightFit.fit(BAR).get(0));
        assertTrue(steady.smooth() && steady.intensity() == 1, "eased, lit whole");
    }

    /**
     * A light is set for the tick the coming frames draw: a blinking one as it is then, dark on the tick its tube goes
     * dark; an eased one as it is a tick later, as it eases there over that tick.
     */
    @Test
    void aLightIsSetForTheTickTheFramesDraw() {
        long place = ANCHOR.asLong();
        Segment blinking = LightFit.fit(BAR.withTubes(List.of(BAR.tubes().get(0).withEffect(Effect.BLINK)))).get(0);
        Placed blinks = SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), blinking);
        assertEquals(1, SignLights.lit(blinks, blinking, Effects.BLINK - 1, place).intensity(), "its last tick on");
        assertEquals(0, SignLights.lit(blinks, blinking, Effects.BLINK, place).intensity(), "dark with its tube");
        Segment pulsing = LightFit.fit(BAR.withTubes(List.of(BAR.tubes().get(0).withEffect(Effect.PULSE)))).get(0);
        Placed pulses = SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), pulsing);
        assertEquals(pulsing.stretch().brightness(31, place), SignLights.lit(pulses, pulsing, 30, place).intensity(),
            "eased toward how it is a tick on");
    }

    /** Signs in a row along any axis, at any spacing up to eight blocks, take at least three first holds of four. */
    @Test
    void signsInARowProbeApart() {
        for (Direction along : Direction.values()) {
            for (int spacing = 1; spacing <= 8; spacing++) {
                Set<Integer> holds = holdsInARow(along, spacing);
                assertTrue(holds.size() >= 3, along + " every " + spacing + ": " + holds);
            }
        }
    }

    // The first holds of eight signs in a row from the anchor, so many blocks apart along a direction.
    private static Set<Integer> holdsInARow(Direction along, int spacing) {
        Set<Integer> holds = new HashSet<>();
        for (int sign = 0; sign < 8; sign++) {
            holds.add(SignLights.firstHold(ANCHOR.relative(along, spacing * sign)));
        }
        return holds;
    }

    /**
     * A sign of five lights casts them at every detail in stretch order, its empty stretches left out, each paired by
     * its place with the light it was fitted as, as its halos pair them, and counting as its level's lights do.
     */
    @Test
    void eachLightCastPairsWithItsFitByPlace() {
        List<Tube> tubes = new ArrayList<>();
        int[] colors = {0xFF2D95, 0x2D6BFF, 0x2DFF6A, 0xFFE6C4, 0xB02DFF};
        for (int tube = 0; tube < colors.length; tube++) {
            tubes.add(Tube.open(colors[tube], List.of(Point.sharp(4 + 18 * tube, 8), Point.sharp(14 + 18 * tube, 8))));
        }
        DetailLevels levels = DetailLevels.of(Design.blank(6, 1).withTubes(tubes));
        SignLights.Cast cast = SignLights.cast(null, ANCHOR, Lie.upright(Direction.SOUTH), Mount.WALL, levels);
        assertEquals(5, cast(cast, SignDetail.MOST).size(), "three of eight stretches empty");
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            List<Segment> fitted = cast.fittedAt(stretches);
            float counts = levels.countsAs(stretches);
            List<Placed> placed = fitted.stream()
                .map(light -> SignLights.placed(ANCHOR, Lie.upright(Direction.SOUTH), light).withCountsAs(counts))
                .toList();
            assertEquals(placed, cast(cast, stretches), stretches + " stretches");
        }
    }

    /**
     * A light handed a lit cell no light crosses is cast with a box of its own, its cells corner to corner whichever
     * way the sign lies, and the others with none: two bars and a long one on a 4 × 1 board, given two lights, the
     * long bar's two cells the second light's, upright facing north, its cells running west, and on a floor facing
     * east, running north.
     * Every light cast of every template, at every detail and lie, boxed within its sign's cells.
     */
    @Test
    void aLightHandedACellIsCastWithItsOwnBox() {
        Design bars = Design.blank(4, 1).withTubes(List.of(bar(2, 14), bar(18, 30), bar(34, 60)));
        DetailLevels levels = DetailLevels.of(bars, List.of(new Segment(2, 8, 14, 8, PINK, 0, 1),
            new Segment(18, 8, 30, 8, PINK, 0, 1)));
        SignLights.Cast north = SignLights.cast(null, ANCHOR, Lie.upright(Direction.NORTH), Mount.WALL, levels);
        assertEquals(Arrays.asList(null, new BoundingBox(97, 64, -20, 98, 64, -20)),
            cast(north, SignDetail.MOST).stream().map(Placed::box).toList(), "the third and fourth cells, west");
        SignLights.Cast floor = SignLights.cast(null, ANCHOR, new Lie(Direction.EAST, Plane.FLOOR), Mount.WALL,
            levels);
        assertEquals(Arrays.asList(null, new BoundingBox(100, 64, -23, 100, 64, -22)),
            cast(floor, SignDetail.MOST).stream().map(Placed::box).toList(), "the third and fourth cells, north");
        for (Design design : Templates.ALL) {
            for (Plane plane : Plane.values()) {
                List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)
                    .forEach(facing -> assertBoxedWithin(design, new Lie(facing, plane)));
            }
        }
    }

    // Asserts every light of a design's signs lying a way, at every detail, boxed within its sign's cells, if at all.
    private static void assertBoxedWithin(Design design, Lie lie) {
        BoundingBox sign = SignLights.cellsOf(ANCHOR, lie, design);
        SignLights.Cast cast = SignLights.cast(null, ANCHOR, lie, Mount.WALL, DetailLevels.of(design));
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            cast(cast, stretches).stream().map(Placed::box).filter(box -> box != null).forEach(box ->
                assertTrue(box.minX() >= sign.minX() && box.minY() >= sign.minY() && box.minZ() >= sign.minZ()
                    && box.maxX() <= sign.maxX() && box.maxY() <= sign.maxY() && box.maxZ() <= sign.maxZ(),
                    box + " outside " + sign + ", " + lie));
        }
    }

    // A pink bar across a sign's middle, from one place across to another.
    private static Tube bar(int from, int to) {
        return Tube.open(PINK, List.of(Point.sharp(from, 8), Point.sharp(to, 8)));
    }

    /**
     * A level's one light, leaving the top and bottom rows of a 6×4 board facing south to no light, is cast with them
     * in its box, here the sign's cells, running east and up from the anchor; the finest lights, each tube's own, with
     * none.
     */
    @Test
    void aLightLeavingRowsToNoneIsCastWithThemInItsBox() {
        List<Tube> rows = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            rows.add(Tube.open(PINK, List.of(Point.sharp(4, 4 + 8 * row), Point.sharp(92, 4 + 8 * row))));
        }
        DetailLevels levels = DetailLevels.of(Design.blank(6, 4).withTubes(rows));
        SignLights.Cast cast = SignLights.cast(null, ANCHOR, Lie.upright(Direction.SOUTH), Mount.WALL, levels);
        BoundingBox cells = new BoundingBox(100, 64, -20, 105, 67, -20);
        assertTrue(levels.boxed(1));
        assertEquals(List.of(cells), cast(cast, 1).stream().map(Placed::box).toList(), "the sign's cells");
        cast(cast, SignDetail.MOST).forEach(light -> assertNull(light.box(), "every tube's own light, none"));
    }

    /**
     * The same board's glow stands in for a light at every detail (HaloShares), each quad lying within a block of one
     * at the finest: cut to two lights, unboxed, or to its last, boxed, it fades its whole glow with them.
     */
    @Test
    void aBoardsGlowFadesWithItsLightsAtEveryDetail() {
        List<Tube> rows = new ArrayList<>();
        for (int row = 0; row < 8; row++) {
            rows.add(Tube.open(PINK, List.of(Point.sharp(4, 4 + 8 * row), Point.sharp(92, 4 + 8 * row))));
        }
        Design board = Design.blank(6, 4).withTubes(rows);
        DetailLevels levels = DetailLevels.of(board);
        SignLights.Cast cast = SignLights.cast(null, ANCHOR, Lie.upright(Direction.SOUTH), Mount.WALL, levels);
        TubeMesh mesh = TubeMesh.of(board);
        Quads glow = mesh.layer(Layer.GLOW);
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            int[] lightOf = HaloShares.of(glow, cast.fittedAt(stretches), cast.fittedAt(SignDetail.MOST),
                mesh.animations());
            long none = Arrays.stream(lightOf).filter(light -> light == HaloShares.NONE).count();
            assertEquals(0, none, stretches + " stretches: quads standing in for no light, of " + lightOf.length);
        }
        assertTrue(!levels.boxed(2) && levels.boxed(1), "two lights unboxed, the last boxed");
    }

    /**
     * Nine short pink bars spread over a 6×4 board, more than its eight lights: the glow no light comes within a block
     * of at the finest detail stays whole at every detail, though a light of its kind is cast at each, and the rest
     * stands in for a light at every detail.
     */
    @Test
    void glowNoLightComesNearAtTheFinestDetailStaysWholeAtEveryDetail() {
        List<Tube> bars = new ArrayList<>();
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 3; row++) {
                int x = 12 + 34 * column;
                bars.add(Tube.open(PINK, List.of(Point.sharp(x, 6 + 26 * row), Point.sharp(x + 4, 6 + 26 * row))));
            }
        }
        Design board = Design.blank(6, 4).withTubes(bars);
        SignLights.Cast cast = SignLights.cast(null, ANCHOR, Lie.upright(Direction.SOUTH), Mount.WALL,
            DetailLevels.of(board));
        TubeMesh mesh = TubeMesh.of(board);
        Quads glow = mesh.layer(Layer.GLOW);
        List<Segment> finest = cast.fittedAt(SignDetail.MOST);
        int[] atFinest = HaloShares.of(glow, finest, finest, mesh.animations());
        assertTrue(Arrays.stream(atFinest).anyMatch(light -> light == HaloShares.NONE), "a bar far from every light");
        for (int stretches = SignDetail.MOST / 2; stretches >= 1; stretches /= 2) {
            int[] lightOf = HaloShares.of(glow, cast.fittedAt(stretches), finest, mesh.animations());
            for (int quad = 0; quad < lightOf.length; quad++) {
                assertEquals(atFinest[quad] == HaloShares.NONE, lightOf[quad] == HaloShares.NONE,
                    stretches + " stretches, quad " + quad);
            }
        }
    }

    // The lights a cast gives at so many stretches, stretch by stretch, the empty ones left out.
    private static List<Placed> cast(SignLights.Cast cast, int stretches) {
        List<Placed> lights = new ArrayList<>();
        for (int stretch = 0; stretch < stretches; stretch++) {
            Placed light = cast.at(stretches, stretch, 0);
            if (light != null) {
                lights.add(light);
            }
        }
        return lights;
    }

    /**
     * Lying any way, upright or flat, a sign's light lies where SignSpace puts its tube and faces out of the sign's
     * front: the way it faces upright, the sky on a floor, the ground under a ceiling.
     */
    @Test
    void aSignLightsWhereItsTubesLieFacingOutOfItsFront() {
        for (Plane plane : Plane.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Lie lie = new Lie(facing, plane);
                Placed light = SignLights.placed(ANCHOR, lie, LightFit.fit(BAR).get(0));
                Vec3 left = SignSpace.inWorld(ANCHOR, lie, 4 / 16.0, 0.5, TubeMesh.AXIS / 16);
                Vec3 right = SignSpace.inWorld(ANCHOR, lie, 28 / 16.0, 0.5, TubeMesh.AXIS / 16);
                Vec3 one = new Vec3(light.x1(), light.y1(), light.z1());
                Vec3 other = new Vec3(light.x2(), light.y2(), light.z2());
                double apart = Math.min(one.distanceTo(left) + other.distanceTo(right),
                    one.distanceTo(right) + other.distanceTo(left));
                assertEquals(0, apart, 1e-6, lie + ": along its tube");
                Direction out = lie.out();
                assertEquals(List.of((double) out.getStepX(), (double) out.getStepY(), (double) out.getStepZ()),
                    List.of(light.facingX(), light.facingY(), light.facingZ()), lie + ": facing out");
            }
        }
    }
}
