package dev.neonart.designer.rules;

import static dev.neonart.designer.rules.EditorFixtures.BLANK;
import static dev.neonart.designer.rules.EditorFixtures.BLUE;
import static dev.neonart.designer.rules.EditorFixtures.RED;
import static dev.neonart.designer.rules.EditorFixtures.threeBars;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Editor.Offset;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.lettering.rules.Lettering.Fit;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Tubes copied from the editor as a clip, and pasted where they float: held on the grid, refused without room. */
class EditorPasteTest {
    /**
     * The tubes selected copy as a design of the sign's size holding only them, in the design's order, each whole, with
     * no backing; none selected, nothing.
     */
    @Test
    void theTubesSelectedCopyAsADesignOfTheirOwn() {
        Editor bars = threeBars().backed(Backing.BOARD);
        assertEquals(Optional.empty(), bars.copied(), "none selected");
        Design two = bars.choosing(2).choosing(0).copied().orElseThrow();
        assertEquals(List.of(bars.design().tubes().get(0), bars.design().tubes().get(2)), two.tubes());
        assertEquals(List.of(2, 2, Backing.NONE), List.of(two.width(), two.height(), two.backing()));
    }

    /**
     * A clip pastes moved across and up, after the design's own tubes, every one of them selected, Edit in hand, one
     * change; laid on its original, it presses into it and doesn't paste, though tubes of a clip pressing into each
     * other count for nothing; moved past the grid's edge, it doesn't either.
     */
    @Test
    void aClipPastesWhereItIsClearOfTheTubesThere() {
        Editor bars = threeBars();
        Design lowest = bars.choosing(0).copied().orElseThrow();
        assertEquals(Fit.CLASHES, bars.pasteFit(lowest, 0, 0), "on its original");
        assertSame(bars, bars.pasted(lowest, 0, 0));
        assertEquals(Fit.OFF_GRID, bars.pasteFit(lowest, 0, 28), "past the top");
        assertEquals(Fit.SET, bars.pasteFit(lowest, 0, 24), "at the top, clear of the bar under it");
        Editor pasted = bars.using(Tool.DRAW).pasted(lowest, 0, 24);
        assertEquals(4, pasted.design().tubes().size());
        assertEquals(List.of(Point.sharp(4, 32), Point.sharp(28, 32)), pasted.design().tubes().get(3).points());
        assertEquals(List.of(List.of(3), Tool.EDIT), List.of(pasted.chosen(), pasted.tool()));
        assertEquals(bars.design(), pasted.undone().design(), "one change");
        Design pressing = Design.blank(2, 2).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(4, 4),
            Point.sharp(28, 4))), Tube.open(BLUE, List.of(Point.sharp(4, 5), Point.sharp(28, 5)))));
        Editor blank = Editor.of(BLANK);
        assertEquals(Fit.SET, blank.pasteFit(pressing, 0, 0), "its own tubes pressing into each other");
        assertEquals(List.of(0, 1), blank.pasted(pressing, 0, 0).chosen());
    }

    /**
     * A clip from a larger sign is held onto the grid nearest where it was copied, as a carry stops at the grid's edge,
     * and one wider than the grid has no room; nor one taking the design past its tubes or points.
     */
    @Test
    void aClipIsHeldOntoTheGridAndRefusedWithoutRoom() {
        Editor blank = Editor.of(BLANK);
        Design farRight = Design.blank(4, 1).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(50, 4),
            Point.sharp(60, 12)))));
        assertEquals(Fit.SET, blank.pasteRoom(farRight));
        assertEquals(new Offset(-28, 0), blank.heldIn(farRight, 0, 0));
        assertEquals(Fit.OFF_GRID, blank.pasteFit(farRight, 0, 0), "where it was, off this grid");
        assertEquals(Fit.SET, blank.pasteFit(farRight, -28, 0));
        Design wide = Design.blank(3, 1).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(2, 4),
            Point.sharp(44, 4)))));
        assertEquals(Fit.OFF_GRID, blank.pasteRoom(wide), "wider than the grid");
        List<Tube> dots = IntStream.range(0, Limits.MAX_TUBES - 1).mapToObj(i -> Tube.open(RED,
            List.of(Point.sharp(i % 32, i / 32), Point.sharp(i % 32, i / 32 + 1)))).toList();
        Editor full = Editor.of(BLANK.withTubes(dots));
        Design two = Design.blank(2, 2).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(4, 30),
            Point.sharp(8, 30))), Tube.open(RED, List.of(Point.sharp(20, 30), Point.sharp(24, 30)))));
        assertEquals(Fit.PAST_LIMITS, full.pasteRoom(two), "one tube too many");
        assertEquals(Fit.SET, full.pasteRoom(two.withTubes(two.tubes().subList(0, 1))), "the last one");
    }

    /**
     * While a clip floats, the board shows it pasted steady and untimed where it pastes, as typed text shows, and the
     * design as it is where it doesn't.
     */
    @Test
    void aFloatingClipShowsSteadyWhereItPastesAndNotWhereItDoesnt() {
        Editor bars = threeBars().choosing(0).animated(Effect.BLINK).delayed(6);
        Design lowest = bars.copied().orElseThrow();
        Design shown = bars.pasteShown(lowest, 0, 24);
        assertEquals(List.of(Effect.STEADY, Timing.NONE), List.of(shown.tubes().get(3).effect(),
            shown.tubes().get(3).timing()));
        assertEquals(Effect.BLINK, bars.pasted(lowest, 0, 24).design().tubes().get(3).effect(), "pasted as it is");
        assertEquals(bars.design(), bars.pasteShown(lowest, 0, 0), "on its original");
    }
}
