package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.sign.rules.SignOutline.Line;
import dev.neonart.templates.rules.Templates;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Where a held sign would go is outlined: its slab's edges and block lines in the block-line accent, the metal of its
 * mount too, and where a cell would not fit, that cell dashed in the refusal tone and every other line dashed.
 */
class SignOutlineTest {
    private static final float DEPTH = 3 / 16F;

    /** A sign on a wall that fits: its slab's twelve edges off the wall and one line between its two blocks. */
    @Test
    void aWallSignThatFitsIsItsSlabAndItsBlockLines() {
        List<Line> lines = SignOutline.of(Design.blank(2, 1), Mount.WALL, List.of());
        assertEquals(12 + 1, lines.size());
        assertTrue(lines.stream().allMatch(line -> line.argb() == SignOutline.LINE), "all in the block-line accent");
        assertTrue(lines.contains(new Line(1, 0, DEPTH, 1, 1, DEPTH, SignOutline.LINE)), "the block line on its face");
        assertTrue(lines.contains(new Line(0, 0, 0, 2, 0, 0, SignOutline.LINE)), "its edge on the wall");
        assertEquals(0x66, SignOutline.LINE >>> 24, "at about the game's block outline alpha");
    }

    /** A free sign: its slab about its blocks' middle, block lines on both faces, and every edge of its metal. */
    @Test
    void aFreeSignShowsBothFacesAndItsMetal() {
        for (Mount mount : List.of(Mount.BRACKET_LEFT, Mount.BRACKET_RIGHT, Mount.HANGING, Mount.POST, Mount.BASE)) {
            List<Line> lines = SignOutline.of(Design.blank(3, 2), mount, List.of());
            int parts = MountParts.of(mount, Design.blank(3, 2)).size();
            assertEquals(12 + 2 * (2 + 1) + 12 * parts, lines.size(), mount + "'s lines");
            assertTrue(lines.contains(new Line(0, 0, 0.5F - DEPTH, 3, 0, 0.5F - DEPTH, SignOutline.LINE)), "back edge");
            assertTrue(lines.contains(new Line(1, 0, 0.5F + DEPTH, 1, 2, 0.5F + DEPTH, SignOutline.LINE)), "front");
            assertTrue(lines.contains(new Line(1, 0, 0.5F - DEPTH, 1, 2, 0.5F - DEPTH, SignOutline.LINE)), "back");
        }
    }

    /**
     * A sign inside glass: the glass blocks' whole depth outlined, block lines on both faces, no metal; a cell that
     * would not fit dashed just outside both faces.
     */
    @Test
    void aSignInsideGlassOutlinesTheGlassBlocksWhole() {
        List<Line> lines = SignOutline.of(Design.blank(2, 1), Mount.GLASS, List.of());
        assertEquals(12 + 2, lines.size(), "the blocks' edges and a block line on each face, no metal");
        assertTrue(lines.contains(new Line(0, 0, 0, 2, 0, 0, SignOutline.LINE)), "the back edge on the blocks' back");
        assertTrue(lines.contains(new Line(0, 1, 1, 2, 1, 1, SignOutline.LINE)), "the front edge on their front");
        assertTrue(lines.contains(new Line(1, 0, 1, 1, 1, 1, SignOutline.LINE)), "the block line on the front");
        assertTrue(lines.contains(new Line(1, 0, 0, 1, 1, 0, SignOutline.LINE)), "and on the back");
        List<Line> refused = SignOutline.of(Design.blank(2, 1), Mount.GLASS, List.of(new Cell(0, 0))).stream()
            .filter(line -> line.argb() == SignOutline.REFUSED).toList();
        assertTrue(!refused.isEmpty() && refused.stream().allMatch(line -> line.z1() > 1 || line.z1() < 0),
            "a refusing cell dashed outside both faces");
    }

    /**
     * Against a pane: the slab from the glass on, past its own blocks, its wire frame's edges over there with it;
     * behind one, its front on the pane's near face, before the pane's bars.
     */
    @Test
    void aSignAgainstAPaneIsOutlinedAtTheGlass() {
        List<Line> before = SignOutline.of(Design.blank(2, 1), Mount.ON_PANE, List.of());
        assertEquals(12 + 2, before.size(), "its slab's edges and a block line on each face");
        assertTrue(before.contains(new Line(0, 0, -7 / 16F, 2, 0, -7 / 16F, SignOutline.LINE)), "its back");
        assertTrue(before.contains(new Line(1, 0, -1 / 16F, 1, 1, -1 / 16F, SignOutline.LINE)), "its front");
        List<Line> behind = SignOutline.of(Templates.ARROW.withBacking(Backing.NONE), Mount.BEHIND_PANE, List.of());
        assertTrue(behind.size() > 12 + 2, "a wire frame round the tubes");
        assertTrue(behind.contains(new Line(0, 0, 17 / 16F, 3, 0, 17 / 16F, SignOutline.LINE)), "its back");
        assertTrue(behind.contains(new Line(0, 0, 25 / 16F, 3, 0, 25 / 16F, SignOutline.LINE)), "its front");
        assertTrue(behind.stream().allMatch(line -> line.z1() >= 17 / 16F && line.z2() <= 25 / 16F), "all between");
    }

    /**
     * A cell that would not fit: its square dashed in the refusal tone just before each face, and every line of the
     * outline dashed, none longer than the designer's dashes, two of which meet in a line's middle at most four
     * pixels long, where it is four more than a whole number of eight pixels long.
     */
    @Test
    void aRefusingCellIsDashedAndSoIsTheRest() {
        List<Line> lines = SignOutline.of(Design.blank(2, 2), Mount.HANGING, List.of(new Cell(1, 1)));
        List<Line> refused = lines.stream().filter(line -> line.argb() == SignOutline.REFUSED).toList();
        assertEquals(2 * 4 * 4, refused.size(), "a block's side in four dashes, four sides on each of two faces");
        assertTrue(refused.stream().allMatch(line -> line.x1() >= 1 && line.y1() >= 1), "round the top right cell");
        assertTrue(refused.stream().allMatch(line -> Math.abs(line.z1() - 0.5F) > DEPTH), "before its faces");
        assertTrue(lines.stream().allMatch(line -> line.length() <= 4 / 16F + 1e-5), "every line dashed");
        assertTrue(lines.stream().anyMatch(line -> line.argb() == SignOutline.LINE), "the rest in the accent");
    }

    /** A block long line is four dashes of two pixels, from both its ends, as the designer lays them. */
    @Test
    void aLineIsDashedFromBothEnds() {
        List<Line> dashes = SignOutline.dashed(new Line(0, 0, 0, 1, 0, 0, SignOutline.LINE));
        assertEquals(List.of(0F, 4 / 16F, 10 / 16F, 14 / 16F), dashes.stream().map(Line::x1).toList());
        assertEquals(List.of(2 / 16F, 6 / 16F, 12 / 16F, 1F), dashes.stream().map(Line::x2).toList());
        Line tiny = new Line(0, 0, 0, 0, 0.05F, 0, SignOutline.LINE);
        assertEquals(List.of(tiny), SignOutline.dashed(tiny), "a line under a pixel whole");
    }
}
