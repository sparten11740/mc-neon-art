package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignGlass;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The glass round a sign inside glass (docs/backlog/15-mounts.md), drawn each frame as the glass blocks it took the
 * place of draw: each cell a cube of its own glass's texture, translucent. A face is left out toward another cell of
 * the same glass, toward the same glass beside the sign, toward a solid face, and where it turns from the camera, so a
 * run of cells reads as the window it stands in, one pane thick from either side. Between two cells of different
 * glass, one face is drawn. Each version's renderer finds the glass's texture and draws the faces in its render type.
 */
public final class SignGlassDrawing {
    /**
     * A face to draw: its cell's place from the anchor, in blocks, the way it faces, where its texture lies on the
     * block atlas and the light it is lit by, packed as the game packs it.
     */
    public record Face(int x, int y, int z, Direction toward, float u0, float v0, float u1, float v1, int light) {
    }

    /** Where a glass block's texture lies on the block atlas, as u0, v0, u1 and v1. */
    @FunctionalInterface
    public interface Sprites {
        float[] uv(BlockState glass);
    }

    private SignGlassDrawing() {
    }

    /** The faces to draw round a sign inside glass, seen from the camera given, in world space; none for another. */
    public static List<Face> faces(SignBlockEntity sign, Vec3 camera, Sprites sprites) {
        Level level = sign.getLevel();
        Design design = sign.design();
        if (level == null || design == null || sign.mount() != Mount.GLASS) {
            return List.of();
        }
        BlockPos anchor = sign.getBlockPos();
        Lie lie = SignBlock.lieOf(sign.getBlockState());
        List<Cell> cells = SignCells.cells(design.width(), design.height());
        Map<BlockPos, BlockState> glass = new HashMap<>();
        for (int i = 0; i < cells.size(); i++) {
            glass.put(SignBlock.cellPos(anchor, lie, cells.get(i)), SignGlass.of(sign.glass(), i));
        }
        return glass.entrySet().stream()
            .flatMap(cell -> facesOf(level, anchor, cell.getKey(), glass, camera, sprites).stream()).toList();
    }

    // The faces of one cell to draw, seen from the camera.
    private static List<Face> facesOf(Level level, BlockPos anchor, BlockPos at, Map<BlockPos, BlockState> glass,
        Vec3 camera, Sprites sprites) {
        BlockState own = glass.get(at);
        float[] uv = sprites.uv(own);
        return Arrays.stream(Direction.values()).filter(toward -> shown(level, at, toward, glass, camera))
            .map(toward -> new Face(at.getX() - anchor.getX(), at.getY() - anchor.getY(), at.getZ() - anchor.getZ(),
                toward, uv[0], uv[1], uv[2], uv[3], SignDrawing.lightAt(level, at.relative(toward)))).toList();
    }

    // Whether a cell's face the way given is drawn: toward another cell, only where their glass differs, from one side;
    // toward the world, not where the same glass or a solid face stands there; and only where it faces the camera.
    private static boolean shown(Level level, BlockPos at, Direction toward, Map<BlockPos, BlockState> glass,
        Vec3 camera) {
        BlockPos next = at.relative(toward);
        BlockState own = glass.get(at);
        BlockState beside = glass.get(next);
        if (beside != null) {
            return beside.getBlock() != own.getBlock() && toward.getAxisDirection() == Direction.AxisDirection.POSITIVE
                && facing(at, toward, camera);
        }
        BlockState there = level.getBlockState(next);
        boolean hidden = there.getBlock() == own.getBlock() || there.isFaceSturdy(level, next, toward.getOpposite());
        return !hidden && facing(at, toward, camera);
    }

    // Whether a cell's face the way given turns toward the camera.
    private static boolean facing(BlockPos at, Direction toward, Vec3 camera) {
        Vec3 middle = Vec3.atCenterOf(at);
        double out = (camera.x - middle.x) * toward.getStepX() + (camera.y - middle.y) * toward.getStepY()
            + (camera.z - middle.z) * toward.getStepZ();
        return out > 0.5;
    }

    /** Draws faces into a consumer of the block atlas, each placed by a pose at the anchor, untinted. */
    public static void draw(VertexConsumer to, Matrix4f pose, List<Face> faces) {
        Vector3f corner = new Vector3f();
        for (Face face : faces) {
            int[] axes = axes(face.toward());
            float cx = face.x() + 0.5F + face.toward().getStepX() * 0.5F;
            float cy = face.y() + 0.5F + face.toward().getStepY() * 0.5F;
            float cz = face.z() + 0.5F + face.toward().getStepZ() * 0.5F;
            for (int i = 0; i < 4; i++) {
                float su = i == 1 || i == 2 ? 0.5F : -0.5F;
                float sv = i >= 2 ? 0.5F : -0.5F;
                pose.transformPosition(cx + su * axes[0] + sv * axes[3], cy + su * axes[1] + sv * axes[4],
                    cz + su * axes[2] + sv * axes[5], corner);
                to.addVertex(corner.x(), corner.y(), corner.z()).setColor(-1)
                    .setUv(su < 0 ? face.u0() : face.u1(), sv < 0 ? face.v1() : face.v0())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(face.light())
                    .setNormal(face.toward().getStepX(), face.toward().getStepY(), face.toward().getStepZ());
            }
        }
    }

    // The way across a face and the way up it, as ux, uy, uz, vx, vy, vz, across times up its outward way, so its
    // corners taken lower left, lower right, upper right, upper left run counterclockwise seen from outside.
    private static int[] axes(Direction toward) {
        return switch (toward) {
            case SOUTH -> new int[] {1, 0, 0, 0, 1, 0};
            case NORTH -> new int[] {-1, 0, 0, 0, 1, 0};
            case EAST -> new int[] {0, 0, -1, 0, 1, 0};
            case WEST -> new int[] {0, 0, 1, 0, 1, 0};
            case UP -> new int[] {1, 0, 0, 0, 0, -1};
            case DOWN -> new int[] {1, 0, 0, 0, 0, 1};
        };
    }
}
