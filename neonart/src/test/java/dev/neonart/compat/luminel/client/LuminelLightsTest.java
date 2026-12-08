package dev.neonart.compat.luminel.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.luminel.api.Light;
import dev.luminel.api.LightGroup;
import dev.luminel.api.LightOwner;
import dev.luminel.api.LightStatus;
import dev.luminel.api.LuminelApi;
import dev.luminel.api.SegmentLight;
import dev.luminel.testkit.TestLuminel;
import dev.neonart.NeonArt;
import dev.neonart.light.SignLights.Key;
import dev.neonart.light.SignLights.Placed;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What Neon Art casts through Luminel reaches Luminel as a sign's lights were placed: one group for the sign, made for
 * the client's level and leased, its lights kept by key, so an edit leaves the others shown as they were; taken away
 * once the sign goes, and none cast while Luminel draws nothing. Played against Luminel's test kit, without the game.
 */
class LuminelLightsTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    /** A pink light along a sign's tubes facing east, and a blue one beside it, as SignLights places them. */
    private static final Placed PINK_LIGHT = new Placed(new Key(PINK, 0), 100.1, 64.25, -20.5, 100.1, 65.5, -18.75,
        1, 0, PINK, 10);
    private static final Placed BLUE_LIGHT = new Placed(new Key(BLUE, 0), 100.1, 64.5, -17.5, 100.1, 64.5, -16.25,
        1, 0, BLUE, 10);

    private TestLuminel luminel;
    private final LightOwner owner = LuminelApi.owner(NeonArt.MOD_ID);
    private final Object level = new Object();
    private final Object sign = new Object();
    private LuminelLights lights;

    @BeforeEach
    void start() {
        luminel = TestLuminel.start();
        luminel.enterLevel(level);
        lights = new LuminelLights();
    }

    @Test
    void aSignsLightsAreCastAsPlaced() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        LightGroup group = owner.existingGroup(sign);
        Map<Object, Light> cast = luminel.keyedLights(group);
        assertEquals(2, cast.size());
        SegmentLight pink = (SegmentLight) cast.get(PINK_LIGHT.key());
        assertEquals(SegmentLight.between(100.1, 64.25, -20.5, 100.1, 65.5, -18.75).color(PINK).facing(1, 0, 0)
            .standingInFor(10).reach(Light.reachOfLevel(10)), pink, "along its tubes, facing out, standing in");
        assertTrue(pink.standsIn(), "standing in for the sign's game light");
        assertEquals(Light.reachOfLevel(10), pink.reach(), 1e-6, "reaching as far as that light");
        assertEquals(LuminelLights.LEASE_TICKS, luminel.settings(group).leaseTicks(), "leased");
        assertEquals(List.of(group), luminel.groups(owner), "one group for the sign");
    }

    /** Re-cast with its pink tubes edited, a sign's blue light stays shown as it was; its pink one takes the edit. */
    @Test
    void anEditLeavesTheOtherLightsShown() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        LightGroup group = owner.existingGroup(sign);
        luminel.shownFor(group, BLUE_LIGHT.key(), 1).shownFor(group, PINK_LIGHT.key(), 1);
        Placed edited = new Placed(PINK_LIGHT.key(), 100.1, 64.25, -21.5, 100.1, 65.5, -18.75, 1, 0, PINK, 10);
        lights.cast(sign, level, List.of(edited, BLUE_LIGHT));
        assertEquals(1, group.shownFor(BLUE_LIGHT.key()), 1e-6, "the blue light shown as it was");
        assertEquals(1, group.shownFor(PINK_LIGHT.key()), 1e-6, "the pink light moved, not lit anew");
        assertEquals(LuminelLights.light(edited), luminel.keyedLights(group).get(PINK_LIGHT.key()),
            "the pink light where the edit put it");
    }

    @Test
    void aSignsLightsGoWithIt() {
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        lights.gone(sign);
        assertNull(owner.existingGroup(sign), "its group forgotten");
        assertEquals(List.of(), luminel.lights(owner), "its lights taken away");
    }

    @Test
    void noneAreCastWhileLuminelDrawsNothing() {
        lights.cast(sign, level, List.of(PINK_LIGHT));
        luminel.status(LightStatus.none());
        lights.cast(sign, level, List.of(PINK_LIGHT, BLUE_LIGHT));
        assertEquals(List.of(), luminel.lights(owner), "its lights taken away, none cast");
    }
}
