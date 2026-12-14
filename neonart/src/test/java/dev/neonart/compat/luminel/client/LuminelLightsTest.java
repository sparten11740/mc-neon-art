package dev.neonart.compat.luminel.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.luminel.api.BlockBox;
import dev.luminel.api.Light;
import dev.luminel.api.KeyedLightGroup;
import dev.luminel.api.LightOwner;
import dev.luminel.api.LightState;
import dev.luminel.api.LitFrame;
import dev.luminel.api.LuminelApi;
import dev.luminel.api.SegmentLight;
import dev.luminel.testkit.TestLuminel;
import dev.luminel.testkit.TestLuminel.Corner;
import dev.luminel.testkit.TestLuminel.Status;
import dev.neonart.NeonArt;
import dev.neonart.design.rules.Effect;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.client.OverLight;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What Neon Art casts through Luminel reaches Luminel as a sign's lights were placed: one group for the sign, made for
 * the client's level and leased, its lights kept by key, so an edit leaves the others shown as they were; taken away
 * once the sign goes, and none cast while Luminel draws nothing. Each light's fade read back by its key, for its halo,
 * which is written into the quads Luminel adds over its light, from the frame's camera, while Luminel lays it. Played
 * against Luminel's test kit, without the game.
 */
class LuminelLightsTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    /** A pink light along a sign's tubes facing east, sharing its cells, and a blue one beside it, as placed. */
    private static final Placed PINK_LIGHT = new Placed(0, 100.1, 64.25, -20.5, 100.1, 65.5, -18.75,
        1, 0, 0, PINK, 10, 0.75F);
    /** A halo's corner: pink, faint. */
    private static final int HALO = 0x48FF2D95;
    private static final Placed BLUE_LIGHT = new Placed(1, 100.1, 64.5, -17.5, 100.1, 64.5, -16.25,
        1, 0, 0, BLUE, 10, 1);

    private TestLuminel luminel;
    private final LightOwner owner = LuminelApi.owner(NeonArt.MOD_ID);
    private final Object level = new Object();
    private final Object sign = new Object();
    private LuminelLights lights;

    @BeforeEach
    void start() {
        luminel = TestLuminel.start().status(Status.ownRenderer());
        luminel.enterLevel(level);
        lights = new LuminelLights();
    }

    /** A light cast as bright as it is now, and eased between ticks or not, as its tubes' effect has it. */
    @Test
    void aLightIsCastAsBrightAsItIsAndSnapsWhereItsEffectDoes() {
        Placed blinking = new Placed(0, Effect.BLINK, 100.1, 64.25, -20.5, 100.1, 65.5, -18.75, 1, 0, 0,
            PINK, 10, 0.75F, 0.25F, false, null, 1);
        lights.cast(sign, level, List.of(blinking, BLUE_LIGHT));
        Map<Integer, Light> cast = luminel.keyedLights(group());
        assertEquals(0.25, cast.get(blinking.key()).intensity(), 1e-6, "as bright as it is");
        assertFalse(cast.get(blinking.key()).smooth(), "snapping");
        assertEquals(1, cast.get(BLUE_LIGHT.key()).intensity(), 1e-6, "a steady light lit whole");
        assertTrue(cast.get(BLUE_LIGHT.key()).smooth(), "and eased");
    }

    /** A light standing for several counts as so many, within what Luminel takes; one for itself alone or none. */
    @Test
    void aLightCountsAsTheLightsItStandsForWithinLuminelsMost() {
        lights.cast(sign, level, List.of(PINK_LIGHT.withCountsAs(2.5F), BLUE_LIGHT.withCountsAs(1000)));
        Map<Integer, Light> cast = luminel.keyedLights(group());
        assertEquals(2.5, cast.get(PINK_LIGHT.key()).countsAs(), 1e-6, "as many as it stands for");
        assertEquals(Light.MAX_COUNT, cast.get(BLUE_LIGHT.key()).countsAs(), 1e-6, "at most Luminel's most");
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT.withCountsAs(Float.NaN)));
        Map<Integer, Light> again = luminel.keyedLights(group());
        assertEquals(1, again.get(PINK_LIGHT.key()).countsAs(), 1e-6, "one for itself alone");
        assertEquals(1, again.get(BLUE_LIGHT.key()).countsAs(), 1e-6, "and one for a count of none");
    }

    @Test
    void aSignsLightsAreCastAsPlaced() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        KeyedLightGroup<Integer> group = group();
        Map<Integer, Light> cast = luminel.keyedLights(group);
        assertEquals(2, cast.size());
        SegmentLight pink = (SegmentLight) cast.get(PINK_LIGHT.key());
        assertEquals(SegmentLight.between(100.1, 64.25, -20.5, 100.1, 65.5, -18.75).color(PINK).facing(1, 0, 0)
            .standsInFor(10).standInShare(0.75F), pink,
            "along its tubes, facing out, standing in for its share");
        assertTrue(pink.standsIn(), "standing in for the sign's game light");
        assertEquals(0.75, pink.standInShare(), 1e-6, "for its share of it");
        assertEquals(SegmentLight.between(0, 0, 0, 1, 0, 0).standsInFor(10).reach(), pink.reach(), 1e-6,
            "reaching as far as that light");
        assertEquals(OptionalInt.of(LuminelLights.LEASE_TICKS), luminel.settings(group).leaseTicks(), "leased");
        assertEquals(List.of(group), luminel.groups(owner), "one group for the sign");
    }

    /** A free sign's light, facing no way, is cast facing every way, as Luminel's start: it lights both sides. */
    @Test
    void aFreeSignsLightFacesEveryWay() {
        Placed free = new Placed(2, 100.5, 64.5, -20.5, 101.5, 64.5, -20.5, 0, 0, 0, PINK, 10, 1);
        assertEquals(SegmentLight.between(100.5, 64.5, -20.5, 101.5, 64.5, -20.5).color(PINK).standsInFor(10)
            .standInShare(1), LuminelLights.light(free), "no facing given");
    }

    /** A sign lying on a floor casts its light facing the sky, as Luminel takes a facing of any way. */
    @Test
    void aFloorSignsLightFacesUp() {
        Placed up = new Placed(3, 100.5, 64.09, -20.5, 101.5, 64.09, -20.5, 0, 1, 0, PINK, 10, 1);
        assertEquals(SegmentLight.between(100.5, 64.09, -20.5, 101.5, 64.09, -20.5).color(PINK).facing(0, 1, 0)
            .standsInFor(10).standInShare(1), LuminelLights.light(up));
    }

    /**
     * A light given its sign's cells as a box stands in for them too, as Luminel's box; a light given none stands in
     * for its own blocks alone.
     */
    @Test
    void aBoxedLightStandsInForItsBoxAndAnotherForItsOwnBlocksAlone() {
        BoundingBox cells = new BoundingBox(100, 64, -21, 100, 65, -18);
        lights.cast(sign, level, List.of(PINK_LIGHT.withBox(cells), BLUE_LIGHT));
        Map<Integer, Light> cast = luminel.keyedLights(group());
        assertEquals(SegmentLight.between(100.1, 64.25, -20.5, 100.1, 65.5, -18.75).color(PINK).facing(1, 0, 0)
            .standsInFor(10).standInShare(0.75F)
            .standInBox(BlockBox.of(100, 64, -21, 100, 65, -18)), cast.get(PINK_LIGHT.key()),
            "standing in for the box");
        assertTrue(cast.get(BLUE_LIGHT.key()).standInBox().isEmpty(),
            "a light given none stands in for its own blocks alone");
    }

    /** Re-cast with its pink tubes edited, a sign's blue light stays shown as it was; its pink one takes the edit. */
    @Test
    void anEditLeavesTheOtherLightsShown() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        KeyedLightGroup<Integer> group = group();
        luminel.visibility(group, BLUE_LIGHT.key(), 1).visibility(group, PINK_LIGHT.key(), 1);
        Placed edited = new Placed(PINK_LIGHT.key(), 100.1, 64.25, -21.5, 100.1, 65.5, -18.75, 1, 0, 0, PINK, 10,
            0.75F);
        lights.cast(sign, level, List.of(edited, BLUE_LIGHT));
        assertEquals(1, group.visibility(BLUE_LIGHT.key()), 1e-6, "the blue light shown as it was");
        assertEquals(1, group.visibility(PINK_LIGHT.key()), 1e-6, "the pink light moved, not lit anew");
        assertEquals(LuminelLights.light(edited), luminel.keyedLights(group).get(PINK_LIGHT.key()),
            "the pink light where the edit put it");
    }

    @Test
    void aSignsLightsGoWithIt() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        lights.gone(sign);
        assertTrue(owner.existingKeyedGroup(sign).isEmpty(), "its group forgotten");
        assertEquals(List.of(), luminel.lights(owner), "its lights taken away");
    }

    /**
     * A sign's lights go with the level the player leaves, and one cast late for that level lights nothing; cast in
     * the level entered, it lights there.
     */
    @Test
    void aSignsLightsStayInTheirLevel() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        Object nether = new Object();
        luminel.enterLevel(nether);
        assertEquals(List.of(), luminel.lights(owner), "gone with the level left");
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        assertEquals(List.of(), luminel.lights(owner), "none for a level the player left");
        lights.cast(sign, nether, List.of(PINK_LIGHT));
        assertEquals(List.of(LuminelLights.light(PINK_LIGHT)), luminel.lights(owner), "lit in the level entered");
    }

    @Test
    void noneAreCastWhileLuminelDrawsNothing() {
        lights.cast(sign, level, List.of(PINK_LIGHT));
        luminel.status(Status.none());
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        assertEquals(List.of(), luminel.lights(owner), "its lights taken away, none cast");
    }
    /** A light's fade read by its key, for its halo: 0, the halo whole, for a sign casting none. */
    @Test
    void eachLightsFadeIsReadByItsKey() {
        assertEquals(0, lights.shown(sign, PINK_LIGHT.key()), 1e-6, "a sign that never cast");
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        luminel.visibility(group(), PINK_LIGHT.key(), 0.25F)
            .visibility(group(), BLUE_LIGHT.key(), 0.75F);
        assertEquals(0.25, lights.shown(sign, PINK_LIGHT.key()), 1e-6);
        assertEquals(0.75, lights.shown(sign, BLUE_LIGHT.key()), 1e-6);
        lights.gone(sign);
        assertEquals(0, lights.shown(sign, PINK_LIGHT.key()), 1e-6, "gone, so its halo shows whole");
    }

    /**
     * Which of a sign's lights Luminel left out for its cap, read by key, for the sign's detail; not one waiting for a
     * place among the drawn, which Luminel chose; none for no sign.
     */
    @Test
    void eachLightPastTheCapIsReadByItsKey() {
        assertFalse(lights.pastCap(sign, PINK_LIGHT.key()), "a sign that never cast");
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        KeyedLightGroup<Integer> group = group();
        luminel.state(group, PINK_LIGHT.key(), LightState.PAST_CAP).state(group, BLUE_LIGHT.key(), LightState.DRAWN);
        assertTrue(lights.pastCap(sign, PINK_LIGHT.key()));
        assertFalse(lights.pastCap(sign, BLUE_LIGHT.key()));
        luminel.state(group, BLUE_LIGHT.key(), LightState.WAITING_FOR_PLACE);
        assertFalse(lights.pastCap(sign, BLUE_LIGHT.key()), "chosen, waiting for a place");
    }

    /** Which of a sign's lights were in sight in Luminel's last frame, read by key; none for no sign. */
    @Test
    void eachLightInSightIsReadByItsKey() {
        assertFalse(lights.inSight(sign, PINK_LIGHT.key()), "a sign that never cast");
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        luminel.inSight(group(), PINK_LIGHT.key(), true)
            .inSight(group(), BLUE_LIGHT.key(), false);
        assertTrue(lights.inSight(sign, PINK_LIGHT.key()));
        assertFalse(lights.inSight(sign, BLUE_LIGHT.key()));
    }

    /** The most lights Luminel draws a frame, as its status gives it. */
    @Test
    void theCapIsLuminels() {
        assertEquals(256, lights.maxLights());
        luminel.status(Status.ownRenderer().maxLights(48));
        assertEquals(48, lights.maxLights());
        luminel.status(Status.none());
        assertEquals(Integer.MAX_VALUE, lights.maxLights(), "no cap while Luminel draws none, not one of 0");
        luminel.status(Status.none().drawing(true));
        assertEquals(Integer.MAX_VALUE, lights.maxLights(), "nor while it knows none");
    }

    @Test
    void theHaloIsDrawnOverTheLightWhileLuminelLaysIt() {
        assertFalse(lights.drawsOverLight(), "not before its drawing is handed over");
        lights.drawingOverLight((batch, camera) -> {
        });
        assertTrue(lights.drawsOverLight(), "while Luminel's own renderer lays its light");
        luminel.status(Status.none());
        assertFalse(lights.drawsOverLight(), "where it lays none");
    }

    /** What a halo writes goes into the quads Luminel blends over its light, from the frame's camera, as given. */
    @Test
    void aHaloIsBlendedOverTheLightFromTheCamera() {
        lights.drawingOverLight(LuminelLightsTest::writeAQuad);
        LitFrame frame = TestLuminel.newFrame(new Matrix4f(), 1000.5, 70.25, -2000.75, 0);
        luminel.callAfterLights(frame);
        List<Corner> corners = TestLuminel.cornersBeforeTranslucents(frame);
        assertEquals(4, corners.size(), "one quad");
        assertEquals(1001.5, corners.get(0).x(), 1e-3, "from the camera");
        assertEquals(72.25, corners.get(0).y(), 1e-3);
        assertEquals(-1997.75, corners.get(0).z(), 1e-3);
        assertEquals(Corner.blended(HALO), corners.get(0).argb(), "blended, as the halo of a light standing in");
    }

    /**
     * A halo's quad on a glow picture's texture goes into the same quads, on that texture by its id, each corner where
     * on it as given, blended alike.
     */
    @Test
    void aHalosPictureIsBlendedOverTheLightOnItsTexture() {
        lights.drawingOverLight(LuminelLightsTest::writeAPictureQuad);
        LitFrame frame = TestLuminel.newFrame(new Matrix4f(), 1000.5, 70.25, -2000.75, 0);
        luminel.callAfterLights(frame);
        List<Corner> corners = TestLuminel.cornersBeforeTranslucents(frame);
        assertEquals(4, corners.size(), "one quad");
        assertEquals(Optional.of("neonart:glow/7"), corners.get(0).texture(), "on the picture's texture");
        assertEquals(0.75F, corners.get(3).u(), 1e-6F, "where on it, as given");
        assertEquals(0.5F, corners.get(3).v(), 1e-6F);
        assertEquals(1004.5, corners.get(3).x(), 1e-3, "from the camera");
        assertEquals(Corner.blended(HALO), corners.get(0).argb(), "blended, as the halo's cells are");
    }

    @Test
    void toldToStopLuminelCallsTheHaloesDrawingNoMore() {
        lights.drawingOverLight((batch, camera) -> {
        });
        lights.stopDrawingOverLight();
        assertFalse(lights.drawsOverLight(), "drawn within the frame's pass from then on");
        assertEquals(List.of("after lights", "stop after lights"), luminel.calls());
    }

    // Writes one quad of a halo's picture from the camera on its texture, as SignHalos does.
    private static void writeAPictureQuad(OverLight.Batch batch, Vec3 camera) {
        assertTrue(batch.room(1), "room for a quad");
        OverLight.Textured on = batch.on("neonart:glow/7");
        for (int corner = 0; corner < 4; corner++) {
            on.corner(1 + corner, 2, 3, corner / 4F, 0.5F, HALO);
        }
    }

    // Writes one quad of a halo from the camera, as SignHalos does, where the frame says it is.
    private static void writeAQuad(OverLight.Batch batch, Vec3 camera) {
        assertEquals(new Vec3(1000.5, 70.25, -2000.75), camera, "told where the frame's camera is");
        assertTrue(batch.room(1), "room for a quad");
        for (int corner = 0; corner < 4; corner++) {
            batch.corner(1 + corner, 2, 3, HALO);
        }
    }

    /** The keyed group Luminel holds for the sign, which it must hold by now. */
    private KeyedLightGroup<Integer> group() {
        return owner.<Integer>existingKeyedGroup(sign).orElseThrow();
    }
}
