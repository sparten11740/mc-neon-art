package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.client.BlockOutline;
//? if <1.21.11
import dev.neonart.client.Vertices;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.Lie;
import dev.neonart.sign.Mounting;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignDesigns;
import dev.neonart.sign.SignItem;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.sign.rules.SignOutline;
import dev.neonart.sign.rules.SignOutline.Line;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the sign in the player's hand would go, shown in the world as its outline ({@link SignOutline}) while they
 * aim at a block's face in reach (docs/backlog/15-mounts.md, Preview): placed and held as a click there would place
 * it ({@link Mounting#clicked}, {@link SignPlacing}), the cells that would not fit dashed. Each version's renderer hook
 * asks for it as the frame draws its lines and writes it through a {@link LineWriter}.
 */
public final class SignPreview {
    // The outline last drawn, kept while the design, mount and refusing cells stay the same. Render thread only.
    @Nullable
    private static Outlined lastOutlined;
    // The frames that have drawn a preview since the client started, for the play tests. Render thread only.
    private static long framesDrawn;

    private SignPreview() {
    }

    /** What takes a preview's lines, each end where it is drawn, in its tone as ARGB, with the line's way. */
    @FunctionalInterface
    public interface LineWriter {
        void line(Vector3f from, Vector3f to, Vector3f way, int argb);
    }

    /**
     * A preview: where the sign's anchor would go, how it would lie and be held, the cells that would not fit, and its
     * outline in its own space.
     */
    public record Shown(BlockPos anchor, Lie lie, Mount mount, List<Cell> refusing, List<Line> lines) {
    }

    /**
     * The preview this frame: none where a screen is open, the player holds no sign carrying a design in either hand,
     * aims at no block's face in reach, or aims at a sign's cell, where a click copies or edits instead.
     */
    public static Optional<Shown> now(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        //? if >=26.2 {
        /*boolean screenOpen = minecraft.gui.screen() != null;
        *///?} else
        boolean screenOpen = minecraft.screen != null;
        if (player == null || level == null || screenOpen || !(minecraft.hitResult instanceof BlockHitResult hit)
            || hit.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        Design design = designIn(player.getItemInHand(InteractionHand.MAIN_HAND));
        design = design != null ? design : designIn(player.getItemInHand(InteractionHand.OFF_HAND));
        BlockState clicked = level.getBlockState(hit.getBlockPos());
        if (design == null || clicked.getBlock() instanceof SignBlock) {
            return Optional.empty();
        }
        Mounting mounting = Mounting.clicked(clicked, hit.getDirection(), hit.getLocation(), player);
        SignPlacing placing = SignPlacing.at(hit.getBlockPos(), hit.getDirection(), design, mounting);
        List<Cell> refusing = placing.misfits(level);
        return Optional.of(new Shown(placing.anchor(), placing.lie(), placing.mount(), refusing,
            outlined(design, placing.mount(), refusing)));
    }

    // The outline of a design held by a mount, refusing cells, as last outlined where they are the same, as they are
    // frame after frame while the player aims at one place: its metal fitted to the design once.
    private static List<Line> outlined(Design design, Mount mount, List<Cell> refusing) {
        Outlined last = lastOutlined;
        boolean same = last != null && last.mount() == mount && last.refusing().equals(refusing)
            && last.design().equals(design);
        if (!same) {
            last = new Outlined(design, mount, List.copyOf(refusing), SignOutline.of(design, mount, refusing));
            lastOutlined = last;
        }
        return last.lines();
    }

    /** An outline and what it was drawn for. */
    private record Outlined(Design design, Mount mount, List<Cell> refusing, List<Line> lines) {
    }

    /**
     * What the preview draws in place of the game's outline of the block aimed at this frame ({@link
     * dev.neonart.client.ClientPlatform#replaceBlockOutline}); none where there is no preview, the game's then drawn.
     */
    public static Optional<BlockOutline> outline() {
        return now(Minecraft.getInstance()).map(shown -> (pose, lines, camera) -> draw(shown, pose.pose(), camera,
            onto(pose, lines)));
    }

    // Lines written onto a lines render type's consumer, each end a vertex in the line's tone, its normal the line's
    // way, as wide from 1.21.11 as the game draws its own outline.
    private static LineWriter onto(PoseStack.Pose pose, VertexConsumer lines) {
        //? if >=1.21.11 {
        /*float width = Minecraft.getInstance().getWindow().getAppropriateLineWidth();
        return (from, to, way, argb) -> {
            lines.addVertex(from.x, from.y, from.z).setColor(argb).setNormal(pose, way.x, way.y, way.z)
                .setLineWidth(width);
            lines.addVertex(to.x, to.y, to.z).setColor(argb).setNormal(pose, way.x, way.y, way.z).setLineWidth(width);
        };
        *///?} else {
        return (from, to, way, argb) -> {
            Vertices.line(lines, pose, from, way, argb);
            Vertices.line(lines, pose, to, way, argb);
        };
        //?}
    }

    /** The frames that have drawn a preview since the client started, for the play tests. Render thread only. */
    public static long framesDrawn() {
        return framesDrawn;
    }

    // The design a stack carries where it is a Neon Sign; none for any other, or a blank sign.
    @Nullable
    private static Design designIn(ItemStack stack) {
        return stack.getItem() instanceof SignItem ? SignDesigns.of(stack) : null;
    }

    /**
     * Writes a preview's lines, from a pose at the camera, which stands at a place in the world: each placed by the
     * sign's frame from its anchor's block ({@link SignDrawing#frame}), with its way along it, length one.
     */
    public static void draw(Shown shown, Matrix4f atCamera, Vec3 camera, LineWriter writer) {
        framesDrawn++;
        BlockPos anchor = shown.anchor();
        Matrix4f block = new Matrix4f(atCamera).translate((float) (anchor.getX() - camera.x),
            (float) (anchor.getY() - camera.y), (float) (anchor.getZ() - camera.z));
        Matrix4f frame = SignDrawing.frame(block, shown.lie());
        Matrix4f turn = SignDrawing.frame(new Matrix4f(), shown.lie());
        for (Line line : shown.lines()) {
            Vector3f from = frame.transformPosition(new Vector3f(line.x1(), line.y1(), line.z1()));
            Vector3f to = frame.transformPosition(new Vector3f(line.x2(), line.y2(), line.z2()));
            Vector3f way = turn.transformDirection(new Vector3f(line.x2() - line.x1(), line.y2() - line.y1(),
                line.z2() - line.z1())).normalize();
            writer.line(from, to, way, line.argb());
        }
    }
}
