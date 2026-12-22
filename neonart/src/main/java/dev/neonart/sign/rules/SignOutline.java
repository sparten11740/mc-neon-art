package dev.neonart.sign.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.Chrome.Run;
import dev.neonart.sign.rules.MountParts.Box;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * The outline that shows where a held sign would go (docs/backlog/15-mounts.md, Preview), as lines in the sign's own
 * space, in blocks: x to its right, y up, z out from its wall. Its edge, a slab as deep as its cells' shape (inside
 * glass, the glass blocks' whole depth), and its block lines across its face, both faces of a free sign, so its size
 * reads in blocks; the edges of the metal its
 * mount holds it by ({@link MountParts}), as the mount is what a player can't guess; all in the designer's block-line
 * accent. Cells that would not fit are dashed in the designer's refusal tone, and then every other line is dashed
 * too, so the whole reads as won't place, dashes as {@link Chrome#dashes} lays them, in pixels. Unlit and never
 * glowing, at about the game's block outline alpha, as light marks what is, never what a click would do.
 */
public final class SignOutline {
    /** The tone of the outline's lines: the designer's block-line accent, at about the game's block outline alpha. */
    public static final int LINE = 0x66 << 24 | Chrome.ACCENT & 0xFFFFFF;
    /** The tone of a refusing cell's dashes: the designer's refusal tone, as faint. */
    public static final int REFUSED = 0x66 << 24 | Chrome.REFUSED & 0xFFFFFF;
    /** Where a free sign's two faces meet, out from where a wall would be, in blocks: the blocks' middle. */
    private static final float MIDDLE = 0.5F;
    // How far a refusing cell's dashes stand before the face they lie on, so they are drawn over its block lines.
    private static final float OVER = 1 / 256F;

    /** A line from one end to the other, in the sign's own space, in blocks, in a tone as ARGB. */
    public record Line(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        /** How long it is, in blocks. */
        float length() {
            return (float) Math.sqrt(sq(x2 - x1) + sq(y2 - y1) + sq(z2 - z1));
        }

        private static float sq(float x) {
            return x * x;
        }
    }

    private SignOutline() {
    }

    /** The outline of a sign of a design, held by a mount, where the cells given would not fit. */
    public static List<Line> of(Design design, Mount mount, Collection<Cell> refusing) {
        int width = design.width();
        int height = design.height();
        float[] span = span(mount);
        float back = span[0];
        float front = span[1];
        List<Line> lines = new ArrayList<>(edges(new Box(0, 0, back, width, height, front, LINE)));
        lines.addAll(blockLines(width, height, front));
        if (mount.twoSided()) {
            lines.addAll(blockLines(width, height, back));
        }
        for (Box part : MountParts.of(mount, design)) {
            lines.addAll(edges(new Box(part.x1(), part.y1(), part.z1(), part.x2(), part.y2(), part.z2(), LINE)));
        }
        if (refusing.isEmpty()) {
            return lines;
        }
        List<Line> refused = new ArrayList<>();
        for (Cell cell : refusing) {
            refused.addAll(square(cell, front + OVER));
            if (mount.twoSided()) {
                refused.addAll(square(cell, back - OVER));
            }
        }
        lines.addAll(refused);
        return lines.stream().flatMap(line -> dashed(line).stream()).toList();
    }

    // How deep the outline is, from its back to its front, in blocks out from where a wall would be: a slab on the wall
    // for a sign hung there, one about the blocks' middle for a free sign, and the glass blocks' whole depth for one
    // inside glass, where it takes the glass's place.
    private static float[] span(Mount mount) {
        float depth = (float) SignCells.DEPTH / 16;
        if (mount == Mount.GLASS) {
            return new float[] {0, 1};
        }
        return mount.twoSided() ? new float[] {MIDDLE - depth, MIDDLE + depth} : new float[] {0, depth};
    }

    /** A line laid in dashes of the designer's, from both its ends, in its pixels; a line under a pixel whole. */
    static List<Line> dashed(Line line) {
        int pixels = Math.round(line.length() * 16);
        if (pixels <= 1) {
            return List.of(line);
        }
        List<Line> dashes = new ArrayList<>();
        for (Run run : Chrome.dashes(pixels)) {
            dashes.add(part(line, run.from() / (float) pixels, run.to() / (float) pixels));
        }
        return dashes;
    }

    // The part of a line between two shares of its length.
    private static Line part(Line line, float from, float to) {
        return new Line(line.x1() + (line.x2() - line.x1()) * from, line.y1() + (line.y2() - line.y1()) * from,
            line.z1() + (line.z2() - line.z1()) * from, line.x1() + (line.x2() - line.x1()) * to,
            line.y1() + (line.y2() - line.y1()) * to, line.z1() + (line.z2() - line.z1()) * to, line.argb());
    }

    // A box's twelve edges, in its tone.
    private static List<Line> edges(Box box) {
        List<Line> edges = new ArrayList<>();
        for (float y : new float[] {box.y1(), box.y2()}) {
            for (float z : new float[] {box.z1(), box.z2()}) {
                edges.add(new Line(box.x1(), y, z, box.x2(), y, z, box.argb()));
            }
        }
        for (float x : new float[] {box.x1(), box.x2()}) {
            for (float z : new float[] {box.z1(), box.z2()}) {
                edges.add(new Line(x, box.y1(), z, x, box.y2(), z, box.argb()));
            }
            for (float y : new float[] {box.y1(), box.y2()}) {
                edges.add(new Line(x, y, box.z1(), x, y, box.z2(), box.argb()));
            }
        }
        return edges;
    }

    // The lines between a sign's blocks across a face of it.
    private static List<Line> blockLines(int width, int height, float z) {
        List<Line> lines = new ArrayList<>();
        for (int x = 1; x < width; x++) {
            lines.add(new Line(x, 0, z, x, height, z, LINE));
        }
        for (int y = 1; y < height; y++) {
            lines.add(new Line(0, y, z, width, y, z, LINE));
        }
        return lines;
    }

    // A cell's square on a face, in the refusal tone.
    private static List<Line> square(Cell cell, float z) {
        int x = cell.col();
        int y = cell.row();
        return List.of(new Line(x, y, z, x + 1, y, z, REFUSED), new Line(x, y + 1, z, x + 1, y + 1, z, REFUSED),
            new Line(x, y, z, x, y + 1, z, REFUSED), new Line(x + 1, y, z, x + 1, y + 1, z, REFUSED));
    }
}
