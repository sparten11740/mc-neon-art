package dev.neonart.sign.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.sign.rules.MountParts.Box;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.AcrylicPanel;
import dev.neonart.tube.rules.Footprint;
import dev.neonart.tube.rules.TubeMesh;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The metal a sign is held by (docs/backlog/28-acrylic-and-wire-frame.md): fitted to its design, never crossing a
 * tube or an acrylic panel, never level with a board's face, all inside the sign's blocks, each mount reaching from
 * what holds it to what it holds.
 */
class MountPartsTest {
    private static final float PIXELS = 16;
    private static final float MIDDLE = 8;
    private static final List<Mount> FREE = List.of(Mount.BRACKET_LEFT, Mount.BRACKET_RIGHT, Mount.HANGING,
        Mount.POST, Mount.BASE);
    // A tube's reach out from the face it stands on, its axis and the boldest tube's half: as deep as it stands.
    private static final float TUBES = 3;

    @Test
    void aSignOnAWallWithABoardOrNoneOrInsideGlassHasNone() {
        Design arrow = Templates.ARROW;
        assertEquals(List.of(), MountParts.of(Mount.WALL, arrow));
        assertEquals(List.of(), MountParts.of(Mount.WALL, arrow.withBacking(Backing.BOARD)));
        for (Backing backing : Backing.values()) {
            assertEquals(List.of(), MountParts.of(Mount.GLASS, arrow.withBacking(backing)), "the glass holds it");
        }
    }

    @Test
    void noMetalCrossesATubeOrAPanelOnAnyTemplateMountOrBacking() {
        for (Case held : cases(FREE, Backing.values())) {
            for (Box box : held.parts()) {
                assertFalse(crosses(box, held.design()), "crosses: " + held + " " + box);
            }
        }
    }

    @Test
    void noMetalFaceLiesLevelWithABoardsFace() {
        for (Case held : cases(FREE, Backing.BOARD)) {
            for (Box box : held.parts()) {
                float front = Math.abs(box.z2() * PIXELS - MIDDLE);
                float back = Math.abs(box.z1() * PIXELS - MIDDLE);
                assertTrue(Math.abs(front - 0.5F) > 0.1F && Math.abs(back - 0.5F) > 0.1F, held + " " + box);
            }
        }
    }

    @Test
    void everyPartLiesInsideTheSignsBlocks() {
        for (Case held : cases(List.of(Mount.values()), Backing.values())) {
            Design design = held.design();
            for (Box box : held.parts()) {
                String what = held + " " + box;
                assertTrue(box.x1() >= 0 && box.x2() <= design.width() && box.x1() < box.x2(), what);
                assertTrue(box.y1() >= 0 && box.y2() <= design.height() && box.y1() < box.y2(), what);
                assertTrue(box.z1() >= 0 && box.z2() <= 1 && box.z1() < box.z2(), what);
            }
        }
    }

    /**
     * Each free mount reaches what holds it, the blocks over a hung sign, the ground, or its bracket's wall, or what it
     * holds reaches that itself.
     */
    @Test
    void eachFreeMountReachesWhatHoldsIt() {
        for (Case held : cases(FREE, Backing.values())) {
            boolean reaches = held.parts().stream().anyMatch(box -> supported(box, held.mount(), held.design()));
            assertTrue(reaches || reachesSupport(held(held.design()), held.mount()), held + ": " + held.parts());
        }
    }

    /** Held by its edge, an acrylic panel's mount reaches it: some part touches the panel. */
    @Test
    void aFreeAcrylicPanelsMountReachesItsEdge() {
        for (Case held : cases(FREE, Backing.ACRYLIC)) {
            Footprint panel = AcrylicPanel.reached(held.design());
            boolean reaches = held.parts().stream().anyMatch(box -> touches(box, panel));
            assertTrue(reaches || reachesSupport(panel, held.mount()), held + ": " + held.parts());
        }
    }

    /** With no backing, a free sign hangs in a wire frame, each tube clipped to it or to a tube beside it. */
    @Test
    void aWireFrameHoldsEveryTube() {
        for (Case held : cases(List.of(Mount.HANGING), Backing.NONE)) {
            Design design = held.design();
            List<Box> wire = held.parts().stream().filter(box -> box.argb() == WireFrame.WIRE).toList();
            assertFalse(wire.isEmpty(), "a frame round " + held);
            for (int tube = 0; tube < design.tubes().size(); tube++) {
                Footprint one = Footprint.of(design, tube);
                boolean clipped = wire.stream().anyMatch(box -> touches(box, one));
                assertTrue(clipped || one.grown(1).meets(others(design, tube)), "tube " + tube + " of " + held);
            }
        }
    }

