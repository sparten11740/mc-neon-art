package dev.neonart.compat.luminel.client;

import dev.luminel.api.BlockBox;
import dev.luminel.api.Light;
import dev.luminel.api.LightOwner;
import dev.luminel.api.LightState;
import dev.luminel.api.LitDrawing;
import dev.luminel.api.LitFrame;
import dev.luminel.api.LitQuads;
import dev.luminel.api.LuminelApi;
import dev.luminel.api.SegmentLight;
import dev.luminel.api.TexturedQuads;
import dev.neonart.NeonArt;
import dev.neonart.client.ClientPlatform;
import dev.neonart.client.ShaderPacks;
import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.client.OverLight;
import dev.neonart.sign.client.AfterPack;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * Neon Art with Luminel: while Luminel draws, each sign casts real light in its tubes' colors on what is round it, a
 * pink heart washing its wall pink and a blue arrow blue beside it. A sign's lights ({@link SignLights}) are one group
 * of Luminel's, kept for the sign ({@link LightOwner#keyedGroupFor}), so it goes with the sign, and made for the
 * client's level, so Luminel clears it too as the client leaves; given whole each client tick of the sign, which renews
 * its lease, so the light goes soon after the sign stops ticking; and kept by each light's key, its stretch's under the
 * sign's detail, which reads back by those keys how much of each Luminel shows and which it left out for its cap. Each
 * light lies along its tubes' axis, faces out of the wall, so it lights the room and not the far side of the wall,
 * stands in for the game light its sign gives ({@link Light#standsInFor}), so the floor beside a pink sign reads pink
 * rather than pale, for its share of it among the lights crossing the same cells ({@link Light#standInShare}), so a
 * sign of many tubes lights as one light of its level does, and reaches as far as that light does; as bright as its
 * tubes' effect has it, snapping from tick to tick where that effect does ({@link Light#smooth}), eased between ticks
 * otherwise. Luminel is also what a sign's halo is drawn over ({@link OverLight}): handed to it as quads it blends over
 * its light once it has laid it, by the one drawing handed to {@link LuminelApi#drawAfterLights}, into
 * {@link LitFrame#beforeTranslucents}, as Luminel's guide asks of the halo of a light that stands in: where the halo
 * shows, the sign's own game light is still on the wall, which blending tints the halo's color where adding would wash
 * it toward white, as the glow blends in the frame's pass without Luminel. Drawn there while Luminel's handle on that
 * drawing says it calls it in the frame drawn, else within the frame's pass. Where Luminel draws nothing (under a
 * shader pack it leaves alone, say), a sign's lights are let go and its halo shows whole. Entered by
 * {@link dev.neonart.compat.Compat}'s client table where Luminel is loaded.
 */
public final class LuminelLights implements SignLights.Renderer, OverLight.Renderer, Consumer<ClientPlatform> {
    /** How long a sign's lights outlast its last client tick, in client ticks, should nothing take them away. */
    static final int LEASE_TICKS = 10;
    /**
     * Whether Iris and Oculus, with no shader pack on, hold what block entities draw back until Luminel has laid its
     * light: up to 1.21.1. A sign's board would come over a halo drawn with that light.
     */
    static final boolean SIGNS_HELD_BACK =
        //? if <1.21.11 {
        true;
        //?} else
        /*false;*/

    private final LightOwner owner = LuminelApi.owner(NeonArt.MOD_ID);
    /**
     * Luminel's handle on what is drawn over its light, which says each frame whether Luminel calls it, and stops it;
     * null until that is handed over as the client starts.
     */
    private volatile LitDrawing overLightHandle;

    /**
     * The integration, refused here where Luminel is older than the API it was built against: a light's share of its
     * blocks' light (1.0.0-alpha.1), the box of blocks it stands in for (1.0.0-alpha.3), how many lights it counts as
     * (1.0.0-alpha.5) and the level it stands in for, by its name since 1.0.0-alpha.6, are asked for once, so a
     * Luminel without them fails as {@link dev.neonart.compat.Compat} enters this, which says so and leaves Luminel
     * be, rather than on the first sign's tick.
     */
    public LuminelLights() {
        SegmentLight.between(0, 0, 0, 1, 0, 0).standsInFor(1).standInShare(1).standInBox(BlockBox.of(0, 0, 0, 0, 0, 0))
            .countsAs(1);
    }

    /** Casts every sign's light through Luminel from now on, and draws the signs' halos over it. */
    @Override
    public void accept(ClientPlatform platform) {
        SignLights.castThrough(this);
        OverLight.drawThrough(this);
    }

    @Override
    public void cast(Object sign, Object level, List<Placed> lights) {
        if (!LuminelApi.drawing()) {
            gone(sign);
            return;
        }
        Map<Integer, Light> keyed = new LinkedHashMap<>();
        lights.forEach(light -> keyed.put(light.key(), light(light)));
        owner.<Integer>keyedGroupFor(sign, level).lease(LEASE_TICKS).set(keyed);
    }

    @Override
    public void gone(Object sign) {
        owner.forget(sign);
    }

    @Override
    public float shown(Object sign, int key) {
        return owner.<Integer>existingKeyedGroup(sign).map(group -> group.visibility(key)).orElse(0F);
    }

    /** Whether a light the sign cast, by its key, was in sight in Luminel's last frame, as its cap ranks lights. */
    @Override
    public boolean inSight(Object sign, int key) {
        return owner.<Integer>existingKeyedGroup(sign).filter(group -> group.inSight(key)).isPresent();
    }

    /**
     * Whether Luminel left a light the sign cast out of the frame for its cap on lights a frame, by its key; not one
     * chosen and waiting a few ticks for a place while others fade out ({@link LightState#WAITING_FOR_PLACE}).
     */
    @Override
    public boolean pastCap(Object sign, int key) {
        return owner.<Integer>existingKeyedGroup(sign).filter(group -> group.state(key) == LightState.PAST_CAP)
            .isPresent();
    }

    /**
     * The most lights Luminel draws a frame, by the player's setting where lower than its backend's; no cap while it
     * draws none, nor before its first frame, while its status knows none.
     */
    @Override
    public int maxLights() {
        return LuminelApi.status().maxLights().orElse(Integer.MAX_VALUE);
    }

    /**
     * While Luminel calls what is drawn over its light in the frame being drawn, as its handle says: an answer for the
     * whole frame from its start; never before the drawing is handed over, nor once Luminel has stopped calling it,
     * having dropped it as it drops one that throws, or been told to stop; nor where the signs are held back until
     * then ({@link #SIGNS_HELD_BACK}), as their halos drawn with them come over the light anyway.
     */
    @Override
    public boolean drawsOverLight() {
        LitDrawing handed = overLightHandle;
        return handed != null && handed.calledThisFrame()
            && !(SIGNS_HELD_BACK && ShaderPacks.loadable() && !ShaderPacks.inUse());
    }

    /** Hands Luminel, once, what it calls each frame once its light is laid, keeping its handle. */
    @Override
    public void drawingOverLight(BiConsumer<OverLight.Batch, Vec3> drawing) {
        overLightHandle = LuminelApi.drawAfterLights(frame -> {
            Vec3 camera = new Vec3(frame.cameraX(), frame.cameraY(), frame.cameraZ());
            if (OverLight.drawnByItself()) {
                AfterPack.draw(frame.view(), camera);
            } else {
                drawing.accept(blended(frame.beforeTranslucents()), camera);
            }
        });
    }

    /** Stops Luminel calling what is drawn over its light, by its handle, from the next frame. */
    @Override
    public void stopDrawingOverLight() {
        LitDrawing handed = overLightHandle;
        if (handed != null) {
            handed.remove();
        }
    }

    /**
     * A frame's quads Luminel blends over its light, taking corners from the camera, on a texture named by its id,
     * a quad dropped past its room.
     */
    static OverLight.Batch blended(LitQuads quads) {
        return new OverLight.Batch() {
            @Override
            public boolean room(int more) {
                return quads.room(more);
            }

            @Override
            public OverLight.Textured on(String texture) {
                TexturedQuads textured = quads.textured(texture);
                return textured::cornerFromCamera;
            }
        };
    }

    /**
     * A sign's light as Luminel's: along its tubes' axis end to end, in its color, facing out of the wall, or no way
     * for a free sign, which lights both sides, standing in
     * for its share of its sign's game light, in its box too where it has one, and reaching as far as that light does,
     * which standing in for it sets, as bright as it is now, eased between ticks or not, and counting as as many
     * lights as it stands for, which Luminel holds within its most ({@link Light#MAX_COUNT}).
     */
    static SegmentLight light(Placed light) {
        SegmentLight lying = SegmentLight.between(light.x1(), light.y1(), light.z1(), light.x2(), light.y2(),
            light.z2()).color(light.color()).standsInFor(light.light()).standInShare(light.share())
            .intensity(light.intensity()).smooth(light.smooth()).countsAs(counted(light.countsAs()));
        boolean faces = light.facingX() != 0 || light.facingY() != 0 || light.facingZ() != 0;
        SegmentLight facing = faces ? lying.facing(light.facingX(), light.facingY(), light.facingZ()) : lying;
        BoundingBox box = light.box();
        return box == null ? facing
            : facing.standInBox(BlockBox.of(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
    }

    // How many lights a light counts as: one for a count of none (NaN), which Luminel refuses.
    private static float counted(float count) {
        return Float.isNaN(count) ? 1 : count;
    }
}
