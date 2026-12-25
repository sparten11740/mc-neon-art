package dev.neonart.sign.client;

import dev.neonart.design.rules.Design;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.rules.MeshDetail;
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
 * NeoForge those behind the camera first; and a sign showing small far off, coarser as it shows smaller
 * ({@link #toDraw}). Render thread only, which is the client's main thread.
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
    // Whether signs are drawn in the game's own pixels, as a resource pack last asked.
    private static boolean pixels;
    // How many blocks a pixel of the window spanned a block off the camera as a sign was last drawn in perspective.
    private static double span;

    /**
     * What the client's meshes hold: how many, their bytes, how many are coarse, how many of those are built plain and
     * how many flat as their signs show small ({@link TubeMesh.Detail}), how many have landed as last asked for, none
     * still building, the bytes of their glass placed for its depth under halos ({@link GlassShell}), how many
     * meshes the client has started building, and how many blocks off the camera a sign turns plain and flat coming
     * from nearer ({@link MeshDetail#from}), by the view a sign was last drawn in perspective with, 0 before.
     */
    public record Holding(int meshes, long bytes, int coarse, int plain, int flat, int landed, long glassBytes,
        long builds, double plainFrom, double flatFrom) {
    }

    private SignMeshes() {
    }

    /** Whether signs are drawn in the game's own pixels ({@link PixelPack}), as of the last sweep. */
    public static boolean inPixels() {
        return pixels;
    }

    /**
     * The mesh a sign is drawn with, or null where it carries no design or none is built yet; marked drawn. Renderers
     * draw with {@link #toDraw}, which also builds it as plainly as it shows.
     */
    @Nullable
    public static TubeMesh of(SignBlockEntity sign) {
        Design design = sign.design();
        if (design == null) {
            return null;
        }
        return HELD.computeIfAbsent(sign, any -> new HeldMesh(Util.backgroundExecutor(), pixels)).drawn(design, ticks);
    }

    /**
     * The mesh a renderer draws a sign with, as {@link #of} gives it, built as plainly as the sign shows small from the
     * camera ({@link MeshDetail}), by the nearest point of all it draws. Asked for as the level is drawn; built as it
     * was where the level is drawn other than in perspective then, as a shader pack's shadows are
     * ({@link SignView#pixelSpan}), or the sign stands in another mod's world than the client's level, a contraption's
     * or a schematic's, far from the camera or not.
     */
    @Nullable
    public static TubeMesh toDraw(SignBlockEntity sign) {
        TubeMesh mesh = of(sign);
        HeldMesh held = HELD.get(sign);
        double drawnSpan = VIEW.pixelSpan();
        if (mesh != null && held != null && !Double.isNaN(drawnSpan)
            && sign.getLevel() == Minecraft.getInstance().level) {
            span = drawnSpan;
            double blocks = Math.sqrt(sign.bounds().distanceToSqr(VIEW.eye()));
            held.seen(MeshDetail.of(MeshDetail.pixels(blocks, span), held.viewDetail()));
        }
        return mesh;
    }

    /**
     * After each client tick: once a second, the meshes dropped that no frame drew in 5 seconds and whose signs are out
     * of reach, and each held one built coarse or fine again as the budget has it; and all of them, once the resource
     * packs turn signs to pixels or back ({@link PixelPack}), built that way, each drawn as it was until then.
     */
    public static void clientTick() {
        ticks++;
        GlowPictures.clientTick();
        if (ticks % SWEEP_EVERY != 0) {
            return;
        }
        if (pixels != PixelPack.on()) {
            pixels = !pixels;
            HELD.values().forEach(held -> held.look(pixels));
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
        int[] counts = new int[TubeMesh.Detail.values().length];
        int coarse = 0;
        int landed = 0;
        for (HeldMesh held : HELD.values()) {
            bytes += held.bytes();
            counts[held.detail().ordinal()]++;
            coarse += held.coarse() ? 1 : 0;
            landed += held.landed() ? 1 : 0;
        }
        return new Holding(HELD.size(), bytes, coarse, counts[TubeMesh.Detail.PLAIN.ordinal()],
            counts[TubeMesh.Detail.FLAT.ordinal()], landed, GlassShell.bytes(), HeldMesh.builds(),
            from(TubeMesh.Detail.PLAIN), from(TubeMesh.Detail.FLAT));
    }

    // How many blocks off a sign turns to a plainer detail by the view a sign was last drawn in perspective with; 0
    // before.
    private static double from(TubeMesh.Detail detail) {
        return span == 0 ? 0 : MeshDetail.from(detail, span);
    }

    /**
     * Whether the renderers draw a sign from a camera: while the box round all it draws ({@link
     * SignBlockEntity#bounds}) lies within the game's render distance of it across the ground ({@link SignReach}), as
     * the game draws a beacon's beam, so a sign shows as far off as the world, and as its light under a light renderer;
     * not within the 64 blocks of its anchor the game draws a block entity to unless its renderer says otherwise.
     */
    public static boolean inReach(SignBlockEntity sign, Vec3 camera) {
        // A render section can still list a removed sign until the section rebuilds.
        return !sign.isRemoved() && within(sign, camera, reach());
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
        AABB box = sign.bounds();
        return SignReach.within(box.minX, box.minZ, box.maxX, box.maxZ, camera.x, camera.z, blocks);
    }
}
