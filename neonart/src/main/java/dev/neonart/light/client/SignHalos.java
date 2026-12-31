package dev.neonart.light.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.SignLights;
import dev.neonart.light.rules.HaloShares;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.client.GlassShell;
import dev.neonart.sign.client.GlowPictures;
import dev.neonart.sign.client.SignDrawing;
import dev.neonart.sign.client.SignMeshes;
import dev.neonart.sign.rules.Mount;
import dev.neonart.tube.rules.PicturedGlow;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A casting sign's halo, its glow, blended over the light it casts rather than drawn in the frame's pass, each of its
 * pictures ({@link PicturedGlow}, {@link GlowPictures}) one quad on each side, as strong as its lights leave it ({@link
 * HaloShares}, {@link SignLights#shown}): as they fade in it fades to {@link HaloShares#KEEP}, and with all of them
 * left out, past the light renderer's cap or waiting, it is whole; and as bright as its tubes are in the frame, as the
 * sign's renderer drew them. Only the signs drawn this frame with their glow left out are written, the nearest first,
 * each whole or not at all, as the batch holds only so many quads a frame: a sign that finds no room draws its glow in
 * the pass from the next frame, one frame without it, and goes back over the light once there is room again, no sooner
 * than {@link Crowding} lets it.
 */
public final class SignHalos {
    /**
     * What the last frame wrote over the light, in quads: the signs drawn with their glow left out, the quads their
     * halos take whole, those written, not of a tube dark then, those of them written at {@link HaloShares#KEEP} as
     * their lights show whole, and on a step's picture, of chasing or writing tubes; and the signs whose halos found no
     * room.
     */
    public record Frame(int drawn, int whole, int written, int kept, int stepped, int crowded) {
    }

    /** A sign drawn this frame, with its mesh, the way it is held and how bright its tubes are. */
    private record Halo(SignBlockEntity sign, TubeMesh mesh, SignDrawing.Held held, Brightness lit) {
        // The quads it takes at most: one for each picture on each side it glows on, two for a free sign's board.
        int quads() {
            return mesh.picturedGlow().pictures().size() * (held.mount().twoSided() && held.glowsIn(1) ? 2 : 1);
        }
    }

    /** The quads written so far this frame. */
    private static final class Written {
        private int quads;
        private int kept;
        private int stepped;
    }

    // How far a pack may shake its picture to smooth edges, a share of the distance: about two pixels.
    private static final float SHAKEN = 0.004F;
    // How far the far face of the pane a sign hangs against lies before its frame, seen through that pane, at most.
    private static final float PANE_REACH = 6F / 16;
    // The least share of its way from the camera a halo is drawn at after a shader pack.
    private static final float NEAREST = 0.5F;
    // How near KEEP a halo's strength counts as kept, past a float's rounding of 1 - (1 - KEEP).
    private static final float KEPT_WITHIN = 1e-4F;
    // The signs drawn this frame while their halos are drawn over the light, and how bright their tubes are.
    private static final Map<SignBlockEntity, Brightness> DRAWN = new WeakHashMap<>();
    // Which signs' halos find room, frame by frame.
    private static final Crowding<SignBlockEntity> CROWDING = new Crowding<>();
    private static volatile Frame last = new Frame(0, 0, 0, 0, 0, 0);
    // The time spent writing halos since the game started, in nanoseconds: written on the render thread only.
    private static volatile long writingNanos;

    private SignHalos() {
    }

    /**
     * Whether a sign's halo is drawn over its light this frame, so its renderer leaves its glow out: asked once a frame
     * by the renderer drawing it, which this keeps to know the signs drawn, with how bright their tubes are.
     */
    public static boolean overLight(SignBlockEntity sign, Brightness lit) {
        if (!OverLight.drawsOverLight()) {
            return false;
        }
        boolean afterPack = OverLight.drawnByItself();
        // A sign of another level than the player's, as in a schematic's preview, is drawn elsewhere than it lies.
        if (afterPack ? sign.getLevel() != Minecraft.getInstance().level
            : SignLights.castBy(sign).isEmpty()) {
            return false;
        }
        if (afterPack && blinded()) {
            return true;
        }
        DRAWN.put(sign, lit);
        return CROWDING.leftOut(sign);
    }

    // Whether the player is blinded: no halo is drawn under a shader pack then, as its darkness hides none drawn after
    // it, and some packs hide none drawn before.
    private static boolean blinded() {
        return Minecraft.getInstance().getCameraEntity() instanceof LivingEntity seeing
            && (seeing.hasEffect(MobEffects.BLINDNESS) || seeing.hasEffect(MobEffects.DARKNESS));
    }

    /** Writes the halos of the signs drawn this frame into a frame's batch over the light. */
    public static void write(OverLight.Batch batch, Vec3 camera) {
        long start = System.nanoTime();
        Map<SignBlockEntity, Halo> halos = new IdentityHashMap<>();
        DRAWN.forEach((sign, lit) -> addHalo(halos, sign, lit));
        DRAWN.clear();
        List<Halo> nearestFirst = halos.values().stream().sorted(Comparator.comparingDouble(
            (Halo halo) -> Vec3.atCenterOf(halo.sign().getBlockPos()).distanceToSqr(camera))).toList();
        List<Halo> leftOut = nearestFirst.stream().filter(halo -> CROWDING.leftOut(halo.sign())).toList();
        List<Halo> over = new ArrayList<>();
        int[] taken = {0};
        Consumer<SignBlockEntity> goesOver = sign -> {
            over.add(halos.get(sign));
            taken[0] += halos.get(sign).quads();
        };
        int crowded = CROWDING.next(
            nearestFirst.stream().map(halo -> new Crowding.Drawn<>(halo.sign(), halo.quads())).toList(),
            quads -> batch.room(taken[0] + quads), goesOver).size();
        GlassShell.nextFrame();
        List<Placed> placed = new ArrayList<>(over.stream().map(halo -> Placed.of(halo, camera)).toList());
        if (!placed.isEmpty()) {
            batch.glass(to -> placed.forEach(each -> glassDepth(to, each, camera)));
        }
        // The farthest first, as each is blended over those before it.
        Collections.reverse(placed);
        Written written = new Written();
        placed.forEach(each -> write(each, batch, camera, written));
        last = new Frame(leftOut.size(), leftOut.stream().mapToInt(Halo::quads).sum(), written.quads, written.kept,
            written.stepped, crowded);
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

    // Adds a sign's halo this frame; none where it has no mesh or nothing to glow on.
    private static void addHalo(Map<SignBlockEntity, Halo> halos, SignBlockEntity sign, Brightness lit) {
        TubeMesh mesh = SignMeshes.of(sign);
        SignDrawing.Held held = SignDrawing.Held.of(sign);
        if (mesh != null && held.glows()) {
            halos.put(sign, new Halo(sign, mesh, held, lit));
        }
    }

    /**
     * A sign's halo placed: its glass, unless this frame has placed as much as it may, its halo then over its glass or,
     * after a shader pack, cut by its tubes themselves; and the share of its way from the camera both are drawn at.
     *
     * <p>That is all of it, but after a pack, before the sign, as much less as brings the halo before the sign's own
     * tubes: a pack shakes its picture to smooth edges, the depth with it, so the tubes would cut the halo elsewhere
     * each frame, and their edges flicker; the glass's depth, not shaken, cuts it instead. Scaled about the camera,
     * both stay where they are seen, but lie over what stands out from the sign's plane less than its tubes and the
     * shaking reach. Seen through the pane it hangs against, both come before that too: some packs draw clear glass
     * whole into the depth, which would cut the halo away.
     */
    private record Placed(Halo halo, @Nullable GlassShell glass, float share) {
        static Placed of(Halo halo, Vec3 camera) {
            GlassShell glass = GlassShell.of(halo.mesh(), halo.held());
            float before = OverLight.drawnByItself() ? before(frames(halo, camera, 1).get(0)) : 0;
            Mount mount = halo.held().mount();
            boolean throughPane = mount == Mount.BEHIND_PANE && before > 0 || mount == Mount.ON_PANE && before < 0;
            if (throughPane || mount.twoSided() && halo.held().board()) {
                before = Math.abs(before);
            }
            if (before <= 0) {
                return new Placed(halo, glass, 1);
            }
            Vec3 at = Vec3.atLowerCornerOf(halo.sign().getBlockPos());
            float reach = (float) at.distanceTo(camera) + Math.max(halo.held().width(), halo.held().height());
            float out = Math.max(glass == null ? 0 : glass.out(), throughPane ? PANE_REACH : 0) + SHAKEN * reach;
            return new Placed(halo, glass, Math.max(NEAREST, 1 - out / before));
        }
    }

    // How far the camera is before a frame's plane, in blocks; less than none behind it.
    private static float before(Matrix4f frame) {
        return -frame.getTranslation(new Vector3f()).dot(frame.transformDirection(new Vector3f(0, 0, 1)));
    }

    // A sign's frames from the camera, at a share of their way from it.
    private static List<Matrix4f> frames(Halo halo, Vec3 camera, float share) {
        return SignDrawing.frames(new Matrix4f().scaling(share).mul(fromCamera(halo.sign(), camera)), halo.held());
    }

    // Draws a sign's glass's depth, from the camera, before its halo is written, so the halo is cut away behind it
    // (GlassDepth): the glass of the mesh its halo is of, placed once (GlassShell).
    private static void glassDepth(VertexConsumer to, Placed placed, Vec3 camera) {
        if (placed.glass() != null) {
            Vector3f anchor = fromCamera(placed.halo().sign(), camera).getTranslation(new Vector3f());
            placed.glass().draw(to, anchor.x, anchor.y, anchor.z, placed.share());
        }
    }

    // The pose of a sign's anchor block from the camera.
    private static Matrix4f fromCamera(SignBlockEntity sign, Vec3 camera) {
        BlockPos anchor = sign.getBlockPos();
        return new Matrix4f().translation((float) (anchor.getX() - camera.x), (float) (anchor.getY() - camera.y),
            (float) (anchor.getZ() - camera.z));
    }

    // Writes a sign's halo, which the batch has room for.
    private static void write(Placed placed, OverLight.Batch batch, Vec3 camera, Written written) {
        Halo halo = placed.halo();
        List<Matrix4f> frames = frames(halo, camera, placed.share());
        for (int side = 0; side < frames.size(); side++) {
            // Brought nearer, the glow on a free board's far face would come before the board.
            boolean hidden = placed.share() < 1 && halo.held().board() && before(frames.get(side)) < 0;
            if (hidden || !halo.held().glowsIn(side)) {
                continue;
            }
            for (int p = 0; p < halo.mesh().picturedGlow().pictures().size(); p++) {
                writePicture(halo, p, batch, frames.get(side), written);
            }
        }
    }

    // Writes a sign's picture placed by a frame, as strong as its lights leave it, where and as bright as the picture
    // is drawn now ({@link GlowPictures#shown}).
    private static void writePicture(Halo halo, int p, OverLight.Batch batch, Matrix4f frame, Written written) {
        PicturedGlow glow = halo.mesh().picturedGlow();
        GlowPictures.Shown shown = GlowPictures.game().shown(glow, p, halo.lit());
        if (shown == null) {
            return;
        }
        TubeMesh.Picture picture = glow.pictures().get(p);
        float strength = HaloShares.strength(SignLights.shown(halo.sign(), picture.color(),
            halo.mesh().animations().get(picture.tube()), picture.tube()));
        SignDrawing.drawFaded(batch, frame, picture, shown.tile(), strength * shown.strength());
        written.quads++;
        written.kept += Math.abs(strength - HaloShares.KEEP) < KEPT_WITHIN ? 1 : 0;
        written.stepped += glow.steps(p) > 0 && GlowPictures.game().onSteps(glow, p) ? 1 : 0;
    }
}
