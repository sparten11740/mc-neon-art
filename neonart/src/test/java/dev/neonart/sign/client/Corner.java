package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import org.joml.Vector3f;
//? if <1.21.1 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix3f;
*///?}

/** A corner written to a vertex consumer: where it lies, its light, its color as ARGB, and where on its texture. */
record Corner(float x, float y, float z, int light, int argb, float u, float v) {
    Vector3f at() {
        return new Vector3f(x, y, z);
    }

    /** A vertex consumer keeping each corner written to it, whatever its version's methods. */
    static VertexConsumer recording(List<Corner> corners) {
        //? if <1.21.1 {
        /*if (!RenderSystem.isOnRenderThread()) {
            RenderSystem.initRenderThread();
        }
        RenderSystem.setInverseViewRotationMatrix(new Matrix3f());
        *///?}
        Object[] self = new Object[1];
        self[0] = Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(), new Class<?>[] {VertexConsumer.class},
            (proxy, method, args) -> written(corners, self[0], method, args));
        return (VertexConsumer) self[0];
    }

    private static Object written(List<Corner> corners, Object self, Method method, Object[] args) {
        int last = corners.size() - 1;
        switch (method.getName()) {
            case "addVertex", "vertex" -> {
                if (args.length == 3) {
                    corners.add(new Corner(number(args[0]), number(args[1]), number(args[2]), -1, 0, 0, 0));
                } else if (args.length == 11) {
                    // A whole vertex in one call, from 1.21.1 on: its place, color, texture, overlay, light and normal.
                    corners.add(new Corner(number(args[0]), number(args[1]), number(args[2]), (Integer) args[7],
                        (Integer) args[3], number(args[4]), number(args[5])));
                }
            }
            case "setLight", "uv2" -> corners.set(last, corners.get(last).withLight((Integer) args[0]));
            case "setColor", "color" -> {
                if (args.length == 1) {
                    corners.set(last, corners.get(last).withColor((Integer) args[0]));
                }
            }
            case "setUv", "uv" -> corners.set(last, corners.get(last).withTexture(number(args[0]), number(args[1])));
            default -> {
            }
        }
        return method.getReturnType() == VertexConsumer.class ? self : null;
    }

    private static float number(Object coordinate) {
        return ((Number) coordinate).floatValue();
    }

    private Corner withLight(int light) {
        return new Corner(x, y, z, light, argb, u, v);
    }

    private Corner withColor(int argb) {
        return new Corner(x, y, z, light, argb, u, v);
    }

    private Corner withTexture(float u, float v) {
        return new Corner(x, y, z, light, argb, u, v);
    }
}
