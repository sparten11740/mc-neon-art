package dev.neonart.sign.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.client.Vertices;
import dev.neonart.light.client.OverLight;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
//? if >=26.2 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
*///?} else
import com.mojang.blaze3d.vertex.Tesselator;
//? if >=26.4
/*import net.minecraft.client.renderer.RenderPassLayouts;*/
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else
import net.minecraft.client.renderer.RenderType;
//? if >=1.21.1 && <26.2
import com.mojang.blaze3d.vertex.MeshData;

/**
 * Draws what {@link OverLight} hands over after a shader pack, its picture finished: within the frame a
 * pack draws it with programs of its own, which may cut a glow off or paint it white. Drawn blended, unlit, writing no
 * depth and keeping every texel however faint: up to 1.21.1 as the glow is without a pack, from 1.21.11 as the game
 * draws beacon beams. Render thread only.
 */
public final class AfterPack {
    /** A corner of a quad, from the camera, on its texture and in its color. */
    private record Corner(float x, float y, float z, float u, float v, int argb) {
    }

    /** What is handed over in a frame, kept till all of it is: the glass's depth, then the quads on each texture. */
    private static final class Kept implements OverLight.Batch {
        private final Map<String, List<Corner>> quads = new LinkedHashMap<>();
        private final Map<RenderType, Consumer<VertexConsumer>> drawings = new LinkedHashMap<>();

        @Override
        public boolean room(int more) {
            return true;
        }

        @Override
        public void glass(Consumer<VertexConsumer> drawing) {
            drawings.put(GlassDepth.type(), drawing);
        }

        @Override
        public OverLight.Textured on(String texture) {
            List<Corner> corners = quads.computeIfAbsent(texture, none -> new ArrayList<>());
            return (x, y, z, u, v, argb) -> corners.add(new Corner(x, y, z, u, v, argb));
        }

        private void draw() {
            quads.forEach((texture, corners) -> drawings.put(type(texture), to -> write(to, corners)));
            AfterPack.draw(drawings);
        }
    }

    private static final Vector3fc UP = new Vector3f(0, 1, 0);
    //? if >=26.2
    /*private static StagedVertexBuffer buffer;*/

    private AfterPack() {
    }

    /** Draws it, the level seen by a view from a place. */
    public static void draw(Matrix4fc view, Vec3 camera) {
        Kept kept = new Kept();
        OverLight.draw(kept, camera, () -> seenBy(view, kept::draw));
    }

    // Runs a drawing with the level's view on the game's model-view stack, which it has left by then.
    private static void seenBy(Matrix4fc view, Runnable drawing) {
        var modelView = RenderSystem.getModelViewStack();
        //? if >=1.21.1 {
        modelView.pushMatrix().set(view);
        //?} else {
        /*modelView.pushPose();
        modelView.last().pose().set(view);
        *///?}
        //? if <1.21.11
        RenderSystem.applyModelViewMatrix();
        try {
            drawing.run();
        } finally {
            //? if >=1.21.1 {
            modelView.popMatrix();
            //?} else
            /*modelView.popPose();*/
            //? if <1.21.11
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static RenderType type(String texture) {
        //? if >=1.21.11 {
        /*return RenderTypes.beaconBeam(ResourceLocation.parse(texture), true);
        *///?} else if >=1.21.1 {
        return GlowRenderType.on(ResourceLocation.parse(texture));
        //?} else
        /*return GlowRenderType.on(new ResourceLocation(texture));*/
    }

    //? if >=26.2 {
    /*private static void draw(Map<RenderType, Consumer<VertexConsumer>> drawings) {
        if (buffer == null) {
            buffer = new StagedVertexBuffer(() -> "Neon Art glow", 1 << 14);
        }
        try {
            Map<RenderType, StagedVertexBuffer.Draw> draws = new LinkedHashMap<>();
            for (RenderType type : drawings.keySet()) {
                StagedVertexBuffer.Draw drawn = buffer.appendDraw(type.format(), type.primitiveTopology());
                drawings.get(type).accept(buffer.getVertexBuilder(drawn));
                draws.put(type, drawn);
            }
            buffer.upload();
            draws.forEach((type, drawn) -> draw(type.prepare(), buffer.getExecuteInfo(drawn)));
        } finally {
            buffer.endFrame();
        }
    }

    private static void draw(PreparedRenderType type, StagedVertexBuffer.ExecuteInfo vertices) {
        if (vertices == null) {
            return;
        }
        //? if <26.3 {
        type.drawFromBuffer(vertices);
        //?} else {
        /^RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Neon Art glow",
            //? if >=26.4
            RenderPassLayouts.COLOR_DEPTH,
            target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            type.drawFromBuffer(vertices, pass);
        }
        ^///?}
    }
    *///?} else {
    private static void draw(Map<RenderType, Consumer<VertexConsumer>> drawings) {
        // Iris leaves the writing of depth off after a pack's last pass, and a render type writing it takes it as on.
        //? if <1.21.11
        RenderSystem.depthMask(true);
        for (RenderType type : drawings.keySet()) {
            //? if >=1.21.1 {
            var builder = Tesselator.getInstance().begin(type.mode(), type.format());
            drawings.get(type).accept(builder);
            MeshData mesh = builder.build();
            if (mesh != null) {
                type.draw(mesh);
            }
            //?} else {
            /*var builder = Tesselator.getInstance().getBuilder();
            builder.begin(type.mode(), type.format());
            try {
                drawings.get(type).accept(builder);
            } finally {
                type.end(builder, RenderSystem.getVertexSorting());
            }
            *///?}
        }
    }
    //?}

    // Each quad; from 1.21.11 wound the other way too, as the beam's render type leaves out those turned away.
    private static void write(VertexConsumer to, List<Corner> corners) {
        //? if >=1.21.11 {
        /*int turns = 8;
        *///?} else
        int turns = 4;
        for (int quad = 0; quad + 4 <= corners.size(); quad += 4) {
            for (int turn = 0; turn < turns; turn++) {
                Corner at = corners.get(quad + (turn < 4 ? turn : 7 - turn));
                Vertices.entity(to, at.x(), at.y(), at.z(), at.argb(), at.u(), at.v(), LightTexture.FULL_BRIGHT, UP);
            }
        }
    }
}
