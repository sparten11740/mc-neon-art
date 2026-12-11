package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Effects;
import dev.neonart.tube.rules.TubeLook;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The designer's picture: a tube painted as it looks lit, its glow fading out, and painted again only within the boxes
 * of the tubes changed, which the texels a repaint writes are counted against rather than timed.
 */
class RasterTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final Tube LEFT = Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(10, 8)));
    private static final Tube RIGHT = Tube.open(PINK, List.of(Point.sharp(38, 8), Point.sharp(46, 8)));
    // Far enough apart that neither's glow reaches the other's.
    private static final Design BOTH = Design.blank(3, 2).withTubes(List.of(LEFT, RIGHT));

    // The texel nearest a place on the grid, in pixels, as ARGB.
    private static int at(Raster raster, Design design, double x, double y) {
        int tx = (int) Math.floor(x * Raster.SCALE);
        int ty = (int) Math.floor((design.pixelsUp() - y) * Raster.SCALE);
        return raster.pixels()[ty * raster.width() + tx];
    }

    private static double luma(int argb) {
        return 0.2126 * (argb >> 16 & 0xFF) + 0.7152 * (argb >> 8 & 0xFF) + 0.0722 * (argb & 0xFF);
    }

    /**
     * A blinking tube painted lit while it is on and dull while it is off, its glow gone, then as it was once on again,
     * only its own boxes painted again, and nothing painted while it stays on; a write-on tube half written lit at its
     * start and dark at its end; a steady design painted at no new moment at all.
     */
    @Test
    void aTubeIsPaintedAsBrightAsItsEffectHasItAtTheMomentPainted() {
        Design blinking = Design.blank(3, 2).withTubes(List.of(LEFT.withEffect(Effect.BLINK), RIGHT));
        Raster raster = Raster.of(blinking);
        int[] on = raster.pixels().clone();
        int lit = at(raster, blinking, 6, 8);
        int glow = at(raster, blinking, 6, 10.5);
        assertEquals(0, raster.at(Effects.BLINK - 1), "still on: nothing painted again");
        assertTrue(raster.at(Effects.BLINK) > 0, "painted again, off");
        assertTrue(luma(at(raster, blinking, 6, 8)) < 0.5 * luma(lit), "its core dull");
        assertTrue(luma(at(raster, blinking, 6, 10.5)) < luma(glow), "its glow gone");
        assertEquals(Raster.WALL, at(raster, blinking, 6, 10.5), "the wall behind it");
        assertEquals(on[at(raster.width(), blinking, 42, 8)], raster.pixels()[at(raster.width(), blinking, 42, 8)],
            "the steady tube as it was");
        raster.at(2 * Effects.BLINK);
        assertArrayEquals(on, raster.pixels(), "on again, as it was");
        Design writing = Design.blank(2, 1).withTube(Tube.open(PINK, List.of(Point.sharp(2, 8), Point.sharp(30, 8)))
            .withEffect(Effect.WRITE_ON));
        Raster written = Raster.of(writing);
        written.at(Effects.WRITING / 2.0);
        assertTrue(luma(at(written, writing, 4, 8)) > 2 * luma(at(written, writing, 28, 8)), "lit to halfway");
        assertEquals(0, Raster.of(BOTH).at(5), "a steady design painted at no new moment");
    }

    /** A blink set back a quarter of its cycle is painted again as its own blink turns, not as an untimed one's. */
    @Test
    void aDelayedBlinkIsPaintedAgainAsItsOwnBlinkTurns() {
        Tube late = LEFT.withEffect(Effect.BLINK).withTiming(new Timing(Timing.STEPS / 4, Speed.NORMAL));
        Design blinking = Design.blank(3, 2).withTubes(List.of(late, RIGHT));
        Raster raster = Raster.of(blinking);
        int quarter = Effects.cycle(Effect.BLINK) / 4;
        assertTrue(luma(at(raster, blinking, 6, 8)) < luma(at(raster, blinking, 42, 8)) / 2, "off at first");
        assertEquals(0, raster.at(quarter - 1), "still off");
        assertTrue(raster.at(quarter) > 0, "painted again, on");
        assertEquals(0, raster.at(Effects.BLINK), "still on, as an untimed blink goes off");
        assertTrue(raster.at(quarter + Effects.BLINK) > 0, "painted again, off");
    }

    // The place of the texel nearest a place on the grid, in pixels, in a picture so many texels wide.
    private static int at(int width, Design design, double x, double y) {
        return (int) Math.floor((design.pixelsUp() - y) * Raster.SCALE) * width + (int) Math.floor(x * Raster.SCALE);
    }

    @Test
    void aTubeIsPaintedBrightWithItsGlowAroundItOnTheWall() {
        Raster raster = Raster.of(BOTH);
        assertEquals(48 * Raster.SCALE, raster.width());
        assertEquals(32 * Raster.SCALE, raster.height());
        int middle = at(raster, BOTH, 6, 8);
        assertTrue(luma(middle) > luma(PINK), "the core, through the glass, brighter than the tube's color");
        int glow = at(raster, BOTH, 6, 10);
        assertTrue(luma(glow) > luma(Raster.WALL) && (glow >> 16 & 0xFF) > (glow & 0xFF), "pink glow on the wall");
        double past = 8 + 0.75 + TubeLook.GLOW + 0.5;
        assertEquals(Raster.WALL, at(raster, BOTH, 6, past), "the wall, past the glow's reach");
        assertEquals(Raster.WALL, at(raster, BOTH, 24, 8), "between the tubes");
    }

    @Test
    void theGlowFadesOutFromTheGlass() {
        Raster raster = Raster.of(BOTH);
        double near = luma(at(raster, BOTH, 6, 9.25));
        double mid = luma(at(raster, BOTH, 6, 10.25));
        double far = luma(at(raster, BOTH, 6, 11.25));
        assertTrue(near > mid && mid > far && far > luma(Raster.WALL), near + " > " + mid + " > " + far);
    }

    /**
     * Inside a thin loop, two long parts 8 pixels apart, the glow halfway between them is both parts' light added up:
     * brighter than as far out on the loop's outside, where only one part's light falls, as a hung sign's glow is.
     */
    @Test
    void theGlowInsideALoopIsBothItsPartsLightAddedUp() {
        Design loop = Design.blank(3, 2).withTube(Tube.loop(PINK, List.of(Point.sharp(4, 12), Point.sharp(44, 12),
            Point.sharp(44, 20), Point.sharp(4, 20))));
        Raster raster = Raster.of(loop);
        double inside = luma(at(raster, loop, 24, 16.1));
        double outside = luma(at(raster, loop, 24, 7.9));
        assertTrue(inside > outside + 8, inside + " halfway inside, " + outside + " as far outside");
    }

    /**
     * The designer's canvas paints each tube's glow its tight halo alone: near the glass, fainter than a picture's a
     * little out, then the wall where a picture's wide halo still glows.
     */
    @Test
    void theCanvasPaintsTheGlowsTightHaloAlone() {
        Raster picture = Raster.of(BOTH);
        Raster canvas = Raster.canvas(BOTH);
        double past = 8 + 0.75 + TubeLook.TIGHT_GLOW + 0.5;
        assertTrue(luma(at(canvas, BOTH, 6, 9.25)) > luma(Raster.WALL), "the tight halo");
        double within = 8 + 0.75 + 3;
        assertTrue(luma(at(canvas, BOTH, 6, within)) + 5 < luma(at(picture, BOTH, 6, within)), "fainter there");
        assertEquals(Raster.WALL, at(canvas, BOTH, 6, past), "the wall past it");
        assertTrue(luma(at(picture, BOTH, 6, past)) > luma(Raster.WALL), "a picture's wide halo there");
    }

    @Test
    void theBoardStandsBehindWhereTheDesignHasOne() {
        Design backed = BOTH.withBacking(Backing.BOARD);
        assertEquals(TubeLook.BOARD_COLOR, at(Raster.of(backed), backed, 24, 8));
    }

    /** One tube recolored: only its box painted again, the other tube's texels untouched, as if painted whole. */
    @Test
    void aRepaintWritesWithinTheChangedTubesBoxAlone() {
        Raster raster = Raster.of(BOTH);
        int[] before = raster.pixels().clone();
        Design recolored = BOTH.withTubes(List.of(LEFT, RIGHT.withColor(BLUE)));
        int written = raster.paint(recolored);
        double reach = 0.75 + TubeLook.GLOW;
        long box = Math.round(((8 + 2 * reach) * Raster.SCALE + 4) * (2 * reach * Raster.SCALE + 4));
        assertTrue(written > 0 && written <= box, written + " texels written, the box " + box);
        for (int y = 0; y < raster.height(); y++) {
            for (int x = 0; x < raster.width() / 2; x++) {
                assertEquals(before[y * raster.width() + x], raster.pixels()[y * raster.width() + x], "left half");
            }
        }
        assertArrayEquals(Raster.of(recolored).pixels(), raster.pixels(), "as painted whole");
    }

    /** A smooth zigzag across a sign four blocks wide, of eight points eight pixels apart. */
    private static Tube zigzag() {
        List<Point> points = new ArrayList<>();
        for (int x = 4; x <= 60; x += 8) {
            points.add(Point.smooth(x, x % 16 == 4 ? 3 : 13));
        }
        return Tube.open(PINK, points);
    }

    private static Tube withPoint(Tube tube, int index, Point point) {
        List<Point> points = new ArrayList<>(tube.points());
        points.set(index, point);
        return tube.withPoints(points);
    }

    /**
     * A point of a zigzag across the picture dragged, then switched to sharp: each repaint writes round the four
     * pieces that point shapes, 32 pixels across and the glow's reach either side, not the tube's whole box, the
     * whole picture, and leaves the picture as painted whole.
     */
    @Test
    void aDraggedPointRepaintsRoundThePiecesItShapesAlone() {
        Tube zigzag = zigzag();
        Design design = Design.blank(4, 1).withTube(zigzag);
        Raster raster = Raster.of(design);
        Point middle = zigzag.points().get(4);
        Design dragged = design.withTubes(List.of(withPoint(zigzag, 4, middle.movedTo(middle.x() + 1, 6))));
        int written = raster.paint(dragged);
        double reach = 0.75 + TubeLook.GLOW;
        long box = Math.round(((32 + 2 * reach) * Raster.SCALE + 4) * raster.height());
        assertTrue(written > 0 && written <= box, written + " texels written, the pieces' box " + box);
        assertArrayEquals(Raster.of(dragged).pixels(), raster.pixels(), "as painted whole, dragged");
        Design sharp = dragged.withTubes(List.of(withPoint(dragged.tubes().get(0), 4,
            dragged.tubes().get(0).points().get(4).withSharp(true))));
        assertTrue(raster.paint(sharp) <= box);
        assertArrayEquals(Raster.of(sharp).pixels(), raster.pixels(), "as painted whole, switched");
    }

    /**
     * A tube reshaped under another, and one reshaped and moved to the end so it is painted over the other: each left
     * as painted whole, the order of their overlap as the design has it.
     */
    @Test
    void aReshapedTubeKeepsItsOrderAmongTheOthers() {
        List<Point> along = new ArrayList<>();
        for (int x = 2; x <= 62; x += 10) {
            along.add(Point.sharp(x, 8));
        }
        Tube under = Tube.open(PINK, along);
        Tube across = Tube.open(BLUE, List.of(Point.sharp(32, 2), Point.sharp(32, 14)));
        Design design = Design.blank(4, 1).withTubes(List.of(under, across));
        Tube reshaped = withPoint(under, along.size() - 1, Point.sharp(62, 10));
        for (List<Tube> tubes : List.of(List.of(reshaped, across), List.of(across, reshaped))) {
            Raster raster = Raster.of(design);
            Design next = design.withTubes(tubes);
            raster.paint(next);
            assertArrayEquals(Raster.of(next).pixels(), raster.pixels(), "as painted whole: " + tubes.size());
        }
    }

    @Test
    void aTubeTakenAwayIsPaintedOverWithTheWall() {
        Raster raster = Raster.of(BOTH);
        Design left = BOTH.withTubes(List.of(LEFT));
        raster.paint(left);
        assertArrayEquals(Raster.of(left).pixels(), raster.pixels());
        assertEquals(Raster.WALL, at(raster, left, 26, 8));
    }

    @Test
    void theSameDesignWritesNothingAndAnotherSizeOrBackingAll() {
        Raster raster = Raster.of(BOTH);
        assertEquals(0, raster.paint(Design.blank(3, 2).withTubes(List.of(LEFT, RIGHT))));
        assertEquals(raster.width() * raster.height(), raster.paint(BOTH.withBacking(Backing.BOARD)));
        assertEquals(64 * Raster.SCALE * 32 * Raster.SCALE, raster.paint(BOTH.resized(4, 2)));
    }

    /**
     * Where a tube crosses behind another, its glass is left out just beside the other's, as a bender blacks out a
     * crossover, so the tube in front shows passing over it; away from the crossing it is painted whole.
     */
    @Test
    void aTubeCrossingBehindAnotherIsLeftOutBesideIt() {
        Design crossed = Design.blank(2, 1).withTubes(List.of(Tube.open(BLUE, List.of(Point.sharp(2, 8),
            Point.sharp(30, 8))), Tube.open(PINK, List.of(Point.sharp(16, 2), Point.sharp(16, 14)))));
        Raster raster = Raster.of(crossed);
        int beside = at(raster, crossed, 16 + 0.75 + Raster.GAP / 2, 8);
        int away = at(raster, crossed, 10, 8);
        assertTrue((beside & 0xFF) < (away & 0xFF) / 2,
            "the blue left out beside the pink: " + Integer.toHexString(beside) + ", " + Integer.toHexString(away));
    }

    /**
     * A corner sharper than a right angle, as an N's, is painted bent round an arc of the tube's radius, as a hung sign
     * draws it: bright along the arc, and no glass left at the corner's point.
     */
    @Test
    void aSharpCornerIsPaintedBentRoundAsOnTheWall() {
        Design n = Design.blank(2, 2).withTube(Tube.open(PINK, List.of(Point.sharp(4, 4), Point.sharp(4, 28),
            Point.sharp(16, 4))));
        Raster raster = Raster.of(n);
        float[] round = TubePath.rounded(new float[] {4, 4, 4, 28, 16, 4}, false, 0.75F);
        int middle = round.length / 4 * 2;
        double arc = luma(at(raster, n, round[middle], round[middle + 1]));
        double point = luma(at(raster, n, 4.1, 27.9));
        assertTrue(arc > luma(PINK) && point < luma(PINK), "the arc " + arc + ", the corner's point " + point);
    }

    /**
     * A tube crossing itself is left out on its earlier pass beside its later, as one tube crossing another is: its
     * glass gone there, only its later pass's glow, deep in its color, not its lit glass, toward white.
     */
    @Test
    void aTubeCrossingItselfIsLeftOutOnItsEarlierPassBesideItsLater() {
        Design hourglass = Design.blank(1, 1).withTube(Tube.open(BLUE, List.of(Point.sharp(2, 2), Point.sharp(14, 14),
            Point.sharp(14, 2), Point.sharp(2, 14))));
        Raster raster = Raster.of(hourglass);
        double out = (0.75 + Raster.GAP / 2) / Math.sqrt(2);
        int beside = at(raster, hourglass, 8 + out, 8 + out);
        int away = at(raster, hourglass, 5, 5);
        assertTrue((beside >> 16 & 0xFF) < (away >> 16 & 0xFF) / 2,
            "the earlier pass left out beside the later: " + Integer.toHexString(beside) + ", "
                + Integer.toHexString(away));
    }
}
