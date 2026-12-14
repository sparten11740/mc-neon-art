package dev.neonart.designer.rules;

import static dev.neonart.designer.rules.EditorFixtures.BLUE;
import static dev.neonart.designer.rules.EditorFixtures.RED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Framing.Look;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.shapes.rules.Frames;
import dev.neonart.shapes.rules.Frames.Style;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** A frame round the whole sign, laid by the editor, found again by its points, and laid again as the sign resizes. */
class EditorFrameTest {
    // A short red bar inside every frame, even a one-block sign's.
    private static final Tube BAR = Tube.open(RED, List.of(Point.sharp(7, 8), Point.sharp(9, 8)));
    private static final Look CHASING_BLUE = new Look(BLUE, Thickness.BOLD, Effect.CHASE, new Timing(0, Speed.FAST));

    /**
     * Every style's frame is found again at every size it shows round, in every glass, with a tube beside it, and a
     * double frame as double though it holds a straight frame's loop; without its inner loop, as straight. Round a
     * single block a pattern's loop is no frame, as a wave's there is a scallop's.
     */
    @Test
    void everyFrameIsFoundAgain() {
        for (Style style : Style.values()) {
            for (Thickness thickness : Thickness.values()) {
                IntStream.rangeClosed(1, Limits.MAX_WIDTH).forEach(across -> assertFoundAtEveryHeight(style,
                    thickness, across));
            }
        }
        Design doubled = framed(Style.DOUBLE, 3, 2, CHASING_BLUE);
        assertEquals(Style.STRAIGHT, new Framing(doubled.withTubes(List.of(doubled.tubes().getFirst()))).found()
            .orElseThrow().style());
        assertEquals(Optional.empty(), new Framing(Design.blank(3, 2).withTubes(List.of(BAR))).found());
        assertEquals(Optional.empty(), new Framing(Design.blank(1, 1).withTubes(Frames.laid(Style.WAVY, 1, 1, BLUE,
            Thickness.REGULAR))).found(), "a single block");
    }

    /**
     * A frame is laid in the look the next tube takes, first among the tubes so the rest cross over it, in place of any
     * frame there, as one change; taken away as one change too.
     */
    @Test
    void aFrameIsLaidInTheNextTubesLookAsOneChange() {
        Editor editor = Editor.of(Design.blank(4, 2).withTubes(List.of(BAR))).colored(BLUE).thickened(Thickness.BOLD)
            .animated(Effect.CHASE).sped(Speed.FAST);
        Editor waved = editor.framed(Style.WAVY);
        assertEquals(Frames.laid(Style.WAVY, 4, 2, BLUE, Thickness.BOLD).getFirst().points(),
            waved.design().tubes().getFirst().points());
        assertEquals(List.of(BLUE, Thickness.BOLD, Effect.CHASE, Speed.FAST), List.of(waved.design().tubes()
            .getFirst().color(), waved.design().tubes().getFirst().thickness(), waved.design().tubes().getFirst()
            .effect(), waved.design().tubes().getFirst().timing().speed()));
        assertEquals(BAR, waved.design().tubes().get(1), "the bar after the frame, as it was");
        assertEquals(Style.WAVY, waved.frame().orElseThrow().style());
        Editor zigzag = waved.framed(Style.ZIGZAG);
        assertEquals(List.of(2, Style.ZIGZAG), List.of(zigzag.design().tubes().size(), zigzag.frame().orElseThrow()
            .style()), "the wave replaced");
        assertEquals(waved.design(), zigzag.undone().design(), "one change");
        assertEquals(List.of(BAR), zigzag.unframed().design().tubes());
        assertEquals(zigzag.design(), zigzag.unframed().undone().design(), "taken away as one change");
        assertEquals(editor, editor.unframed(), "nothing to take away");
    }

    /**
     * A frame with a tube of it taken away is found no longer, but its tubes left are a frame's still: another laid
     * takes their place, rather than being refused as running along them.
     */
    @Test
    void aFrameLeftInPartIsReplacedWhole() {
        Editor dashed = Editor.of(Design.blank(4, 2)).framed(Style.DASHED);
        Editor short1 = dashed.using(Editor.Tool.EDIT).choosing(5).deleted();
        assertEquals(List.of(11, Optional.empty()), List.of(short1.design().tubes().size(), short1.frame()
            .map(Framing.Found::style)));
        assertEquals(Fit.SET, short1.frameFit(Style.STRAIGHT));
        assertEquals(1, short1.framed(Style.STRAIGHT).design().tubes().size(), "every dash left taken away");
    }

