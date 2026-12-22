package dev.neonart.light.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.design.rules.Effect;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.SignLights;
import dev.neonart.light.SignLights.Placed;
import dev.neonart.light.rules.HaloRegions;
import dev.neonart.light.rules.HaloShares;
import dev.neonart.light.rules.LightFit.Segment;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.client.GlassDepth;
import dev.neonart.sign.client.GlassShell;
import dev.neonart.sign.client.GlowPictures;
import dev.neonart.sign.client.SignDrawing;
import dev.neonart.sign.client.SignMeshes;
import dev.neonart.tube.rules.HaloPictures;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A casting sign's halo, its glow, blended over the light it casts rather than drawn in the frame's pass, as strongly
 * as its light does not show: each cell of it at {@link HaloShares#strength} of how much the light it stands in for
 * shows ({@link HaloShares}), whole where it stands in for none, so as a light fades in its halo fades, to {@link
 * HaloShares#KEEP}, and a light left out, past the light renderer's cap or waiting, keeps its halo whole. Every group's
 * glow is drawn on its picture's texture ({@link HaloPictures}, {@link GlowPictures}), a quad for each rectangle of it
 * standing in for one light ({@link HaloRegions}), or one for the whole picture where its lights all stand at one
 * strength; a chasing or writing tube's on its step's picture. Quads at no strength are skipped. Only the signs drawn
 * this frame with their glow left out are written, the nearest first, each whole or not at all, as the batch holds only
 * so many quads a frame: first each halo as it would give way whole, then, in the room left, the part each keeps
 * ({@link HaloRoom}), a sign without room for that giving its halo way whole; a sign that finds no room for even the
 * first draws its glow in the pass from the next frame, one frame without it, and goes back over the light once there
 * is room again, no sooner than {@link Crowding} lets it. Each quad is faded too by how bright its tube is in the
 * frame, as its renderer drew it.
 */
public final class SignHalos {
    /** Each mesh's quads' lights and its pictures cut by them, for the two fits they were worked out for. */
    private record Shares(List<Segment> lights, List<Segment> finest, int[] lightOf, HaloRegions.Cut cut) {
    }

    /**
     * What the last frame wrote over the light: the signs drawn with their glow left out, the cells of the glow their
     * halos hold whole, the cells written, as cells or in pictures, those of them written at {@link HaloShares#KEEP}
     * as their light shows whole, the signs whose halos found no room, those over the light whose halos gave way
     * whole, finding no room to keep part of them ({@link HaloRoom}), and the quads written on a step's picture, of
     * chasing or writing tubes, on each side; and where the signs giving way whole stand, west to east, then down to
     * up, then north to south.
     */
    public record Frame(int drawn, int whole, int written, int kept, int crowded, int unkept, int stepped,
        List<BlockPos> unkeptAt) {
    }

    // Places west to east, then down to up, then north to south.
    private static final Comparator<BlockPos> WEST_TO_EAST = Comparator.comparingInt((BlockPos at) -> at.getX())
        .thenComparingInt(at -> at.getY()).thenComparingInt(at -> at.getZ());
    // How near KEEP a halo's strength counts as kept, past a float's rounding of 1 - (1 - KEEP).
    private static final float KEPT_WITHIN = 1e-4F;
    // The places along a chasing tube its brightness on the whole is taken at.
    private static final int ALONG_SAMPLES = 16;
    private static final Map<TubeMesh, Shares> SHARES = new WeakHashMap<>();
    // The signs drawn this frame while their halos are drawn over the light, and how bright their tubes are.
    private static final Map<SignBlockEntity, Brightness> DRAWN = new WeakHashMap<>();
    // Which signs' halos find room, frame by frame, and which of those keep part of their halo too.
    private static final HaloRoom<SignBlockEntity> ROOM = new HaloRoom<>();
    private static volatile Frame last = new Frame(0, 0, 0, 0, 0, 0, 0, List.of());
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
        return ROOM.leftOut(sign);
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
        Map<SignBlockEntity, Ways> ways = new IdentityHashMap<>();
        List<HaloRoom.Drawn<SignBlockEntity>> drawn = new ArrayList<>();
        for (SignBlockEntity sign : nearestFirst) {
            Ways both = ways(sign, lit.get(sign));
            ways.put(sign, both);
            int owed = quads(both == null ? null : both.givingWay());
            int keeping = quads(both == null ? null : both.keeping());
            drawn.add(new HaloRoom.Drawn<>(sign, owed, Math.max(0, keeping - owed)));
        }
        List<SignBlockEntity> leftOut = nearestFirst.stream().filter(ROOM::leftOut).toList();
        HaloRoom.Planned<SignBlockEntity> plan = ROOM.next(drawn, batch::room);
        Map<SignBlockEntity, Strengths> halos = new IdentityHashMap<>();
        ways.forEach((sign, both) -> halos.put(sign, both == null ? null
            : plan.keeping().contains(sign) ? both.keeping() : both.givingWay()));
        List<SignBlockEntity> haloed = plan.over().stream().filter(sign -> halos.get(sign) != null).toList();
        if (!haloed.isEmpty()) {
            GlassShell.nextFrame();
            GlassDepth.draw(to -> haloed.forEach(sign -> glassDepth(to, sign, ways.get(sign), camera)));
        }
        Set<SignBlockEntity> written = Collections.newSetFromMap(new IdentityHashMap<>());
        plan.over().forEach(sign -> written.add(write(sign, halos.get(sign), batch, camera)));
        last = frame(leftOut, halos, written, plan.crowded(), plan.unkept());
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
        Set<SignBlockEntity> written, int crowded, Set<SignBlockEntity> unkept) {
        int whole = 0;
        int cells = 0;
        int kept = 0;
        int stepped = 0;
        for (SignBlockEntity sign : leftOut) {
            Strengths strengths = halos.get(sign);
            whole += strengths == null ? 0 : whole(strengths);
            cells += written.contains(sign) ? cells(strengths) : 0;
            kept += written.contains(sign) ? kept(strengths) : 0;
            stepped += written.contains(sign) ? stepped(strengths) : 0;
        }
        List<BlockPos> unkeptAt = unkept.stream().map(SignBlockEntity::getBlockPos).sorted(WEST_TO_EAST).toList();
        return new Frame(leftOut.size(), whole, cells, kept, crowded, unkept.size(), stepped, unkeptAt);
    }

    // The quads of a sign's halo written on a step's tile this frame, on each side it is drawn: not those of a picture
    // drawn whole while there is no room for its steps.
    private static int stepped(@Nullable Strengths strengths) {
        if (strengths == null) {
            return 0;
        }
        int quads = 0;
        for (int p = 0; p < strengths.pictures().size(); p++) {
            boolean onStep = strengths.halo().steps(p) > 0 && strengths.shows(p)
                && GlowPictures.onSteps(strengths.halo(), p);
            quads += onStep ? strengths.drawn(p).size() : 0;
        }
        return quads * strengths.sides();
    }

    // A sign's halo quads at any strength this frame on a picture drawn, on each side it is drawn: the room it takes
    // in a batch.
    private static int quads(@Nullable Strengths strengths) {
        if (strengths == null) {
            return 0;
        }
        int quads = 0;
        for (int quad = 0; quad < strengths.glow().count(); quad++) {
            quads += strengths.of(quad) > 0 ? 1 : 0;
        }
        for (int p = 0; p < strengths.pictures().size(); p++) {
            quads += strengths.shows(p) ? strengths.drawn(p).size() : 0;
        }
        return quads * strengths.sides();
    }

    // The cells of a sign's glow its halo draws at any strength this frame, as cells or in its pictures shown, on each
    // side it is drawn: every cell but those of a light shown whole whose halo gives way, as a sign's without room to
    // keep does, and those of a picture drawn on nothing this frame, as a writing tube's in its dark is.
    private static int cells(@Nullable Strengths strengths) {
        if (strengths == null) {
            return 0;
        }
        boolean[] shown = strengths.shown();
        int cells = 0;
        for (int quad = 0; quad < strengths.glow().count(); quad++) {
            cells += shown[quad] && strengths.light(strengths.lightOf()[quad]) > 0 ? 1 : 0;
        }
        return cells * strengths.sides();
    }

    // The cells of a sign's glow its halo draws at KEEP this frame, on each side it is drawn: those standing in for a
    // light shown whole, by their strength, so glow drawn at KEEP where it should be whole counts too, in a picture
    // only where it is shown.
    private static int kept(@Nullable Strengths strengths) {
        if (strengths == null) {
            return 0;
        }
        boolean[] shown = strengths.shown();
        int cells = 0;
        for (int quad = 0; quad < strengths.glow().count(); quad++) {
            float strength = strengths.light(strengths.lightOf()[quad]);
            cells += shown[quad] && Math.abs(strength - HaloShares.KEEP) < KEPT_WITHIN ? 1 : 0;
        }
        return cells * strengths.sides();
    }

    // The cells of a sign's glow its halo holds whole, every light left out, on each side it is drawn.
    private static int whole(Strengths strengths) {
        return strengths.glow().count() * strengths.sides();
    }

    // Draws a sign's glass's depth, from the camera, before its halo is written, so the halo is cut away behind it
    // (GlassDepth): the glass of the mesh its halo is of, placed once (GlassShell); none in a frame that has placed
    // as much as it may, its halo over its glass for that frame.
    private static void glassDepth(VertexConsumer to, SignBlockEntity sign, Ways ways, Vec3 camera) {
        GlassShell shell = GlassShell.of(ways.mesh(), ways.held());
        if (shell != null) {
            Vector3f anchor = fromCamera(sign, camera).getTranslation(new Vector3f());
            shell.draw(to, anchor.x, anchor.y, anchor.z);
        }
    }

    // The pose of a sign's anchor block from the camera.
    private static Matrix4f fromCamera(SignBlockEntity sign, Vec3 camera) {
        BlockPos anchor = sign.getBlockPos();
        return new Matrix4f().translation((float) (anchor.getX() - camera.x), (float) (anchor.getY() - camera.y),
            (float) (anchor.getZ() - camera.z));
    }

    // Writes a sign's halo at its strengths, which the batch has room for; the sign.
    private static SignBlockEntity write(SignBlockEntity sign, @Nullable Strengths strengths, OverLight.Batch batch,
        Vec3 camera) {
        if (strengths == null) {
            return sign;
        }
        SignDrawing.Held held = SignDrawing.Held.of(sign);
        List<Matrix4f> frames = SignDrawing.frames(fromCamera(sign, camera), held);
        for (int side = 0; side < frames.size(); side++) {
            if (!held.glowsIn(side)) {
                continue;
            }
            Matrix4f frame = frames.get(side);
            SignDrawing.drawFaded(batch, frame, strengths.glow(), strengths, strengths.lit());
            for (int p = 0; p < strengths.pictures().size(); p++) {
                writePicture(strengths, p, batch, frame);
            }
        }
        return sign;
    }

    // Writes a sign's picture's rectangles drawn this frame, placed by a frame, each as strong as its light's halo, on
    // the picture's texture as bright as its tubes, or on its step's tile, as bright as its tube at that step, where
    // it is drawn in steps, or whole while there is no room for its steps yet (unstepped); none where it is drawn on
    // none.
    private static void writePicture(Strengths strengths, int p, OverLight.Batch batch, Matrix4f frame) {
        List<HaloRegions.Region> drawn = strengths.drawn(p);
        GlowPictures.Tile tile = drawn.isEmpty() ? null : strengths.onto(p);
        if (tile == null) {
            return;
        }
        TubeMesh.Picture picture = strengths.pictures().get(p);
        Brightness lit = strengths.lit();
        HaloPictures halo = strengths.halo();
        boolean stepped = halo.steps(p) > 0;
        float bright = lit.steady() || stepped && GlowPictures.onSteps(halo, p) ? 1
            : stepped ? unstepped(lit, picture.tube(), halo.effect(p)) : lit.of(picture.tube(), 0);
        for (HaloRegions.Region region : drawn) {
            SignDrawing.drawRegionFaded(batch, frame, picture, tile, region, strengths.light(region.light()) * bright);
        }
    }

    // How bright a picture drawn in steps is drawn whole while there is no room for its steps yet: write-on's once its
    // tube is written, never ahead of its front; chase's, as bright as its tube is on the whole.
    private static float unstepped(Brightness lit, int tube, Effect effect) {
        if (effect == Effect.WRITE_ON) {
            return lit.of(tube, 1);
        }
        float sum = 0;
        for (int at = 0; at < ALONG_SAMPLES; at++) {
            sum += lit.of(tube, (at + 0.5F) / ALONG_SAMPLES);
        }
        return sum / ALONG_SAMPLES;
    }

    /**
     * A sign's glow as cells, the light each stands in for and whether a picture draws it, its pictures and their
     * rectangles, the strength each light's halo is drawn at this frame, how bright its tubes are, and on how many
     * sides it is drawn: two for a free sign.
     */
    private record Strengths(TubeMesh.Quads glow, int[] lightOf, int[] pictureOf, HaloPictures halo,
        List<List<HaloRegions.Region>> regions, float[] strength, Brightness lit, int sides)
        implements SignDrawing.Strength {
        // The same glow at other strengths.
        Strengths at(float[] others) {
            return new Strengths(glow, lightOf, pictureOf, halo, regions, others, lit, sides);
        }

        // Every group's picture.
        List<TubeMesh.Picture> pictures() {
            return halo.pictures();
        }

        // Where a picture is drawn this frame: on its texture whole, or on its tube's step's tile, made as it is first
        // asked for, whole while there is no room for it yet; none where it is drawn on none.
        @Nullable
        GlowPictures.Tile onto(int p) {
            OptionalInt step = stepOf(p);
            if (step.isEmpty()) {
                return null;
            }
            return step.getAsInt() < 0 ? new GlowPictures.Tile(GlowPictures.texture(pictures().get(p)),
                GlowPictures.Area.WHOLE) : GlowPictures.step(halo, p, step.getAsInt());
        }

        // Whether a picture is drawn this frame, as far as is known without making a texture, as the room is planned
        // before any is written.
        boolean shows(int p) {
            OptionalInt step = stepOf(p);
            return step.isPresent() && (step.getAsInt() < 0 || GlowPictures.drawsStep(halo, p, step.getAsInt()));
        }

        // Whether each quad of the glow is drawn this frame where a picture draws it: whether that picture shows.
        boolean[] shown() {
            boolean[] shows = new boolean[pictures().size()];
            for (int p = 0; p < shows.length; p++) {
                shows[p] = shows(p);
            }
            boolean[] shown = new boolean[glow.count()];
            for (int quad = 0; quad < shown.length; quad++) {
                shown[quad] = pictureOf[quad] < 0 || shows[pictureOf[quad]];
            }
            return shown;
        }

        // The step a picture is drawn at this frame, -1 for whole, none for none ({@link HaloPictures#drawnAt}).
        private OptionalInt stepOf(int p) {
            return halo.drawnAt(p, halo.steps(p) > 0 ? lit.step(pictures().get(p).tube()) : -1);
        }

        // The strength a cell is drawn at as a cell: none where a picture draws it.
        @Override
        public float of(int quad) {
            return pictureOf[quad] >= 0 ? 0 : light(lightOf[quad]);
        }

        // The strength the halo standing in for a light is drawn at: whole for none.
        float light(int light) {
            return HaloRegions.strength(light, strength);
        }

        // The rectangles of a picture drawn this frame, at any strength, or the whole picture as one.
        List<HaloRegions.Region> drawn(int p) {
            TubeMesh.Picture picture = pictures().get(p);
            return HaloRegions.drawn(regions.get(p), strength, picture.across(), picture.up());
        }
    }

    /**
     * A sign's halo this frame two ways, keeping part of it where its lights show whole and giving it way whole, of the
     * mesh and the way of holding it its strengths were worked out for, so its glass's depth is drawn of the same.
     */
    private record Ways(TubeMesh mesh, SignDrawing.Held held, Strengths keeping, Strengths givingWay) {
    }

    // A sign's glow and its quads' strengths this frame, both ways; null where it has no mesh, casts no light or has
    // nothing to glow on.
    @Nullable
    private static Ways ways(SignBlockEntity sign, Brightness lit) {
        TubeMesh mesh = SignMeshes.of(sign);
        List<Placed> lights = SignLights.castBy(sign);
        SignDrawing.Held held = SignDrawing.Held.of(sign);
        if (mesh == null || lights.isEmpty() || !held.glows()) {
            return null;
        }
        float[] keeping = new float[lights.size()];
        float[] givingWay = new float[lights.size()];
        for (int i = 0; i < keeping.length; i++) {
            float shown = SignLights.shown(sign, lights.get(i));
            keeping[i] = HaloShares.strength(shown);
            givingWay[i] = HaloShares.givenWay(shown);
        }
        Shares shares = sharesOf(mesh, SignLights.fittedBy(sign), SignLights.finestBy(sign));
        Strengths kept = new Strengths(mesh.layer(Layer.GLOW), shares.lightOf(), shares.cut().pictureOf(),
            mesh.halo(), shares.cut().regions(), keeping, lit, held.glowsIn(1) ? 2 : 1);
        return new Ways(mesh, held, kept, kept.at(givingWay));
    }

    // A mesh's quads' lights and its pictures cut by them, worked out once for the lights a sign casts and its finest.
    private static Shares sharesOf(TubeMesh mesh, List<Segment> lights, List<Segment> finest) {
        Shares shares = SHARES.get(mesh);
        if (shares == null || shares.lights() != lights || shares.finest() != finest) {
            TubeMesh.Quads glow = mesh.layer(Layer.GLOW);
            int[] lightOf = HaloShares.of(glow, lights, finest, mesh.animations());
            shares = new Shares(lights, finest, lightOf, HaloRegions.of(glow, lightOf, mesh.halo().pictures()));
            SHARES.put(mesh, shares);
        }
        return shares;
    }
}
