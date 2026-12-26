package dev.neonart.light.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.NeonArt;
import dev.neonart.client.ShaderPacks;
import dev.neonart.sign.client.GlassDepth;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.world.phys.Vec3;

/**
 * What glows of itself drawn over the light a light renderer lays on the picture: Luminel lays its colored light once
 * the level is drawn, taking what the picture shows then for the surfaces there and lighting it, so a glow drawn before
 * it would be lit as the board beneath it is. A feature hands over what it writes there ({@link #writing}), each frame
 * the renderer says it calls Neon Art's drawing ({@link #drawsOverLight}), into the batch of quads it adds over its
 * light; in any other frame the feature draws it within the frame's pass, as without a renderer. Should writing there
 * fail, everything is drawn within the frame for the rest of the session, said once in the log, and the renderer stops
 * calling the drawing. A light renderer takes this place as the client starts, where its mod is loaded
 * ({@link dev.neonart.compat.Compat}).
 */
public final class OverLight {
    /**
     * A frame's batch of quads a light renderer blends over its light, each on a texture by its alpha, as the frame's
     * pass blends a glow.
     */
    public interface Batch {
        /** Whether that many more whole quads fit in the frame: asked before a quad, which is written whole or not. */
        boolean room(int quads);

        /**
         * The batch's quads on a texture, by its id, as "namespace:path": the next quads written there are on it, each
         * blended as the batch's are, its texels' alpha times its corners'.
         */
        Textured on(String texture);

        /**
         * Draws the glass a drawing writes, its depth alone, before what is written into this batch, which so is cut
         * away behind it: at once, unless a batch keeps it till it is drawn itself.
         */
        default void glass(Consumer<VertexConsumer> drawing) {
            GlassDepth.draw(drawing);
        }
    }

    /**
     * Quads of a {@link Batch} on a texture, four corners to a quad in order round it, each in blocks from the camera
     * along the world's axes, in a color as ARGB.
     */
    @FunctionalInterface
    public interface Textured {
        /** The next corner of a quad, u and v from the texture's upper left, 0 to 1 each way. */
        void corner(float dx, float dy, float dz, float u, float v, int argb);
    }

    /** What lays light on the picture of a frame and then adds the quads it is handed over that light. */
    public interface Renderer {
        /**
         * Whether it lays light on the picture of the frame being drawn and then calls the drawing it was handed: an
         * answer for the whole frame, false once it will not call that drawing again.
         */
        boolean drawsOverLight();

        /** Has the drawing called each frame it lays light, once it has, with its batch and the frame's camera. */
        void drawingOverLight(BiConsumer<Batch, Vec3> drawing);

        /** Stops calling the drawing, from the next frame, once writing there has failed. */
        void stopDrawingOverLight();
    }

    /** The light renderer that lays no light, so everything is drawn within the frame. */
    private static final Renderer NONE = new Renderer() {
        @Override
        public boolean drawsOverLight() {
            return false;
        }

        @Override
        public void drawingOverLight(BiConsumer<Batch, Vec3> drawing) {
        }

        @Override
        public void stopDrawingOverLight() {
        }
    };

    private static final List<BiConsumer<Batch, Vec3>> WRITING = new CopyOnWriteArrayList<>();
    private static volatile Renderer renderer = NONE;
    private static volatile boolean failed;
    // Whether the loader has said once that a level is drawn, as Neon Art draws there itself.
    private static volatile boolean toldLevelDrawn;

    private OverLight() {
    }

    /** Puts it back as a client starts it: no light renderer, nothing handed over or failed; for unit tests. */
    static void reset() {
        renderer = NONE;
        failed = false;
        toldLevelDrawn = false;
        WRITING.clear();
    }

    /** Has a light renderer draw what is handed over over the light it lays from now on, in place of none. */
    public static void drawThrough(Renderer lights) {
        renderer = lights;
        lights.drawingOverLight(OverLight::write);
    }

    /** Hands over what a feature writes over the light each frame, in the order handed over, from the camera. */
    public static void writing(BiConsumer<Batch, Vec3> feature) {
        WRITING.add(feature);
    }

    /** Whether what is handed over is written over the light this frame, so the features leave it out of its pass. */
    public static boolean drawsOverLight() {
        return !failed && renderer.drawsOverLight() || drawnByItself();
    }

    /**
     * Whether Neon Art draws it itself this frame, after a shader pack: a pack draws what is in the frame's pass with
     * programs of its own, which may cut a glow off or paint it white, and shakes its picture. Drawn once a light
     * renderer laying light on the pack's picture has, or else once the level is drawn; not before the loader has said
     * once that it is ({@link #levelDrawn}): where its hook for that is missing, everything is drawn in the frame's
     * pass.
     */
    public static boolean drawnByItself() {
        return !failed && ShaderPacks.inUse() && (toldLevelDrawn || renderer.drawsOverLight());
    }

    /** The level is drawn: whether what is handed over is to be drawn now ({@link #draw}), by Neon Art itself. */
    public static boolean levelDrawn() {
        boolean draws = drawnByItself() && !renderer.drawsOverLight();
        toldLevelDrawn = true;
        return draws;
    }

    /** Has what is handed over written into a batch of Neon Art's own and drawn, both as when writing fails. */
    public static void draw(Batch batch, Vec3 camera, Runnable drawing) {
        write(batch, camera);
        if (!failed) {
            guarded(drawing);
        }
    }

    private static void write(Batch batch, Vec3 camera) {
        if (!failed) {
            guarded(() -> WRITING.forEach(feature -> feature.accept(batch, camera)));
        }
    }

    private static void guarded(Runnable drawing) {
        try {
            drawing.run();
        } catch (RuntimeException | LinkageError failure) {
            failed = true;
            NeonArt.LOG.error("Drawing once the level is drawn failed: Neon Art draws its halos within the "
                + "frame from now on", failure);
            renderer.stopDrawingOverLight();
        }
    }
}
