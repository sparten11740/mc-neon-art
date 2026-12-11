package dev.neonart.light.client;

import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.HaloShares;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.client.SignDrawing;
import dev.neonart.sign.client.SignMeshes;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * A casting sign's halo, its glow, blended over the light it casts rather than drawn in the frame's pass, as strongly
 * as its light does not show: each quad of it at {@code 1 - shown} of the light it stands in for ({@link HaloShares}),
 * whole where it stands in for none, so as a light fades in its halo fades out, and a light left out, past the light
 * renderer's cap or waiting, keeps its halo. Quads at no strength are skipped, so a sign whose light all shows writes
 * none. Only the signs drawn this frame with their glow left out are written, the nearest first, each whole or not at
 * all, as the batch holds only so many quads a frame: a sign that finds no room draws its glow in the pass from the
 * next frame, one frame without it, and goes back over the light once there is room again, no sooner than {@link
 * Crowding} lets it. Each quad is faded too by how bright its tube is in the frame, as its renderer drew it.
 */
public final class SignHalos {
    /** Each mesh's quads' lights, for the lights they were worked out for. */
    private record Shares(List<Segment> lights, int[] lightOf) {
    }

    /**
     * What the last frame wrote over the light: the signs drawn with their glow left out, the quads their halos hold
     * whole, the quads written, and the signs whose halos found no room.
     */
    public record Frame(int drawn, int whole, int written, int crowded) {
    }

    private static final Map<TubeMesh, Shares> SHARES = new WeakHashMap<>();
    // The signs drawn this frame while their halos are drawn over the light, and how bright their tubes are.
    private static final Map<SignBlockEntity, Brightness> DRAWN = new WeakHashMap<>();
    // Which signs' halos find room, frame by frame.
    private static final Crowding<SignBlockEntity> CROWDING = new Crowding<>();
    private static volatile Frame last = new Frame(0, 0, 0, 0);
    // The time spent writing halos since the game started, in nanoseconds: written on the render thread only.
    private static volatile long writingNanos;

    private SignHalos() {
    }

    /**
     * Whether a sign's halo is drawn over its light this frame, so its renderer leaves its glow out: asked once a frame
     * by the renderer drawing it, which this keeps to know the signs drawn, with how bright their tubes are.
     */
    public static boolean overLight(SignBlockEntity sign, Brightness lit) {
        if (!OverLight.drawsOverLight() || SignLights.castBy(sign).isEmpty()) {
            return false;
        }
        DRAWN.put(sign, lit);
        return CROWDING.leftOut(sign);
    }

    /**
     * Writes the halos of the signs drawn this frame into a frame's batch over the light, each sign's strengths worked
     * out once.
     */
    public static void write(OverLight.Batch batch, Vec3 camera) {
        long start = System.nanoTime();
        Map<SignBlockEntity, Brightness> lit = new IdentityHashMap<>(DRAWN);
        List<SignBlockEntity> nearestFirst = lit.keySet().stream().sorted(Comparator.comparingDouble(
            (SignBlockEntity sign) -> Vec3.atCenterOf(sign.getBlockPos()).distanceToSqr(camera))).toList();
        DRAWN.clear();
        Map<SignBlockEntity, Strengths> halos = new IdentityHashMap<>();
        List<Crowding.Drawn<SignBlockEntity>> drawn = new ArrayList<>();
        for (SignBlockEntity sign : nearestFirst) {
            Strengths strengths = strengths(sign, lit.get(sign));
            halos.put(sign, strengths);
            drawn.add(new Crowding.Drawn<>(sign, quads(strengths)));
        }
        List<SignBlockEntity> leftOut = nearestFirst.stream().filter(CROWDING::leftOut).toList();
        Set<SignBlockEntity> written = Collections.newSetFromMap(new IdentityHashMap<>());
        int crowded = CROWDING.next(drawn, batch::room,
            sign -> written.add(write(sign, halos.get(sign), batch, camera))).size();
        last = frame(leftOut, halos, written, crowded);
        writingNanos += System.nanoTime() - start;
    }

