package dev.neonart.tube.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.Crossings.Crossing;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Where tubes meet as glass would have to: crossings, the earlier tube behind, and clashes, glass pressed into glass
 * further than a crossing would press it; and neither where an end rests on a tube, two ends meet or a corner turns.
 */
class CrossingsTest {
    private static final int PINK = 0xFF2D95;

    private static Tube line(int x0, int y0, int x1, int y1) {
        return Tube.open(PINK, List.of(Point.sharp(x0, y0), Point.sharp(x1, y1)));
    }

    private static Crossings of(Tube... tubes) {
        return Crossings.of(Design.blank(2, 1).withTubes(List.of(tubes)));
    }

    /**
     * Tubes checked together, the design traced once, press into as many as each checked alone, added up: four bars a
     * pixel apart, each pressing into the next.
     */
    @Test
    void tubesCheckedTogetherClashAsEachAlone() {
        Design design = Design.blank(2, 1).withTubes(IntStream.range(0, 4).mapToObj(bar -> Tube.open(0xFF2D95,
            List.of(Point.sharp(2, 4 + bar), Point.sharp(28, 4 + bar)))).toList());
        int alone = 0;
        for (int tube = 1; tube < design.tubes().size(); tube++) {
            alone += Crossings.clashing(design, tube, other -> other != 2);
        }
        assertEquals(alone, Crossings.clashing(design, tube -> tube >= 1, other -> other != 2));
        assertTrue(alone >= 3, alone + " clashes: of the second with the first, the third and the fourth");
    }

    @Test
    void twoTubesCrossingSquarelyCrossOnceTheEarlierBehind() {
        Crossings met = of(line(2, 8, 30, 8), line(16, 2, 16, 14));
        assertEquals(1, met.crossings().size(), "one crossing");
        Crossing crossing = met.crossings().get(0);
        assertEquals(0, crossing.under(), "the earlier tube behind");
        assertEquals(1, crossing.over(), "the later in front");
        assertEquals(14, crossing.underAlong(), 1e-4, "14 pixels along the first");
        assertEquals(6, crossing.overAlong(), 1e-4, "6 along the second");
        assertEquals(Math.PI / 2, crossing.angle(), 1e-4, "at a right angle");
        assertEquals(List.of(), met.clashes(), "no glass pressed into glass further than a crossing presses it");
    }

    @Test
    void anEndRestingOnATubeTwoEndsMeetingAndASharpCornerNeitherCrossNorClash() {
        Crossings joint = of(line(4, 12, 28, 12), line(16, 12, 16, 2));
        assertEquals(List.of(), joint.crossings(), "a stem's end on its bar is no crossing");
        assertEquals(List.of(), joint.clashes(), "nor a clash");
        Crossings ends = of(line(4, 2, 16, 14), line(16, 14, 28, 2));
        assertEquals(List.of(), ends.crossings(), "two ends meeting");
        assertEquals(List.of(), ends.clashes(), "two ends meeting");
        Crossings vee = of(Tube.open(PINK, List.of(Point.sharp(4, 14), Point.sharp(8, 2), Point.sharp(12, 14))));
        assertEquals(List.of(), vee.clashes(), "a sharp corner as narrow as a V's");
    }

    @Test
    void tubesRunningAlongEachOtherClashUnlessTheirGlassOnlyTouches() {
        assertEquals(2, of(line(2, 8, 28, 8), line(2, 9, 28, 9)).clashes().size(), "a pixel apart, each pressed");
        assertEquals(List.of(), of(line(2, 8, 28, 8), line(2, 10, 28, 10)).clashes(), "two apart, glass touching");
        assertEquals(List.of(), of(line(2, 8, 28, 8), line(2, 9, 6, 9)).clashes(),
            "a pixel apart along no more than a crossing would take");
    }

    @Test
    void withoutItsClashesADesignCrossesAsItDoesWithThem() {
        Design shallow = Design.blank(2, 1).withTubes(List.of(line(2, 6, 30, 10), line(2, 10, 30, 6),
            line(16, 2, 16, 14)));
        Crossings whole = Crossings.of(shallow);
        Crossings crossed = Crossings.withoutClashes(shallow);
        assertEquals(3, whole.crossings().size(), "three crossings");
        assertEquals(2, whole.clashes().size(), "and the shallow one's two clashes");
        assertEquals(whole.crossings(), crossed.crossings(), "the same crossings");
        assertEquals(List.of(), crossed.clashes(), "and no clashes looked for");
    }

    @Test
    void aCrossingShallowerThanThirtyDegreesClashesAndASteeperOneDoesNot() {
        Crossings shallow = of(line(2, 6, 30, 10), line(2, 10, 30, 6));
        assertEquals(1, shallow.crossings().size(), "still a crossing");
        assertTrue(shallow.crossings().get(0).angle() < Crossings.SHALLOWEST, "of about 16 degrees");
        assertEquals(2, shallow.clashes().size(), "each pressed into the other too far");
        Crossings steep = of(line(4, 2, 16, 14), line(4, 14, 16, 2));
        assertEquals(1, steep.crossings().size(), "a crossing at a right angle");
        assertEquals(List.of(), steep.clashes(), "and no clash");
    }

    @Test
    void aTubeFoldedBackOnItselfClashesWithItselfAndOneCrossingItselfCrosses() {
        Crossings folded = of(Tube.open(PINK, List.of(Point.sharp(4, 8), Point.sharp(28, 8), Point.sharp(4, 9))));
        assertTrue(folded.clashesOf(0) > 0, "folded back a pixel from itself");
        Crossings looped = of(Tube.open(PINK, List.of(Point.sharp(4, 2), Point.sharp(20, 14), Point.sharp(20, 2),
            Point.sharp(4, 14))));
        assertEquals(1, looped.crossings().size(), "a tube crossing itself once");
        assertEquals(0, looped.crossings().get(0).under(), "its own");
        assertTrue(looped.crossings().get(0).underAlong() < looped.crossings().get(0).overAlong(),
            "its earlier pass behind");
        assertEquals(List.of(), looped.clashes(), "steeply enough");
    }

    @Test
    void aClosedLoopsSeamIsNoCrossing() {
        Crossings loop = of(Tube.loop(PINK, List.of(Point.sharp(4, 2), Point.sharp(28, 2), Point.sharp(16, 14))));
        assertEquals(List.of(), loop.crossings());
        assertEquals(List.of(), loop.clashes());
    }

    @Test
    void theTemplatesHaveNoClashes() {
        for (Templates.Template template : Templates.NAMED) {
            assertEquals(List.of(), Crossings.of(template.design()).clashes(), template.id());
        }
    }
}
