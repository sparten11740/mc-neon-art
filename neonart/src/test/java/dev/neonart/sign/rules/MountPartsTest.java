package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.sign.rules.MountParts.Box;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The metal a free sign is held by: none on a wall, each mount's where it holds, all inside the sign's blocks. */
class MountPartsTest {
    private static final float PIXEL = 1 / 16F;

    @Test
    void aSignOnAWallOrInsideGlassHasNone() {
        assertEquals(List.of(), MountParts.of(Mount.WALL, 3, 2));
        assertEquals(List.of(), MountParts.of(Mount.GLASS, 3, 2), "the glass holds it");
    }

    @Test
    void everyPartLiesInsideTheSignsBlocksInTheirMiddle() {
        for (Mount mount : Mount.values()) {
            for (int[] size : new int[][] {{1, 1}, {2, 1}, {3, 2}, {8, 6}}) {
                for (Box box : MountParts.of(mount, size[0], size[1])) {
                    String what = mount + " " + size[0] + "x" + size[1] + " " + box;
                    assertTrue(box.x1() >= 0 && box.x2() <= size[0] && box.x1() < box.x2(), what);
                    assertTrue(box.y1() >= 0 && box.y2() <= size[1] && box.y1() < box.y2(), what);
                    assertTrue(box.z1() < 0.5F && box.z2() > 0.5F && box.z2() - box.z1() <= 6 * PIXEL, what);
                }
            }
        }
    }

    @Test
    void aBracketsPlatesLieAgainstItsWall() {
        assertTrue(MountParts.of(Mount.BRACKET_LEFT, 3, 2).stream().filter(box -> box.x1() == 0).count() >= 2,
            "plates at x = 0, the wall at the sign's left");
        assertTrue(MountParts.of(Mount.BRACKET_RIGHT, 3, 2).stream().filter(box -> box.x2() == 3).count() >= 2,
            "plates at x = 3, the wall at its right");
        assertTrue(MountParts.of(Mount.BRACKET_LEFT, 3, 2).stream().allMatch(box -> box.x2() <= 4 * PIXEL),
            "nothing past the rail");
    }

    @Test
    void chainsRunUpToTheBlocksOverBothTopCorners() {
        List<Box> chains = MountParts.of(Mount.HANGING, 4, 2).stream().filter(box -> box.argb() == MountParts.CHAIN)
            .toList();
        assertEquals(2, chains.size());
        assertTrue(chains.stream().allMatch(chain -> chain.y2() == 2), "up to the top");
        assertTrue(chains.get(0).x2() < 0.5F && chains.get(1).x1() > 3.5F, "near each corner");
        assertEquals((MountParts.CHAIN_LENGTH + 1) * PIXEL, chains.get(0).y2() - chains.get(0).y1(), 1e-6);
    }

    @Test
    void aPostsSocketAndABasesPlinthSitUnderTheMiddleCell() {
        Box socket = MountParts.of(Mount.POST, 5, 2).get(0);
        assertEquals(2.5F, (socket.x1() + socket.x2()) / 2, 1e-6, "the middle of cell 2, over the post");
        assertEquals(0, socket.y1());
        Box plinth = MountParts.of(Mount.BASE, 4, 1).get(0);
        assertEquals(1.5F, (plinth.x1() + plinth.x2()) / 2, 1e-6, "the clicked cell of an even width, cell 1");
        assertEquals(0, plinth.y1());
    }
}