    /**
     * The time spent writing halos over the light since the game started, in nanoseconds: read before and after a
     * span of frames, what writing them took over it.
     */
    public static long writingNanos() {
        return writingNanos;
    }

    /** What the last frame wrote over the light. */
    public static Frame lastFrame() {
        return last;
    }

    private static Frame frame(List<SignBlockEntity> leftOut, Map<SignBlockEntity, Strengths> halos,
        Set<SignBlockEntity> written, int crowded) {
        int whole = 0;
        int quads = 0;
        for (SignBlockEntity sign : leftOut) {
            Strengths strengths = halos.get(sign);
            whole += strengths == null ? 0 : strengths.glow().count() * strengths.sides();
            quads += written.contains(sign) ? quads(strengths) : 0;
        }
        return new Frame(leftOut.size(), whole, quads, crowded);
    }

    // A sign's halo quads at any strength this frame, on each side it is drawn.
    private static int quads(@Nullable Strengths strengths) {
        if (strengths == null) {
            return 0;
        }
        int quads = 0;
        for (int quad = 0; quad < strengths.glow().count(); quad++) {
            quads += strengths.of(quad) > 0 ? 1 : 0;
        }
        return quads * strengths.sides();
    }

    // Writes a sign's halo at its strengths, which the batch has room for; the sign.
    private static SignBlockEntity write(SignBlockEntity sign, @Nullable Strengths strengths, OverLight.Batch batch,
        Vec3 camera) {
        if (strengths == null) {
            return sign;
        }
        BlockPos anchor = sign.getBlockPos();
        Matrix4f pose = new Matrix4f().translation((float) (anchor.getX() - camera.x),
            (float) (anchor.getY() - camera.y), (float) (anchor.getZ() - camera.z));
        for (Matrix4f frame : SignDrawing.frames(pose, SignDrawing.Held.of(sign))) {
            SignDrawing.drawFaded(batch, frame, strengths.glow(), strengths, strengths.lit());
        }
        return sign;
    }

    /**
     * A sign's glow, the strength each of its quads is drawn at this frame, how bright its tubes are, and on how many
     * sides it is drawn: two for a free sign.
     */
    private record Strengths(TubeMesh.Quads glow, int[] lightOf, float[] strength, Brightness lit, int sides)
        implements SignDrawing.Strength {
        @Override
        public float of(int quad) {
            return lightOf[quad] == HaloShares.NONE ? 1 : strength[lightOf[quad]];
        }
    }

    // A sign's glow and its quads' strengths this frame; null where it has no mesh, casts no light or has nothing to
    // glow on.
    @Nullable
    private static Strengths strengths(SignBlockEntity sign, Brightness lit) {
        TubeMesh mesh = SignMeshes.of(sign);
        List<Placed> lights = SignLights.castBy(sign);
        SignDrawing.Held held = SignDrawing.Held.of(sign);
        if (mesh == null || lights.isEmpty() || !held.glows()) {
            return null;
        }
        float[] strength = new float[lights.size()];
        for (int i = 0; i < strength.length; i++) {
            strength[i] = 1 - SignLights.shown(sign, lights.get(i));
        }
        return new Strengths(mesh.layer(Layer.GLOW), sharesOf(mesh, SignLights.fittedBy(sign)), strength, lit,
            held.mount().twoSided() ? 2 : 1);
    }

    private static int[] sharesOf(TubeMesh mesh, List<Segment> lights) {
        Shares shares = SHARES.get(mesh);
        if (shares == null || shares.lights() != lights) {
            shares = new Shares(lights, HaloShares.of(mesh.layer(Layer.GLOW), lights, mesh.effects()));
            SHARES.put(mesh, shares);
        }
        return shares.lightOf();
    }
}