    @Test
    void anAcrylicPanelOnAWallStandsOnStandOffsThroughIt() {
        Design design = Templates.ARROW.withBacking(Backing.ACRYLIC);
        List<Box> standoffs = MountParts.of(Mount.WALL, design);
        assertFalse(standoffs.isEmpty());
        Footprint panel = AcrylicPanel.whole(design);
        Footprint tubes = Footprint.of(design);
        float face = (MountParts.STANDOFF + TubeMesh.BOARD) / PIXELS;
        for (Box box : standoffs) {
            boolean cap = box.z1() > 0;
            assertEquals(cap ? face : 0, box.z1(), 1e-6, "from the wall, or a cap from the panel's face: " + box);
            assertTrue(cap || Math.abs(box.z2() - face) < 1e-6, "a stand-off up to its cap: " + box);
            int x = (int) (box.x1() * PIXELS);
            int y = (int) (box.y1() * PIXELS);
            assertTrue(panel.has(x, y) && !tubes.has(x, y), "within the panel, clear of the tubes: " + box);
        }
    }

    /** A post's or a base's stem rises to a tube wherever the tubes lie, never past them to nothing. */
    @Test
    void aStemReachesTubesAwayFromTheMiddle() {
        Tube left = new Tube(List.of(Point.sharp(3, 8), Point.sharp(12, 8)), false, 0xFF2D95, Thickness.REGULAR,
            Effect.STEADY, Timing.NONE);
        for (Backing backing : List.of(Backing.NONE, Backing.ACRYLIC)) {
            Design design = Design.blank(3, 1).withBacking(backing).withTube(left);
            Footprint held = held(design);
            for (Box box : MountParts.of(Mount.BASE, design)) {
                assertTrue(box.y2() * PIXELS < design.height() * PIXELS - 1 || touches(box, held), backing + " " + box);
            }
        }
    }

