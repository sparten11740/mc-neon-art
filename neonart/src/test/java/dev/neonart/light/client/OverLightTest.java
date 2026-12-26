package dev.neonart.light.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.client.ShaderPacks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * What is handed over is written over a light renderer's light each frame it lays one, from its camera; once that
 * fails, never again, the renderer told to stop, and the features draw it within the frame's pass from then on.
 */
class OverLightTest {
    /** A light renderer laying light each frame until told to stop, whose frames the test draws. */
    private static final class Laying implements OverLight.Renderer {
        BiConsumer<OverLight.Batch, Vec3> drawing;
        boolean stopped;

        @Override
        public boolean drawsOverLight() {
            return !stopped;
        }

        @Override
        public void drawingOverLight(BiConsumer<OverLight.Batch, Vec3> handed) {
            drawing = handed;
        }

        @Override
        public void stopDrawingOverLight() {
            stopped = true;
        }

        void frame(Vec3 camera) {
            drawing.accept(NO_ROOM, camera);
        }
    }

    private static final OverLight.Batch NO_ROOM = new OverLight.Batch() {
        @Override
        public boolean room(int quads) {
            return false;
        }

        @Override
        public OverLight.Textured on(String texture) {
            return (dx, dy, dz, u, v, argb) -> { };
        }
    };

    @AfterEach
    void putBack() {
        OverLight.reset();
        ShaderPacks.askedOf(() -> false);
    }

    @Test
    void whatIsHandedOverIsWrittenEachFrameTheRendererLaysLight() {
        assertFalse(OverLight.drawsOverLight(), "no light renderer, everything in the frame's pass");
        List<Vec3> written = new ArrayList<>();
        OverLight.writing((batch, camera) -> written.add(camera));
        Laying laying = new Laying();
        OverLight.drawThrough(laying);
        assertTrue(OverLight.drawsOverLight());
        laying.frame(new Vec3(1, 2, 3));
        assertEquals(List.of(new Vec3(1, 2, 3)), written, "written from the frame's camera");
    }

    @Test
    void aFailureDrawsEverythingInTheFramesPassFromThenOn() {
        List<Vec3> written = new ArrayList<>();
        OverLight.writing((batch, camera) -> {
            throw new IllegalStateException("planted");
        });
        OverLight.writing((batch, camera) -> written.add(camera));
        Laying laying = new Laying();
        OverLight.drawThrough(laying);
        laying.frame(Vec3.ZERO);
        assertFalse(OverLight.drawsOverLight(), "drawn within the frame's pass from now on");
        assertTrue(laying.stopped, "the renderer told to stop calling the drawing");
        laying.stopped = false;
        laying.frame(Vec3.ZERO);
        assertFalse(OverLight.drawsOverLight(), "for good, whatever the renderer says");
        assertEquals(List.of(), written, "nothing written once it has failed");
    }

    @Test
    void underAShaderPackItIsDrawnOnceTheLevelIs() {
        List<Vec3> written = new ArrayList<>();
        List<String> drawn = new ArrayList<>();
        OverLight.writing((batch, camera) -> written.add(camera));
        ShaderPacks.askedOf(() -> true);
        assertFalse(OverLight.drawsOverLight(), "in the frame's pass until the loader has said a level is drawn");
        assertFalse(OverLight.levelDrawn(), "the first frame has drawn it in its pass");
        assertTrue(OverLight.drawnByItself());
        assertTrue(OverLight.levelDrawn());
        OverLight.draw(NO_ROOM, new Vec3(1, 2, 3), () -> drawn.add("drawn"));
        assertEquals(List.of(new Vec3(1, 2, 3)), written);
        assertEquals(List.of("drawn"), drawn);
        ShaderPacks.askedOf(() -> false);
        assertFalse(OverLight.levelDrawn(), "no pack");
        assertFalse(OverLight.drawsOverLight(), "no pack, in the frame's pass");
    }

    @Test
    void underAShaderPackItIsDrawnOnceARendererHasLaidItsLight() {
        ShaderPacks.askedOf(() -> true);
        Laying laying = new Laying();
        OverLight.drawThrough(laying);
        assertTrue(OverLight.drawnByItself(), "the renderer says when, whatever the loader has said");
        assertFalse(OverLight.levelDrawn(), "not once the level is drawn, which may be before the light is laid");
        assertFalse(OverLight.levelDrawn());
        laying.stopped = true;
        assertTrue(OverLight.levelDrawn(), "once the level is drawn again, where the renderer no longer draws");
        ShaderPacks.askedOf(() -> false);
        laying.stopped = false;
        assertTrue(OverLight.drawsOverLight());
        assertFalse(OverLight.drawnByItself(), "no pack: into the renderer's batch");
    }

    @Test
    void aDrawingThatFailsUnderAShaderPackGoesBackToTheFramesPass() {
        ShaderPacks.askedOf(() -> true);
        OverLight.levelDrawn();
        OverLight.draw(NO_ROOM, Vec3.ZERO, () -> {
            throw new IllegalStateException("planted");
        });
        assertFalse(OverLight.drawsOverLight(), "drawn within the frame's pass from now on");
    }
}
