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
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * A casting sign's halo, its glow, drawn over the light it casts rather than in the frame's pass, as strongly as its
 * light does not show: each quad of it at {@code 1 - shown} of the light it stands in for ({@link HaloShares}), whole
 * where it stands in for none, so as a light fades in its halo fades out and the two sum without a dip, and a light
 * left out, past the light renderer's cap or waiting, keeps its halo. Quads at no strength are skipped, so a sign whose
 * light all shows writes none. The nearest signs first, as the batch holds only so many quads a frame.
 */
public final class SignHalos {
    /** How far off a sign's halo is drawn, in blocks: as far as its renderer draws it. */
    static final double FARTHEST = 64;

    /** Each mesh's quads' lights, for the lights they were worked out for. */
    private record Shares(List<Segment> lights, int[] lightOf) {
    }

    private static final Map<TubeMesh, Shares> SHARES = new WeakHashMap<>();

    private SignHalos() {
    }

    /** Whether a sign's halo is drawn over its light this frame, so its renderer leaves it out. */
    public static boolean overLight(SignBlockEntity sign) {
        return OverLight.drawsOverLight() && !SignLights.castBy(sign).isEmpty();
    }

    /** Writes every casting sign's halo near the camera into a frame's batch over the light, the nearest first. */
    public static void write(OverLight.Batch batch, Vec3 camera) {
        List<SignBlockEntity> near = SignLights.casting().stream()
            .filter(sign -> Vec3.atCenterOf(sign.getBlockPos()).closerThan(camera, FARTHEST))
            .sorted(Comparator.comparingDouble(sign -> Vec3.atCenterOf(sign.getBlockPos()).distanceToSqr(camera)))
            .toList();
        for (SignBlockEntity sign : near) {
            if (!write(sign, batch, camera)) {
                return;
            }
        }
    }

    // Writes a sign's halo; whether the batch had room for all of it.
    private static boolean write(SignBlockEntity sign, OverLight.Batch batch, Vec3 camera) {
        TubeMesh mesh = SignMeshes.of(sign);
        List<Placed> lights = SignLights.castBy(sign);
        if (mesh == null || lights.isEmpty()) {
            return true;
        }
        int[] lightOf = sharesOf(mesh, SignLights.fittedBy(sign));
        float[] strength = new float[lights.size()];
        for (int i = 0; i < strength.length; i++) {
            strength[i] = 1 - SignLights.shown(sign, lights.get(i));
        }
        BlockPos anchor = sign.getBlockPos();
        Matrix4f frame = SignDrawing.frame(new Matrix4f().translation((float) (anchor.getX() - camera.x),
            (float) (anchor.getY() - camera.y), (float) (anchor.getZ() - camera.z)),
            sign.getBlockState().getValue(SignBlock.FACING));
        return SignDrawing.drawFaded(batch, frame, mesh.layer(Layer.GLOW),
            quad -> lightOf[quad] == HaloShares.NONE ? 1 : strength[lightOf[quad]]);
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
