package dev.neonart.compat.luminel.client;

import dev.luminel.api.Light;
import dev.luminel.api.LightOwner;
import dev.luminel.api.LuminelApi;
import dev.luminel.api.SegmentLight;
import dev.neonart.NeonArt;
import dev.neonart.client.ClientPlatform;
import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Neon Art with Luminel: while Luminel draws, each sign casts real light in its tubes' colors on what is round it, a
 * pink heart washing its wall pink and a blue arrow blue beside it. A sign's lights ({@link SignLights}) are one group
 * of Luminel's, kept for the sign ({@link LightOwner#groupFor}), so it goes with the sign, and made for the client's
 * level, so Luminel clears it too as the client leaves; given whole each client tick of the sign, which renews its
 * lease, so the light goes soon after the sign stops ticking; and kept by each light's key, its color and its rank
 * among that color's, so editing one color's tubes leaves the other colors' light steady. Each light lies along its
 * tubes' axis, faces out of the wall, so it lights the room and not the far side of the wall, stands in for the game
 * light its sign gives ({@link Light#standingInFor}), so the floor beside a pink sign reads pink rather than pale, and
 * reaches as far as that light does. Where Luminel draws nothing (under a shader pack it leaves alone, say), a sign's
 * lights are let go. Entered by {@link dev.neonart.compat.Compat}'s client table where Luminel is loaded.
 */
public final class LuminelLights implements SignLights.Renderer, Consumer<ClientPlatform> {
    /** How long a sign's lights outlast its last client tick, in client ticks, should nothing take them away. */
    static final int LEASE_TICKS = 10;

    private final LightOwner owner = LuminelApi.owner(NeonArt.MOD_ID);
    /** Casts every sign's light through Luminel from now on. */
    @Override
    public void accept(ClientPlatform platform) {
        SignLights.castThrough(this);
    }

    @Override
    public void cast(Object sign, Object level, List<Placed> lights) {
        if (!LuminelApi.drawing()) {
            gone(sign);
            return;
        }
        Map<SignLights.Key, Light> keyed = new LinkedHashMap<>();
        lights.forEach(light -> keyed.put(light.key(), light(light)));
        owner.groupFor(sign, level).lease(LEASE_TICKS).set(keyed);
    }

    @Override
    public void gone(Object sign) {
        owner.forget(sign);
    }

    /**
     * A sign's light as Luminel's: along its tubes' axis end to end, in its color, facing out of the wall, standing in
     * for its sign's game light and reaching as far as that light does.
     */
    static SegmentLight light(Placed light) {
        return SegmentLight.between(light.x1(), light.y1(), light.z1(), light.x2(), light.y2(), light.z2())
            .color(light.color()).facing(light.facingX(), 0, light.facingZ()).standingInFor(light.light())
            .reach(Light.reachOfLevel(light.light()));
    }
}
