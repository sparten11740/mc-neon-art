package dev.neonart.light.client;

import dev.neonart.NeonArt;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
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
     * A frame's batch of quads a light renderer blends over its light, each by its alpha, as the frame's pass blends a
     * glow: the corners of quads, four to a quad in order round it, each in blocks from the camera along the world's
     * axes, in a color as ARGB.
     */
    public interface Batch {
        /** Whether that many more whole quads fit in the frame: asked before a quad, which is written whole or not. */
        boolean room(int quads);

        /** The next corner of a quad. */
        void corner(float dx, float dy, float dz, int argb);

        /**
         * The batch's quads on a texture, by its id, as "namespace:path": the next quads written there are on it, each
         * blended as the batch's are, its texels' alpha times its corners'.
         */
        Textured on(String texture);
    }

    /** Quads of a batch on a texture: each corner where it lies and where on the texture, as a {@link Batch}'s. */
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

    private OverLight() {
    }

    /** Puts it back as a client starts it: no light renderer, nothing handed over or failed; for unit tests. */
    static void reset() {
        renderer = NONE;
        failed = false;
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
        return !failed && renderer.drawsOverLight();
    }

    private static void write(Batch batch, Vec3 camera) {
        if (failed) {
            return;
        }
        try {
            WRITING.forEach(feature -> feature.accept(batch, camera));
        } catch (RuntimeException | LinkageError failure) {
            failed = true;
            NeonArt.LOG.error("Drawing over the light renderer's light failed: Neon Art draws its halos within the "
                + "frame from now on", failure);
            renderer.stopDrawingOverLight();
        }
    }
}