    /**
     * A frame whose glass would run along a tube there is refused, the design as it was; one that a tube crosses at a
     * right angle is laid, as tubes may cross; one with no room for its tubes is refused too.
     */
    @Test
    void aFrameIsRefusedWhereItWouldRunAlongATubeOrHasNoRoom() {
        Editor along = Editor.of(Design.blank(4, 2).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(12, 2),
            Point.sharp(40, 2))))));
        assertEquals(Fit.CLASHES, along.frameFit(Style.STRAIGHT));
        assertEquals(along.design(), along.framed(Style.STRAIGHT).design());
        Editor crossing = Editor.of(Design.blank(4, 2).withTubes(List.of(Tube.open(RED, List.of(Point.sharp(20, 0),
            Point.sharp(20, 14))))));
        assertEquals(Fit.SET, crossing.frameFit(Style.STRAIGHT));
        List<Tube> many = IntStream.range(0, Limits.MAX_TUBES - 1).mapToObj(tube -> Tube.open(RED, List.of(
            Point.sharp(20 + tube % 32 * 2, 12 + tube / 32 * 8), Point.sharp(20 + tube % 32 * 2, 16 + tube / 32 * 8))))
            .toList();
        Editor full = Editor.of(Design.blank(8, 3).withTubes(many));
        assertEquals(Fit.PAST_LIMITS, full.frameFit(Style.DASHED), "22 tubes past the 64");
        assertEquals(Fit.SET, full.frameFit(Style.STRAIGHT), "the 64th");
    }

    /**
     * Resized, a sign's frame is laid again round the new size in its look, the rest kept, as one change; where the
     * new frame would run along a tube, or has no room, it is left off, which is said; the tubes a resize drops count
     * the rest's alone.
     */
    @Test
    void aFrameIsLaidAgainRoundANewSize() {
        Editor rounded = Editor.of(framed(Style.ROUNDED, 4, 2, CHASING_BLUE));
        Editor wider = rounded.resized(6, 2);
        assertEquals(List.of(new Framing.Found(Style.ROUNDED, CHASING_BLUE), BAR), List.of(wider.frame()
            .orElseThrow(), wider.design().tubes().get(1)));
        assertEquals(rounded.design(), wider.undone().design(), "one change");
        Design adopted = Design.blank(4, 2).withTubes(List.of(BAR, Frames.laid(Style.STRAIGHT, 4, 2, BLUE,
            Thickness.THIN).getFirst()));
        Editor same = Editor.of(adopted).resized(4, 2);
        assertEquals(List.of(adopted, false), List.of(same.design(), same.history().canUndo()),
            "at its own size, a frame drawn after the rest stays where it lies, no change made");
        Design pressed = framed(Style.STRAIGHT, 4, 2, CHASING_BLUE);
        List<Tube> tubes = new ArrayList<>(pressed.tubes());
        tubes.add(Tube.open(RED, List.of(Point.sharp(30, 8), Point.sharp(30, 24))));
        Framing.Resized narrower = new Framing(pressed.withTubes(tubes)).resized(2, 2);
        assertTrue(narrower.frameDropped(), "the new right side would run along the red bar");
        assertEquals(List.of(BAR, tubes.getLast()), narrower.design().tubes());
        Design dashes = new Framing(Design.blank(1, 1).withTubes(manyBars(57))).framed(Style.DASHED, CHASING_BLUE);
        Framing.Resized wide = new Framing(dashes).resized(8, 3);
        assertEquals(List.of(true, 57), List.of(wide.frameDropped(), wide.design().tubes().size()),
            "22 dashes past the 64");
        assertEquals(0, new Framing(pressed).droppedResizing(2, 2), "the frame's tubes laid again, not dropped");
        assertEquals(1, new Framing(pressed.withTubes(tubes)).droppedResizing(1, 1), "the red bar");
    }

    /**
     * A design whose tube presses into its frame already, as one older or brought in may, takes another frame pressing
     * no further: an edit may press no more than it did.
     */
    @Test
    void aFramePressedIntoAlreadyMayBeReplaced() {
        Tube along = Tube.open(RED, List.of(Point.sharp(12, 3), Point.sharp(40, 3)));
        Design pressed = Design.blank(4, 2).withTubes(List.of(Frames.laid(Style.STRAIGHT, 4, 2, BLUE,
            Thickness.REGULAR).getFirst(), along));
        Editor editor = Editor.of(pressed);
        assertEquals(Fit.SET, editor.frameFit(Style.ROUNDED));
        assertEquals(Fit.CLASHES, Editor.of(pressed.withTubes(List.of(along))).frameFit(Style.ROUNDED),
            "without a frame there, it would press further");
    }

    /**
     * A frame moved by hand, or with a dash deleted, is taken apart: said once. Taken away whole, cut, undone or
     * replaced by another design, or resized, it is not; nor is a frame recolored, which is found still.
     */
    @Test
    void aFrameTakenApartByHandIsToldFromOneTakenAway() {
        Editor framed = Editor.of(Design.blank(4, 2).withTubes(List.of(BAR))).framed(Style.DASHED);
        Framing before = new Framing(framed.design());
        Editor oneDash = framed.using(Editor.Tool.EDIT).choosing(5).deleted();
        assertTrue(before.loosenedInto(oneDash.design()), "a dash deleted");
        Editor moved = Editor.of(Design.blank(4, 2).withTubes(List.of(BAR))).framed(Style.STRAIGHT);
        Design shifted = moved.design().withTubes(List.of(Tube.loop(RED, List.of(Point.sharp(3, 3), Point.sharp(61, 3),
            Point.sharp(61, 29), Point.sharp(3, 29))), BAR));
        assertTrue(new Framing(moved.design()).loosenedInto(shifted), "the loop moved a pixel in");
        assertEquals(List.of(false, false, false), List.of(before.loosenedInto(framed.unframed().design()),
            before.loosenedInto(framed.undone().design()), before.loosenedInto(Design.blank(4, 2).withTubes(List.of(
                Tube.open(RED, List.of(Point.sharp(2, 2), Point.sharp(9, 9))))))), "taken away, undone, replaced");
        Design recolored = framed.using(Editor.Tool.EDIT).choosing(0).colored(RED).design();
        assertEquals(List.of(false, false), List.of(before.loosenedInto(framed.resized(5, 2).design()),
            before.loosenedInto(recolored)), "resized, recolored");
    }

    // That a style's frame in a glass is found again on every height of a sign so many blocks across, a bar beside it.
    private static void assertFoundAtEveryHeight(Style style, Thickness thickness, int across) {
        for (int up = 1; up <= Limits.MAX_HEIGHT; up++) {
            if (Limits.sizeFits(across, up) && Frames.shows(style, across, up)) {
                Look look = new Look(BLUE, thickness, Effect.STEADY, Timing.NONE);
                assertEquals(Optional.of(new Framing.Found(style, look)), new Framing(framed(style, across, up, look))
                    .found(), style + " " + thickness + " " + across + "x" + up);
            }
        }
    }

    /**
     * Round a single block a repeating or stepped frame's pattern doesn't show, each side one crest or step, so it is
     * refused as too small, and a resize to a single block leaves it off; a plain frame is laid there, and every frame
     * round two blocks.
     */
    @Test
    void aPatternedFrameIsTooSmallForASingleBlock() {
        Look look = new Look(BLUE, Thickness.REGULAR, Effect.STEADY, Timing.NONE);
        for (Style style : Style.values()) {
            boolean plain = style == Style.STRAIGHT || style == Style.ROUNDED || style == Style.DOUBLE
                || style == Style.DASHED;
            assertEquals(plain ? Fit.SET : Fit.EMPTY, new Framing(Design.blank(1, 1)).fit(style, look), style.name());
            assertEquals(Fit.SET, new Framing(Design.blank(2, 1)).fit(style, look), style + " at 2 x 1");
            Framing.Resized single = new Framing(new Framing(Design.blank(2, 1)).framed(style, look)).resized(1, 1);
            assertEquals(!plain, single.frameDropped(), style + " made 1 x 1");
        }
    }

    // A sign so many blocks across and up with a style's frame in a look, the bar after it.
    private static Design framed(Style style, int across, int up, Look look) {
        return new Framing(Design.blank(across, up).withTubes(List.of(BAR))).framed(style, look);
    }

    // So many bars a pixel tall, in a one-block sign's middle.
    private static List<Tube> manyBars(int count) {
        return IntStream.range(0, count).mapToObj(bar -> Tube.open(RED, List.of(Point.sharp(7, 7), Point.sharp(8, 8))))
            .toList();
    }
}
