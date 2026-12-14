package dev.neonart.sign.client;

import dev.neonart.design.rules.Design;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.rules.SignReach;
import dev.neonart.tube.rules.MeshBudget;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The mesh each sign on the client is drawn with, built off the render thread when it is first drawn and again only
 * once its design changes, so no frame waits on one: a chunk of large signs takes some milliseconds each. Built on the
 * game's own background workers, a few named threads however many signs ask at once. Until its new mesh is built, a
 * sign is drawn as it was, or not yet at all. Held to a budget ({@link HeldMesh}): a mesh is dropped once its sign has
 * gone undrawn for 5 seconds and lies past 64 blocks, in another level or taken down, swept once a second, so turning
 * round finds every sign that near with its mesh on every loader, though NeoForge draws only the signs in view, and
 * one farther, drawn out to the render distance ({@link #inReach}), a moment after; and past
 * {@link MeshBudget#MOST_BYTES} of fine meshes, the signs drawn least lately are built coarser ({@link MeshBudget}), on
 * NeoForge those behind the camera first. Render thread only, which is the client's main thread.
 */
public final class SignMeshes {
    // Client ticks between two sweeps, how long a mesh no frame drew is held at least, and within how many blocks it
    // is held however long undrawn: the 64 the game draws a block entity to by default.
    private static final int SWEEP_EVERY = 20;
    private static final int HELD_UNDRAWN = 100;
    private static final double HELD_WITHIN = 64;
    private static final SignView VIEW = new SignView();
    private static final Map<SignBlockEntity, HeldMesh> HELD = new WeakHashMap<>();
    private static long ticks;

    /**
     * What the client's meshes hold: how many, their bytes, how many are coarse, how many have landed as last asked
     * for, none still building, and the bytes of their glass placed for its depth under halos ({@link GlassShell}).
     */
    public record Holding(int meshes, long bytes, int coarse, int landed, long glassBytes) {
    }

    private SignMeshes() {
    }

    /** The mesh a sign is drawn with, or null where it carries no design or none is built yet; marked drawn. */
    @Nullable
    public static TubeMesh of(SignBlockEntity sign) {
        Design design = sign.design();
        if (design == null) {
            return null;
        }
        return HELD.computeIfAbsent(sign, any -> new HeldMesh(Util.backgroundExecutor())).drawn(design, ticks);
    }

    /**
     * After each client tick: once a second, the meshes dropped that no frame drew in 5 seconds and whose signs are out
     * of reach, and each held one built coarse or fine again as the budget has it.
     */
    public static void clientTick() {
        ticks++;
        GlowPictures.clientTick();
        if (ticks % SWEEP_EVERY != 0) {
            return;
        }
        Vec3 eye = VIEW.eye();
        HELD.entrySet().removeIf(each -> ticks - each.getValue().drawnAt() > HELD_UNDRAWN && !held(each.getKey(), eye));
        List<HeldMesh> held = new ArrayList<>(HELD.values());
        boolean[] coarse = MeshBudget.coarse(held.stream().map(HeldMesh::budgeted).toList(), MeshBudget.MOST_BYTES);
        for (int place = 0; place < coarse.length; place++) {
            held.get(place).hold(coarse[place]);
        }
    }

    /** What the client's meshes hold now. */
    public static Holding holding() {
        long bytes = 0;
        int coarse = 0;
        int landed = 0;
        for (HeldMesh held : HELD.values()) {
            bytes += held.bytes();
            coarse += held.coarse() ? 1 : 0;
            landed += held.landed() ? 1 : 0;
        }
        return new Holding(HELD.size(), bytes, coarse, landed, GlassShell.bytes());
    }

    /**
     * Whether the renderers draw a sign from a camera: while the box round all it draws ({@link SignDrawing#bounds})
     * lies within the game's render distance of it across the ground ({@link SignReach}), as the game draws a beacon's
     * beam, so a sign shows as far off as the world, and as its light under a light renderer; not within the 64
     * blocks of its anchor the game draws a block entity to unless its renderer says otherwise.
     */
    public static boolean inReach(SignBlockEntity sign, Vec3 camera) {
        return within(sign, camera, reach());
    }

    /** The game's render distance in blocks, the renderers' reach ({@link #inReach}). */
    public static int reach() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance() * SectionPos.SECTION_SIZE;
    }

    // Whether a sign's mesh is held however long it goes undrawn: still hung in the client's level within HELD_WITHIN
    // of the camera.
    private static boolean held(SignBlockEntity sign, Vec3 eye) {
        return !sign.isRemoved() && sign.getLevel() == Minecraft.getInstance().level && within(sign, eye, HELD_WITHIN);
    }

    // Whether the box round all a sign draws lies within so many blocks of a camera across the ground.
    private static boolean within(SignBlockEntity sign, Vec3 camera, double blocks) {
        AABB box = SignDrawing.bounds(sign);
        return SignReach.within(box.minX, box.minZ, box.maxX, box.maxZ, camera.x, camera.z, blocks);
    }
}
