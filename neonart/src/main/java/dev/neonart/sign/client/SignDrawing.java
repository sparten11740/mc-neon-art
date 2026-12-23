package dev.neonart.sign.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.neonart.client.Vertices;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.effects.rules.Brightness;
import dev.neonart.light.client.OverLight;
import dev.neonart.light.client.SignHalos;
import dev.neonart.light.rules.HaloRegions;
import dev.neonart.mc.Mc;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.MountParts;
import dev.neonart.sign.rules.MountParts.Box;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.tube.rules.AcrylicPanel;
import dev.neonart.tube.rules.TubeLook;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How a sign is drawn, all but what differs between versions, which each version's {@code NeonSignRenderer} adds: how
 * it is handed its block entity and the consumers it draws into. The pose that turns a sign's own space
 * ({@link TubeMesh}) to the wall it hangs on; its quads written into those consumers, flat, on a white texture, their
 * normal toward the game's first light, which the entity shader lights fully: the board lit by the world's light at
 * the sign, as a surface is, so a light renderer relights it as one rather than taking it for dim art lit by nothing
 * (its own light would wash a dark board pale), and the cores at full brightness, both into a solid layer; the glow
 * and then the glass over it, at full brightness, into a see-through one, which writes no depth and culls nothing, so
 * they need no sorting among themselves. So the tubes keep their colors at midnight and at noon and in the Nether.
 * Each tube is drawn as bright as its effect has it in the frame drawn ({@link Brightness}): its core and glass dulled
 * and its glow faded ({@link TubeLook#dimmed}, {@link TubeLook#faded}). And the box round the blocks it covers.
 */
public final class SignDrawing {
    /** The texture every layer is drawn on: white, its color all in its vertices. */
    public static final ResourceLocation WHITE = Mc.id("textures/misc/white.png");
    /** Where a free sign's two faces meet, out from where a wall would be, in blocks: the blocks' middle. */
    public static final float MIDDLE = 0.5F;
    /**
     * How the faces of the metal a sign is held by are shaded, in {@link #boxFaces}' order, as the game shades a
     * block's: its top whole, its bottom at half, its faces toward and away from the wall at 0.8 and its sides at 0.6.
     */
    private static final float[] SHADES = {1, 0.5F, 0.8F, 0.8F, 0.6F, 0.6F};
    /** The way to the game's first light, from 1.21.1 on: (0.2, 1, -0.7), its length one. */
    private static final Vector3fc TOWARD_LIGHT = new Vector3f(0.2F, 1, -0.7F).normalize();
    // The board and tube quads drawn in the frame's passes since the client started. Render thread only.
    private static long quadsDrawn;

    /** What takes the corners of quads, four to a quad, each where it is drawn, in its color as ARGB. */
    @FunctionalInterface
    private interface Corners {
        void corner(float x, float y, float z, int argb);
    }

    /**
     * Where a glow picture goes, as the frame's pass draws it: given its texture ({@link GlowPictures}), has what
     * writes its quads write them into a see-through render type's consumer on that texture, placed by the pose of
     * the sign's anchor's block that the pass gives then. The render type must keep the faintest texels: one that
     * drops texels by their alpha, as the game's emissive translucent one does, cuts the glow off where it fades.
     */
    @FunctionalInterface
    public interface Textured {
        void draw(ResourceLocation texture, Writing writing);
    }

    /** What writes quads into a consumer, placed by the pose of a sign's anchor's block. */
    @FunctionalInterface
    public interface Writing {
        void write(Matrix4f anchor, VertexConsumer to);
    }

    /** How a layer's color, as ARGB, shows at a brightness from 0 to 1. */
    @FunctionalInterface
    private interface Shade {
        int shaded(int argb, float brightness);
    }

    /**
     * The light the world gives each of a sign's cells, packed as the game packs it, row by row from the lower left:
     * what its board is lit by, cell by cell, as a light renderer reads the light, so no cell of it is taken for a
     * surface lit more or less than it is.
     */
    public record CellLights(int width, int height, int[] packed) {
        /** The same light in every cell of a sign of a size. */
        public static CellLights all(int width, int height, int light) {
            int[] packed = new int[width * height];
            Arrays.fill(packed, light);
            return new CellLights(width, height, packed);
        }

        /** The light at a place on the sign's grid, in blocks: its cell's, or the nearest cell's off the grid. */
        int at(float x, float y) {
            int col = Math.max(0, Math.min(width - 1, (int) Math.floor(x)));
            int row = Math.max(0, Math.min(height - 1, (int) Math.floor(y)));
            return packed[row * width + col];
        }

        /** The same light as the back of a free sign meets it, its grid seen from behind: each row the other way. */
        CellLights mirrored() {
            int[] flipped = new int[packed.length];
            for (int row = 0; row < height; row++) {
                for (int col = 0; col < width; col++) {
                    flipped[row * width + col] = packed[row * width + width - 1 - col];
                }
            }
            return new CellLights(width, height, flipped);
        }
    }

    /**
     * How a sign is held, as drawing it asks each frame: how it lies, its mount, its size, what stands behind its tubes
     * and the metal it is held by ({@link MountParts}); on its wall, a block big, for one carrying no design.
     */
    public record Held(Lie lie, Mount mount, int width, int height, Backing backing, List<Box> parts) {
        /** A sign carrying no design, on its wall. */
        public static Held blank(Lie lie) {
            return new Held(lie, Mount.WALL, 1, 1, Backing.NONE, List.of());
        }

        /** How a sign's anchor says it is held. */
        public static Held of(SignBlockEntity sign) {
            Lie lie = SignBlock.lieOf(sign.getBlockState());
            Design design = sign.design();
            return design == null ? blank(lie)
                : new Held(lie, sign.mount(), design.width(), design.height(), design.backing(), sign.mountParts());
        }

        /** Held so, but by no metal: what its frames, and so its glass, depend on, as a key for them. */
        public Held shape() {
            return parts.isEmpty() ? this : new Held(lie, mount, width, height, backing, List.of());
        }

        /** Whether its tubes stand on a board. */
        public boolean board() {
            return backing == Backing.BOARD;
        }

        /**
         * Whether its tubes glow on what stands behind them, its wall, its board or its acrylic panel: not where it is
         * free with no backing, its tubes in the open with nothing behind them.
         */
        public boolean glows() {
            return backing != Backing.NONE || !mount.twoSided();
        }

        /**
         * Whether nothing solid stands behind its tubes' glass, free of a wall with no board: what the game draws after
         * its signs, as clouds, water and stained glass, may lie behind the glass, which so is drawn into a render
         * type of its own that writes depth ({@link #drawOpenGlass}).
         */
        public boolean open() {
            return mount.twoSided() && !board();
        }

        /**
         * Whether its tubes glow in a frame of its ({@link #frames}): the first, and a board's back face's; not a free
         * acrylic sign's back, which draws its tubes' far half only, their glow on the panel seen through it.
         */
        public boolean glowsIn(int frame) {
            return glows() && (frame == 0 || board());
        }
    }

    private SignDrawing() {
    }

    /**
     * The light the world gives each of a sign's cells, for its board and the metal it is held by; full brightness, as
     * one cell, for a sign in no level, blank, or with neither to light, read for nothing.
     */
    public static CellLights cellLights(SignBlockEntity sign) {
        Design design = sign.design();
        Level level = sign.getLevel();
        if (design == null || level == null || design.backing() != Backing.BOARD && sign.mountParts().isEmpty()) {
            return CellLights.all(1, 1, LightTexture.FULL_BRIGHT);
        }
        Lie lie = SignBlock.lieOf(sign.getBlockState());
        int[] packed = new int[design.width() * design.height()];
        for (int row = 0; row < design.height(); row++) {
            for (int col = 0; col < design.width(); col++) {
                packed[row * design.width() + col] = lightAt(level, SignBlock.cellPos(sign.getBlockPos(), lie,
                    new Cell(col, row)));
            }
        }
        return new CellLights(design.width(), design.height(), packed);
    }

    // The light the world gives a block, packed, as the game lights a block entity's.
    static int lightAt(Level level, BlockPos pos) {
        //? if >=26.2 {
        /*return LightCoordsUtil.getLightCoords(level, pos);
        *///?} else if >=26.1 {
        /*return LevelRenderer.getLightCoords(level, pos);
        *///?} else
        return LevelRenderer.getLightColor(level, pos);
    }

    /**
     * How bright a sign's tubes are in the frame drawn, by its level's clock and the share of the next tick the frame
     * stands at, for its mesh's tubes' effects: dark where the sign is switched off; lit whole where every tube is
     * steady, it has no mesh, or it stands in no level.
     */
    public static Brightness brightness(SignBlockEntity sign, @Nullable TubeMesh mesh, float partialTick) {
        if (!sign.switchedOn()) {
            return Brightness.DARK;
        }
        Level level = sign.getLevel();
        if (mesh == null || mesh.steady() || level == null) {
            return Brightness.STEADY;
        }
        return Brightness.at(mesh.animations(), mesh.lengths(), level.getGameTime(), partialTick,
            sign.getBlockPos().asLong());
    }

    /**
     * The pose of a sign's own space, from the pose of its anchor's block, turned about the block's middle as {@link
     * SignSpace} turns it: its x, y and z along the way the sign lies to its right, up and out.
     */
    public static Matrix4f frame(Matrix4f anchor, Lie lie) {
        Direction right = lie.right();
        Direction up = lie.up();
        Direction out = lie.out();
        Matrix4f turned = new Matrix4f(right.getStepX(), right.getStepY(), right.getStepZ(), 0, up.getStepX(),
            up.getStepY(), up.getStepZ(), 0, out.getStepX(), out.getStepY(), out.getStepZ(), 0, 0, 0, 0, 1);
        return new Matrix4f(anchor).translate(0.5F, 0.5F, 0.5F).mul(turned).translate(-0.5F, -0.5F, -0.5F);
    }

    /**
     * The frames a sign's tubes are drawn in, from the pose of its anchor's block: its own on a wall, an acrylic
     * panel's stood off it ({@link MountParts#STANDOFF}). A free sign ({@link Mount#twoSided}) on a board has two,
     * their walls back to back in the blocks' middle, the back one turned half round about the sign's upright middle,
     * so the design reads from behind as it does from the front. One with no board has its tubes alone in the open,
     * their axis in the blocks' middle: two frames mirrored through it, each drawing the half of each tube toward its
     * side, so the tubes are whole and read from behind as glass tubes do, the other way round. One on acrylic has its
     * panel in the blocks' middle and its tubes on the panel's face: the first frame drawing the panel and the tubes'
     * near half, the second mirrored through their axis, drawing their far half. A mirrored frame's quads are drawn
     * wound the other way ({@link #mirrors}).
     */
    public static List<Matrix4f> frames(Matrix4f anchor, Held held) {
        Matrix4f own = frame(anchor, held.lie());
        boolean acrylic = held.backing() == Backing.ACRYLIC;
        if (!held.mount().twoSided()) {
            return List.of(acrylic ? own.translate(0, 0, MountParts.STANDOFF / 16) : own);
        }
        if (acrylic) {
            float back = MIDDLE - (TubeMesh.BOARD - AcrylicPanel.DEPTH / 2) / 16;
            float axis = back + TubeMesh.AXIS / 16;
            return List.of(new Matrix4f(own).translate(0, 0, back),
                new Matrix4f(own).translate(0, 0, 2 * axis - back).scale(1, 1, -1));
        }
        if (!held.board()) {
            float axis = TubeMesh.AXIS / 16;
            return List.of(new Matrix4f(own).translate(0, 0, MIDDLE - axis),
                new Matrix4f(own).translate(0, 0, MIDDLE + axis).scale(1, 1, -1));
        }
        float across = held.width() / 2F;
        return List.of(new Matrix4f(own).translate(0, 0, MIDDLE), new Matrix4f(own).translate(across, 0, MIDDLE)
            .rotateY((float) Math.PI).translate(-across, 0, 0));
    }

    /**
     * Draws a whole sign's solid layers, as it is held, from the pose of its anchor's block: its board and cores in
     * each of its frames ({@link #frames}), the back one's board lit as its cells meet it, and the metal it is held by.
     */
    public static void drawSolid(VertexConsumer to, Matrix4f anchor, Held held, TubeMesh mesh, CellLights lights,
        Brightness lit) {
        List<Matrix4f> frames = frames(anchor, held);
        for (int side = 0; side < frames.size(); side++) {
            drawSolid(to, frames.get(side), mesh, side == 0 ? lights : lights.mirrored(), lit);
        }
        drawMount(to, frame(anchor, held.lie()), held.parts(), lights);
    }

    /**
     * Draws a whole sign's see-through layers, as it is held, in each of its frames ({@link #frames}): its glass alone
     * where its glow is drawn over a light renderer's light instead, or it has nothing to glow on ({@link Held#glows});
     * its whole glow as cells where asked, for a renderer that draws no pictures. An open sign's glass is left out, as
     * it is drawn after ({@link #drawOpenGlass}).
     */
    public static void drawSeeThrough(VertexConsumer to, Matrix4f anchor, Held held, TubeMesh mesh,
        boolean glowOverLight, Brightness lit, boolean glowAsCells) {
        List<Matrix4f> frames = frames(anchor, held);
        for (int side = 0; side < frames.size(); side++) {
            boolean glassAlone = glowOverLight || !held.glowsIn(side);
            drawGlowAndEdge(to, frames.get(side), mesh, glassAlone, lit, glowAsCells);
            if (!held.open()) {
                drawGlass(to, frames.get(side), mesh, lit);
            }
        }
    }

    /**
     * Draws the glass of an open sign ({@link Held#open}) in each of its frames ({@link #frames}), as bright as its
     * tubes are, after its other see-through layers, for a see-through render type that writes depth, so what the game
     * draws later behind it, as clouds, water and stained glass, does not show over its rims.
     */
    public static void drawOpenGlass(VertexConsumer to, Matrix4f anchor, Held held, TubeMesh mesh, Brightness lit) {
        frames(anchor, held).forEach(frame -> drawGlass(to, frame, mesh, lit));
    }

    /**
     * Draws a sign's acrylic panel's back and face, where it has one, in its first frame, before its glow's pictures,
     * whether or not its glow is drawn over a light renderer's light, as it is the panel and no light, and whether or
     * not its glow is drawn as pictures; none where every tube is dark, as clear acrylic shows only by the light it
     * catches. Where the render type culls faces turned away and the sign is seen from both sides, each is drawn a
     * second time wound the other way. Its edge is drawn after ({@link #drawSeeThrough}).
     */
    public static void drawPanel(Textured to, Held held, TubeMesh mesh, Brightness lit, boolean culled) {
        drawPanel(to, held, mesh, lit, culled, GlowPictures.game());
    }

    static void drawPanel(Textured to, Held held, TubeMesh mesh, Brightness lit, boolean culled, GlowPictures from) {
        TubeMesh.Picture panel = mesh.panel();
        if (panel != null && !lit.dark()) {
            boolean bothWays = culled && held.mount().twoSided();
            ResourceLocation texture = from.of(panel);
            to.draw(texture, (anchor, consumer) -> drawPanel(consumer,
                frames(anchor, held).get(0), panel, texture, bothWays));
        }
    }

    // A panel's back and then its face, in a frame.
    private static void drawPanel(VertexConsumer to, Matrix4f face, TubeMesh.Picture panel, ResourceLocation texture,
        boolean bothWays) {
        Matrix4f back = new Matrix4f(face).translate(0, 0, -AcrylicPanel.DEPTH / Limits.PIXELS);
        drawBothWays(to, back, panel, whole(texture, AcrylicPanel.BACK_STRENGTH), bothWays);
        drawBothWays(to, face, panel, whole(texture, AcrylicPanel.STRENGTH), bothWays);
    }

    // A picture drawn in a frame, and again wound the other way, mirrored through its own plane, where asked.
    private static void drawBothWays(VertexConsumer to, Matrix4f frame, TubeMesh.Picture picture,
        GlowPictures.Shown shown, boolean bothWays) {
        drawPicture(to, frame, picture, shown);
        if (bothWays) {
            float at = 2 * picture.at() / Limits.PIXELS;
            drawPicture(to, new Matrix4f(frame).translate(0, 0, at).scale(1, 1, -1), picture, shown);
        }
    }

    /**
     * Draws the glow of a sign's tubes lit alike, as it is held, each group's picture on its texture, in each of its
     * frames, as bright as the group's first tube is: before its glass and the rest of its glow, which are drawn over
     * it; none where its glow is drawn over a light renderer's light instead, it has nothing to glow on ({@link
     * Held#glows}), or every tube is dark. On acrylic, glowing in its first frame only, drawn there a second time
     * wound the other way where the render type culls faces turned away and the sign is seen from both sides.
     */
    public static void drawPictures(Textured to, Held held, TubeMesh mesh, boolean glowOverLight, Brightness lit,
        boolean culled) {
        drawPictures(to, held, mesh, glowOverLight, lit, culled, GlowPictures.game());
    }

    static void drawPictures(Textured to, Held held, TubeMesh mesh, boolean glowOverLight, Brightness lit,
        boolean culled, GlowPictures from) {
        if (glowOverLight || !held.glows() || lit.dark()) {
            return;
        }
        List<TubeMesh.Picture> pictures = mesh.halo().pictures();
        for (int p = 0; p < pictures.size(); p++) {
            TubeMesh.Picture picture = pictures.get(p);
            GlowPictures.Shown shown = from.shown(mesh.halo(), p, lit);
            if (shown != null) {
                to.draw(shown.tile().id(), (anchor, consumer) ->
                    drawPicture(consumer, anchor, held, picture, shown, culled));
            }
        }
    }

    // A picture drawn in each of a sign's frames, from the pose of its anchor's block.
    private static void drawPicture(VertexConsumer to, Matrix4f anchor, Held held, TubeMesh.Picture picture,
        GlowPictures.Shown shown, boolean culled) {
        List<Matrix4f> frames = frames(anchor, held);
        boolean bothWays = culled && held.mount().twoSided() && !held.glowsIn(1);
        for (int side = 0; side < frames.size(); side++) {
            if (held.glowsIn(side)) {
                drawBothWays(to, frames.get(side), picture, shown, bothWays);
            }
        }
    }

    /**
     * Writes a picture as one quad placed by a frame, from its grid's first point to its last, each corner on its
     * texture at the middle of the texel holding that point, inside the clear texel round them, so the texture smooths
     * between points as a cell of the grid did; in its color as bright as a strength from 0 to 1, at full brightness,
     * wound the other way where the frame mirrors.
     */
    public static void drawPicture(VertexConsumer to, Matrix4f frame, TubeMesh.Picture picture, float strength) {
        drawPicture(to, frame, picture, whole(WHITE, strength));
    }

    // A picture whole on a texture of its own, as bright as a strength.
    private static GlowPictures.Shown whole(ResourceLocation texture, float strength) {
        return new GlowPictures.Shown(new GlowPictures.Tile(texture, GlowPictures.Area.WHOLE), strength);
    }

    private static void drawPicture(VertexConsumer to, Matrix4f frame, TubeMesh.Picture picture,
        GlowPictures.Shown shown) {
        quadsDrawn++;
        int argb = TubeLook.faded(0xFF000000 | picture.color(), shown.strength());
        int[] whole = {0, 0, picture.across() - 1, picture.up() - 1};
        Vector3fc normal = Vertices.normal(TOWARD_LIGHT);
        pictureQuad(frame, picture, whole, shown.tile().area(), (x, y, z, u, v) ->
            Vertices.entity(to, x, y, z, argb, u, v, LightTexture.FULL_BRIGHT, normal));
    }

    /**
     * Writes a rectangle of a picture's grid, from a point across and up to another, into a batch drawn over a light
     * renderer's light on a tile of a texture holding the picture's texels, or one step's, as one quad placed by a
     * pose from the camera, at the middles of the texels holding its corners' points, so the texture smooths between
     * points as the rectangle's cells did; in the picture's color as bright as a strength from 0 to 1; whether the
     * batch had room for it.
     */
    public static boolean drawRegionFaded(OverLight.Batch to, Matrix4f pose, TubeMesh.Picture picture,
        GlowPictures.Tile tile, HaloRegions.Region region, float strength) {
        if (!to.room(1)) {
            return false;
        }
        int argb = TubeLook.faded(0xFF000000 | picture.color(), strength);
        OverLight.Textured on = to.on(tile.id().toString());
        int[] cells = {region.left(), region.bottom(), region.right(), region.top()};
        pictureQuad(pose, picture, cells, tile.area(), (x, y, z, u, v) -> on.corner(x, y, z, u, v, argb));
        return true;
    }

    /** A corner of a quad on a texture: where it lies, and where on it, 0 to 1 each way from its upper left. */
    @FunctionalInterface
    private interface TexturedCorner {
        void corner(float x, float y, float z, float u, float v);
    }

    // The quad of a rectangle of a picture's grid, from a point across and up to another (left, bottom, right, top),
    // each corner placed by a frame and on the area of a texture holding the picture's texels at the middle of the
    // texel holding its point ({@link GlowPictures#texel}); wound the other way where the frame mirrors.
    private static void pictureQuad(Matrix4f frame, TubeMesh.Picture picture, int[] cells, GlowPictures.Area area,
        TexturedCorner to) {
        int[] across = {cells[0], cells[2]};
        int[] up = {cells[1], cells[3]};
        int[][] corners = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        boolean mirrored = mirrors(frame);
        Vector3f at = new Vector3f();
        for (int turn = 0; turn < 4; turn++) {
            int[] corner = corners[mirrored ? (4 - turn) % 4 : turn];
            int i = across[corner[0]];
            int j = up[corner[1]];
            frame.transformPosition((picture.left() + i * picture.step()) / Limits.PIXELS,
                (picture.bottom() + j * picture.step()) / Limits.PIXELS, picture.at() / Limits.PIXELS, at);
            int[] texel = GlowPictures.texel(picture.across(), picture.up(), i, j);
            to.corner(at.x, at.y, at.z, area.left() + area.width() * (texel[0] + 0.5F) / (picture.across() + 2),
                area.top() + area.height() * (texel[1] + 0.5F) / (picture.up() + 2));
        }
    }

    /** A layer of a mesh's tubes as a frame draws them: their far half ({@link TubeMesh#farHalf}) where it mirrors. */
    static TubeMesh.Quads tubes(TubeMesh mesh, Layer layer, Matrix4f frame) {
        return mirrors(frame) ? mesh.farHalf(layer) : mesh.layer(layer);
    }

    /** Whether a frame mirrors, so quads wound to face out are drawn wound the other way, to face out still. */
    static boolean mirrors(Matrix4f frame) {
        return frame.determinant() < 0;
    }

    /**
     * Draws the metal a sign is held by ({@link MountParts}), placed by its own frame, into a solid render type's: each
     * box lit by the world's light at its cell, as the board is, its faces shaded as the game shades a block's, the top
     * lightest and the bottom darkest.
     */
    static void drawMount(VertexConsumer to, Matrix4f frame, List<Box> parts, CellLights lights) {
        Vector3fc normal = Vertices.normal(TOWARD_LIGHT);
        for (Box box : parts) {
            drawBox(vertices(to, normal, lights.at((box.x1() + box.x2()) / 2, (box.y1() + box.y2()) / 2)), frame, box);
        }
        quadsDrawn += SHADES.length * parts.size();
    }

    // Writes a box's faces into corners, placed by a pose, each face shaded.
    private static void drawBox(Corners to, Matrix4f frame, Box box) {
        Vector3f at = new Vector3f();
        float[] faces = boxFaces(box);
        for (int face = 0; face < SHADES.length; face++) {
            int argb = shaded(box.argb(), SHADES[face]);
            for (int corner = 4 * face; corner < 4 * face + 4; corner++) {
                frame.transformPosition(faces[3 * corner], faces[3 * corner + 1], faces[3 * corner + 2], at);
                to.corner(at.x, at.y, at.z, argb);
            }
        }
    }

    /**
     * A box's six faces as quads, corner by corner, each wound counterclockwise seen from outside: top, bottom, then
     * the faces toward and away from where a wall would be, then right and left.
     */
    static float[] boxFaces(Box box) {
        float x1 = box.x1();
        float y1 = box.y1();
        float z1 = box.z1();
        float x2 = box.x2();
        float y2 = box.y2();
        float z2 = box.z2();
        return new float[] {
            x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1,
            x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2,
            x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2,
            x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1,
            x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2,
            x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1};
    }

    // A color as ARGB with its red, green and blue scaled by a shade from 0 to 1.
    private static int shaded(int argb, float by) {
        int red = Math.round(((argb >> 16) & 0xFF) * by);
        int green = Math.round(((argb >> 8) & 0xFF) * by);
        int blue = Math.round((argb & 0xFF) * by);
        return argb & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /**
     * Draws a sign's solid layers, placed by its frame, into a solid render type's: each quad of its board in the light
     * the world gives the cell it lies in, its tubes' cores at full brightness, each as bright as its tube is.
     */
    public static void drawSolid(VertexConsumer to, Matrix4f frame, TubeMesh mesh, CellLights lights,
        Brightness lit) {
        TubeMesh.Quads board = mesh.layer(Layer.BOARD);
        float[] corners = board.corners();
        quadsDrawn += board.count();
        boolean mirrored = mirrors(frame);
        Vector3fc normal = Vertices.normal(TOWARD_LIGHT);
        for (int quad = 0; quad < board.count(); quad++) {
            int first = 12 * quad;
            float x = (corners[first] + corners[first + 3] + corners[first + 6] + corners[first + 9]) / 4;
            float y = (corners[first + 1] + corners[first + 4] + corners[first + 7] + corners[first + 10]) / 4;
            draw(board, quad, frame, mirrored, vertices(to, normal, lights.at(x, y)), Brightness.STEADY,
                TubeLook::dimmed);
        }
        draw(tubes(mesh, Layer.SOLID, frame), frame, vertices(to, normal, LightTexture.FULL_BRIGHT), lit,
            TubeLook::dimmed);
    }

    /**
     * Draws a sign's see-through layers, placed by its frame, into a see-through render type's: the glow drawn as
     * cells ({@link TubeMesh#glowCells}), then glass, each as bright as its tube is; the glass alone where asked, as
     * where the glow is drawn over a light renderer's light instead ({@link SignHalos}), or where every tube is dark,
     * glowing not at all. The rest of the glow is drawn first, as pictures ({@link #drawPictures}).
     */
    public static void drawSeeThrough(VertexConsumer to, Matrix4f frame, TubeMesh mesh, boolean glassAlone,
        Brightness lit) {
        drawSeeThrough(to, frame, mesh, glassAlone, lit, false);
    }

    /**
     * Draws a sign's see-through layers as {@link #drawSeeThrough(VertexConsumer, Matrix4f, TubeMesh, boolean,
     * Brightness)} does, the whole glow as cells where asked ({@link Layer#GLOW}), pictured or not, for a renderer that
     * draws no pictures: one whose pictures' faint texels the game would cut off.
     */
    public static void drawSeeThrough(VertexConsumer to, Matrix4f frame, TubeMesh mesh, boolean glassAlone,
        Brightness lit, boolean glowAsCells) {
        drawGlowAndEdge(to, frame, mesh, glassAlone, lit, glowAsCells);
        drawGlass(to, frame, mesh, lit);
    }

    // The glow drawn as cells, where drawn, and an acrylic panel's edge, none while every tube is dark, as its faces.
    private static void drawGlowAndEdge(VertexConsumer to, Matrix4f frame, TubeMesh mesh, boolean glassAlone,
        Brightness lit, boolean glowAsCells) {
        Corners corners = vertices(to, Vertices.normal(TOWARD_LIGHT), LightTexture.FULL_BRIGHT);
        if (glowAsCells && !glassAlone && !lit.dark()) {
            draw(mesh.layer(Layer.GLOW), frame, corners, lit, TubeLook::faded);
        }
        if (!mirrors(frame) && !lit.dark()) {
            draw(mesh.panelEdge(), frame, corners, lit, TubeLook::dimmed);
        }
    }

    private static void drawGlass(VertexConsumer to, Matrix4f frame, TubeMesh mesh, Brightness lit) {
        draw(tubes(mesh, Layer.GLASS, frame), frame, vertices(to, Vertices.normal(TOWARD_LIGHT),
            LightTexture.FULL_BRIGHT), lit, TubeLook::dimmed);
    }

    /**
     * The board and tube quads drawn in the frame's passes since the client started, halos over the light left out,
     * for the play tests. Render thread only.
     */
    public static long quadsDrawn() {
        return quadsDrawn;
    }

    /** What gives each quad of a layer the strength it is drawn at, from 0 to 1. */
    @FunctionalInterface
    public interface Strength {
        float of(int quad);
    }

    /**
     * Writes a layer's quads into a batch drawn over a light renderer's light, placed by a pose from the camera, each
     * at its strength, its corners' alpha scaled by it and by how bright its tube is there, those at none left out;
     * whether the batch had room for all.
     */
    public static boolean drawFaded(OverLight.Batch to, Matrix4f pose, TubeMesh.Quads quads, Strength strength,
        Brightness lit) {
        float[] corners = quads.corners();
        int[] colors = quads.colors();
        Vector3f at = new Vector3f();
        boolean mirrored = mirrors(pose);
        for (int quad = 0; quad < quads.count(); quad++) {
            float shown = Math.min(1, strength.of(quad));
            if (shown <= 0) {
                continue;
            }
            if (!to.room(1)) {
                return false;
            }
            for (int turn = 0; turn < 4; turn++) {
                int i = corner(quad, turn, mirrored);
                pose.transformPosition(corners[3 * i], corners[3 * i + 1], corners[3 * i + 2], at);
                to.corner(at.x, at.y, at.z, TubeLook.faded(colors[i], shown * brightness(quads, quad, i, lit)));
            }
        }
        return true;
    }

    /**
     * Corners written into a consumer as vertices on the white texture, in a light packed as the game packs it, their
     * normal ({@link #TOWARD_LIGHT}) toward the game's first light, as it lights the world, unturned by the pose:
     * shaded neither in the overworld, whose second light falls from above too, nor in the Nether, whose second falls
     * from below, so the tubes keep their colors in both (an upward normal drew them 11% darker there).
     */
    private static Corners vertices(VertexConsumer to, Vector3fc normal, int light) {
        return (x, y, z, argb) -> Vertices.entity(to, x, y, z, argb, 0, 0, light, normal);
    }

    /** Writes a layer of a mesh's quads into corners, each corner placed by a pose and shaded as bright as it is. */
    private static void draw(TubeMesh.Quads quads, Matrix4f pose, Corners to, Brightness lit, Shade shade) {
        quadsDrawn += quads.count();
        boolean mirrored = mirrors(pose);
        for (int quad = 0; quad < quads.count(); quad++) {
            draw(quads, quad, pose, mirrored, to, lit, shade);
        }
    }

    /**
     * Writes one of a layer's quads into corners, each corner placed by a pose, wound the other way where it mirrors,
     * its color mixed between its lit and unlit looks ({@link TubeLook#mixed}) and shaded as bright as it is.
     */
    private static void draw(TubeMesh.Quads quads, int quad, Matrix4f pose, boolean mirrored, Corners to,
        Brightness lit, Shade shade) {
        float[] corners = quads.corners();
        int[] colors = quads.colors();
        int[] unlit = quads.unlit();
        Vector3f at = new Vector3f();
        for (int turn = 0; turn < 4; turn++) {
            int i = corner(quad, turn, mirrored);
            pose.transformPosition(corners[3 * i], corners[3 * i + 1], corners[3 * i + 2], at);
            float brightness = brightness(quads, quad, i, lit);
            int looks = unlit == colors ? colors[i] : TubeLook.mixed(unlit[i], colors[i], brightness);
            to.corner(at.x, at.y, at.z, brightness >= 1 ? colors[i] : shade.shaded(looks, brightness));
        }
    }

    // A quad's corner drawn at a turn of four: its corners in turn, or the first and then the rest the other way round.
    static int corner(int quad, int turn, boolean mirrored) {
        return 4 * quad + (mirrored ? (4 - turn) % 4 : turn);
    }

    // How bright a quad's corner is: its tube's brightness at its place along it.
    private static float brightness(TubeMesh.Quads quads, int quad, int corner, Brightness lit) {
        return lit.steady() ? 1 : lit.of(quads.tubes()[quad], quads.along()[corner]);
    }
}
