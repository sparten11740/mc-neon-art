package dev.neonart.light.client;

import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.HaloShares;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.client.SignDrawing;
import dev.neonart.sign.client.SignMeshes;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * A casting sign's halo, its glow, drawn over the light it casts rather than in the frame's pass, as strongly as its
 * light does not show: each quad of it at {@code 1 - shown} of the light it stands in for ({@link HaloShares}), whole
 * where it stands in for none, so as a light fades in its halo fades out and the two sum without a dip, and a light
 * left out, past the light renderer's cap or waiting, keeps its halo. Quads at no strength are skipped, so a sign whose
 * light all shows writes none. Only the signs drawn this frame with their glow left out are written, the nearest
 * first, each whole or not at all, as the batch holds only so many quads a frame: a sign that finds no room draws its
 * glow in the pass from the next frame, one frame without it, and goes back over the light once there is room again.
 */
public final class SignHalos {
    /** How far off a sign's halo is drawn, in blocks: as far as its renderer draws it. */
    static final double FARTHEST = 64;

    /** Each mesh's quads' lights, for the lights they were worked out for. */
    private record Shares(List<Segment> lights, int[] lightOf) {
    }

    /** A sign's halo asked for this frame: whether its glow was left out of the pass, and its quads at any strength. */
    record Wanted<T>(T sign, boolean leftOut, int quads) {
    }

    /**
     * What the last frame wrote over the light: the signs drawn with their glow left out, the quads their halos hold
     * whole, the quads written, and the signs whose halos found no room.
     */
    public record Frame(int drawn, int whole, int written, int crowded) {
    }

    private static final Map<TubeMesh, Shares> SHARES = new WeakHashMap<>();
    // The signs drawn this frame while their halos are drawn over the light, each with whether it left its glow out.
    private static final Map<SignBlockEntity, Boolean> DRAWN = new WeakHashMap<>();
    // The signs whose halos found no room, drawing their glow in the pass until there is room again.
    private static final Set<SignBlockEntity> CROWDED = Collections.newSetFromMap(new WeakHashMap<>());
    private static volatile Frame last = new Frame(0, 0, 0, 0);

    private SignHalos() {
    }

    /**
     * Whether a sign's halo is drawn over its light this frame, so its renderer leaves its glow out: asked once a frame
     * by the renderer drawing it, which this keeps to know the signs drawn.
     */
    public static boolean overLight(SignBlockEntity sign) {
        if (!OverLight.drawsOverLight() || SignLights.castBy(sign).isEmpty()) {
            return false;
        }
        boolean leftOut = !CROWDED.contains(sign);
        DRAWN.put(sign, leftOut);
        return leftOut;
    }

    /** Writes the halos of the signs drawn this frame near the camera into a frame's batch over the light. */
    public static void write(OverLight.Batch batch, Vec3 camera) {
        List<Wanted<SignBlockEntity>> wanted = new ArrayList<>();
        DRAWN.entrySet().stream()
            .filter(drawn -> Vec3.atCenterOf(drawn.getKey().getBlockPos()).closerThan(camera, FARTHEST))
            .sorted(Comparator.comparingDouble(drawn -> Vec3.atCenterOf(drawn.getKey().getBlockPos())
                .distanceToSqr(camera)))
            .forEach(drawn -> wanted.add(new Wanted<>(drawn.getKey(), drawn.getValue(), quads(drawn.getKey()))));
        DRAWN.clear();
        Set<SignBlockEntity> written = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<SignBlockEntity> crowded = crowded(wanted, batch::room, sign -> written.add(write(sign, batch, camera)));
        CROWDED.clear();
        CROWDED.addAll(crowded);
        last = frame(wanted, written, crowded.size());
    }

    /** What the last frame wrote over the light. */
    public static Frame lastFrame() {
        return last;
    }

    private static Frame frame(List<Wanted<SignBlockEntity>> wanted, Set<SignBlockEntity> written, int crowded) {
        int drawn = 0;
        int whole = 0;
        int quads = 0;
        for (Wanted<SignBlockEntity> sign : wanted.stream().filter(Wanted::leftOut).toList()) {
            Strengths strengths = strengths(sign.sign());
            drawn++;
            whole += strengths == null ? 0 : strengths.glow().count();
            quads += written.contains(sign.sign()) ? sign.quads() : 0;
        }
        return new Frame(drawn, whole, quads, crowded);
    }

    /**
     * Which halos are written, nearest first, each whole or not at all: each asked for wants room for its quads beyond
     * those of the nearer ones it was given, written where it left its glow out of the pass, and held for where it drew
     * it there, so it goes back over the light next frame. The signs that found no room, which draw their glow in the
     * pass next frame.
     */
    static <T> Set<T> crowded(List<Wanted<T>> wanted, IntPredicate room, Consumer<T> write) {
        Set<T> crowded = new HashSet<>();
        int held = 0;
        for (Wanted<T> sign : wanted) {
            if (!room.test(held + sign.quads())) {
                crowded.add(sign.sign());
            } else if (sign.leftOut()) {
                write.accept(sign.sign());
            } else {
                held += sign.quads();
            }
        }
        return crowded;
    }

    // A sign's halo quads at any strength this frame.
    private static int quads(SignBlockEntity sign) {
        Strengths strengths = strengths(sign);
        if (strengths == null) {
            return 0;
        }
        int quads = 0;
        for (int quad = 0; quad < strengths.glow().count(); quad++) {
            quads += strengths.of(quad) > 0 ? 1 : 0;
        }
        return quads;
    }

    // Writes a sign's halo, which the batch has room for; the sign.
    private static SignBlockEntity write(SignBlockEntity sign, OverLight.Batch batch, Vec3 camera) {
        Strengths strengths = strengths(sign);
        if (strengths == null) {
            return sign;
        }
        BlockPos anchor = sign.getBlockPos();
        Matrix4f frame = SignDrawing.frame(new Matrix4f().translation((float) (anchor.getX() - camera.x),
            (float) (anchor.getY() - camera.y), (float) (anchor.getZ() - camera.z)),
            sign.getBlockState().getValue(SignBlock.FACING));
        SignDrawing.drawFaded(batch, frame, strengths.glow(), strengths);
        return sign;
    }

    /** A sign's glow, and the strength each of its quads is drawn at this frame. */
    private record Strengths(TubeMesh.Quads glow, int[] lightOf, float[] strength) implements SignDrawing.Strength {
        @Override
        public float of(int quad) {
            return lightOf[quad] == HaloShares.NONE ? 1 : strength[lightOf[quad]];
        }
    }

    // A sign's glow and its quads' strengths this frame; null where it has no mesh or casts no light.
    @Nullable
    private static Strengths strengths(SignBlockEntity sign) {
        TubeMesh mesh = SignMeshes.of(sign);
        List<Placed> lights = SignLights.castBy(sign);
        if (mesh == null || lights.isEmpty()) {
            return null;
        }
        float[] strength = new float[lights.size()];
        for (int i = 0; i < strength.length; i++) {
            strength[i] = 1 - SignLights.shown(sign, lights.get(i));
        }
        return new Strengths(mesh.layer(Layer.GLOW), sharesOf(mesh, SignLights.fittedBy(sign)), strength);
    }

    private static int[] sharesOf(TubeMesh mesh, List<Segment> lights) {
        Shares shares = SHARES.get(mesh);
        if (shares == null || shares.lights() != lights) {
            shares = new Shares(lights, HaloShares.of(mesh.layer(Layer.GLOW), lights));
            SHARES.put(mesh, shares);
        }
        return shares.lightOf();
    }
}