    /** The metal of the fullest design, 64 tubes across an 8 × 3 sign in a wire frame, is fitted in good time. */
    @Test
    void theFullestDesignsMetalIsFittedQuickly() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < 64; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                points.add(Point.smooth(i % 2 == 1 ? 127 : 1, 2 + (i / 2 * 7 + tube) % 44));
            }
            tubes.add(new Tube(points, false, 0xFF2D95, Thickness.BOLD, Effect.STEADY, Timing.NONE));
        }
        Design most = Design.blank(8, 3).withTubes(tubes);
        MountParts.of(Mount.HANGING, most);
        long start = System.nanoTime();
        MountParts.of(Mount.HANGING, most);
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("fitted the fullest wire frame in " + millis + " ms");
        assertTrue(millis < 2000, millis + " ms");
    }

    @Test
    void aBlankSignIsStillHeld() {
        for (Backing backing : Backing.values()) {
            for (Mount mount : FREE) {
                Design blank = Design.blank(3, 2).withBacking(backing);
                assertFalse(MountParts.of(mount, blank).isEmpty(), mount + " " + backing);
            }
        }
    }

    @Test
    void aBoardsMetalStandsOutWhereNoTubeIsAndSinksWhereOneIs() {
        Tube across = new Tube(List.of(Point.sharp(0, 2), Point.sharp(64, 2)), false, 0xFF2D95, Thickness.REGULAR,
            Effect.STEADY, Timing.NONE);
        Design low = Design.blank(4, 1).withBacking(Backing.BOARD).withTube(across);
        Box plinth = MountParts.of(Mount.BASE, low).get(0);
        assertEquals(0.25F, (plinth.z2() * PIXELS - MIDDLE), 1e-6, "sunk under the tube along the bottom");
        Box clear = MountParts.of(Mount.BASE, Design.blank(4, 1).withBacking(Backing.BOARD)).get(0);
        assertEquals(3, (clear.z2() * PIXELS - MIDDLE), 1e-6, "a plinth where nothing is in its way");
    }

    // Whether a box reaches into the depth a design's tubes or panel stand in, over a pixel they cover.
    private static boolean crosses(Box box, Design design) {
        float z1 = box.z1() * PIXELS;
        float z2 = box.z2() * PIXELS;
        List<float[]> bands = new ArrayList<>();
        Footprint keepOut;
        switch (design.backing()) {
            case NONE -> {
                // Clips, stems and chains reach into a tube's outer pixels, inside its glass; never into its core.
                keepOut = core(Footprint.of(design));
                bands.add(new float[] {MIDDLE - 1, MIDDLE + 1});
            }
            case BOARD -> {
                Footprint front = Footprint.of(design);
                keepOut = front.with(front.mirrored());
                bands.add(new float[] {MIDDLE + 0.5F, MIDDLE + 0.5F + TUBES});
                bands.add(new float[] {MIDDLE - 0.5F - TUBES, MIDDLE - 0.5F});
            }
            default -> {
                // Stems, chains and arms reach through the pixel the smooth cut runs through, as a clamp holds an
                // edge; never into the panel's whole pixels past it.
                keepOut = AcrylicPanel.whole(design);
                bands.add(new float[] {MIDDLE - 0.25F, MIDDLE + 0.25F + TUBES});
            }
        }
        boolean deep = bands.stream().anyMatch(band -> z1 < band[1] && z2 > band[0]);
        // A wire's ends may sink a pixel into the tubes they clip, inside their glass.
        boolean across = box.x2() - box.x1() > box.y2() - box.y1();
        float sunk = box.argb() == WireFrame.WIRE ? 1 / PIXELS : 0;
        float x1 = box.x1() + (across ? sunk : 0);
        float x2 = box.x2() - (across ? sunk : 0);
        float y1 = box.y1() + (across ? 0 : sunk);
        float y2 = box.y2() - (across ? 0 : sunk);
        return deep && keepOut.anyIn(pixelFrom(x1), pixelFrom(y1), pixelTo(x2), pixelTo(y2));
    }

    // A mask's pixels whose four neighbors are all in it too: a tube's core, away from the edge of its glass.
    private static Footprint core(Footprint mask) {
        return Footprint.where(mask.width(), mask.height(), i -> inCore(mask, i % mask.width(), i / mask.width()));
    }

    private static boolean inCore(Footprint mask, int x, int y) {
        return mask.has(x, y) && mask.has(x - 1, y) && mask.has(x + 1, y) && mask.has(x, y - 1) && mask.has(x, y + 1);
    }

    /** A template on a backing held by a mount, and the metal it is held by. */
    private record Case(Design design, Mount mount, List<Box> parts) {
        @Override
        public String toString() {
            return mount + " " + design.backing() + " " + design.width() + "x" + design.height();
        }
    }

    // Every template on each backing given held by each mount given.
    private static List<Case> cases(List<Mount> mounts, Backing... backings) {
        return Templates.ALL.stream().flatMap(template -> Arrays.stream(backings).map(template::withBacking))
            .flatMap(design -> mounts.stream().map(mount -> new Case(design, mount, MountParts.of(mount, design))))
            .toList();
    }

    // The pixels a design's tubes but one cover.
    private static Footprint others(Design design, int tube) {
        Footprint others = Footprint.empty(design.width() * (int) PIXELS, design.height() * (int) PIXELS);
        for (int other = 0; other < design.tubes().size(); other++) {
            others = other == tube ? others : others.with(Footprint.of(design, other));
        }
        return others;
    }

    // Whether a box touches or overlaps a pixel of a mask, its sides included.
    private static boolean touches(Box box, Footprint mask) {
        return mask.anyIn(pixelFrom(box.x1()) - 1, pixelFrom(box.y1()) - 1, pixelTo(box.x2()) + 1,
            pixelTo(box.y2()) + 1);
    }

    // What a sign's mount holds: its board, its acrylic panel or its tubes.
    private static Footprint held(Design design) {
        int width = design.width() * (int) PIXELS;
        int height = design.height() * (int) PIXELS;
        return switch (design.backing()) {
            case BOARD -> Footprint.box(width, height, 0, 0, width, height);
            case ACRYLIC -> AcrylicPanel.reached(design);
            case NONE -> Footprint.of(design);
        };
    }

    // Whether what a mount holds reaches what holds the mount itself, so needs no metal there.
    private static boolean reachesSupport(Footprint held, Mount mount) {
        int width = held.width();
        int height = held.height();
        return switch (mount) {
            case HANGING -> held.anyIn(0, height - 1, width, height);
            case POST, BASE -> held.anyIn(0, 0, width, 1);
            case BRACKET_LEFT -> held.anyIn(0, 0, 1, height);
            default -> held.anyIn(width - 1, 0, width, height);
        };
    }

    private static boolean supported(Box box, Mount mount, Design design) {
        return switch (mount) {
            case HANGING -> box.y2() == design.height();
            case POST, BASE -> box.y1() == 0;
            case BRACKET_LEFT -> box.x1() == 0;
            default -> box.x2() == design.width();
        };
    }

    // The first pixel a box's side at a place in blocks covers, and the pixel past the last, so a box's edge on a
    // pixel's edge is not taken for covering it.
    private static int pixelFrom(float blocks) {
        return (int) Math.floor(blocks * PIXELS + 1e-4);
    }

    private static int pixelTo(float blocks) {
        return (int) Math.ceil(blocks * PIXELS - 1e-4);
    }
}
