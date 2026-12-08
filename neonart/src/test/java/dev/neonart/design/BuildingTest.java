package dev.neonart.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;

/** Work done for a design off the thread asking: what was done before kept until it lands, none done twice. */
class BuildingTest {
    private static final Design BAR = Design.blank(2, 1).withTube(Tube.open(0xFF2D95, List.of(Point.sharp(4, 8),
        Point.sharp(28, 8))));
    private static final Design OTHER = Design.blank(1, 1);

    /** An executor that runs what it is given only when told to, as a background worker gets to it. */
    private static final class Later implements Executor {
        private final List<Runnable> waiting = new ArrayList<>();

        @Override
        public void execute(Runnable task) {
            waiting.add(task);
        }

        void runAll() {
            List<Runnable> now = List.copyOf(waiting);
            waiting.clear();
            now.forEach(Runnable::run);
        }
    }

    @Test
    void nothingIsThereUntilTheWorkLands() {
        Later later = new Later();
        Building<String> building = Building.of(null, BAR, design -> "bar", later, "test");
        assertNull(building.latest(), "nothing done yet");
        later.runAll();
        assertEquals("bar", building.latest());
    }

    @Test
    void whatWasDoneBeforeIsKeptUntilTheNewWorkLands() {
        Later later = new Later();
        Building<String> first = Building.of(null, BAR, design -> "bar", later, "test");
        later.runAll();
        Building<String> next = Building.of(first, OTHER, design -> "other", later, "test");
        assertEquals("bar", next.latest(), "the bar's until the other lands");
        later.runAll();
        assertEquals("other", next.latest());
    }

    /** Work done again another way for the same design keeps what was done until it lands, then is kept itself. */
    @Test
    void workDoneAgainKeepsWhatWasDoneUntilItLands() {
        Later later = new Later();
        Building<String> first = Building.of(null, BAR, design -> "fine", later, "test");
        later.runAll();
        Building<String> again = Building.redo(first, design -> "coarse", later, "test");
        assertEquals("fine", again.latest(), "the fine one until the coarse lands");
        later.runAll();
        assertEquals("coarse", again.latest());
        assertSame(again.work(), Building.of(again, BAR, design -> "fine", later, "test").work(),
            "asked again for the design, the work done again is kept");
    }

    /** What was done before is let go once the new work has landed, as the design is next asked for. */
    @Test
    void whatWasDoneBeforeIsLetGoOnceTheWorkLands() {
        Later later = new Later();
        Building<String> first = Building.of(null, BAR, design -> "bar", later, "test");
        later.runAll();
        Building<String> next = Building.of(first, OTHER, design -> "other", later, "test");
        assertEquals("bar", Building.of(next, OTHER, design -> "again", later, "test").before(), "kept until it lands");
        later.runAll();
        Building<String> landed = Building.of(next, OTHER, design -> "again", later, "test");
        assertNull(landed.before(), "let go");
        assertEquals("other", landed.latest());
        assertSame(landed, Building.of(landed, OTHER, design -> "again", later, "test"), "nothing more to let go");
    }

    /** The same design, or an equal one sent again, keeps the work in hand: begun once, held for the design now. */
    @Test
    void anEqualDesignKeepsTheWorkInHand() {
        Later later = new Later();
        int[] begun = {0};
        Building<String> first = Building.of(null, BAR, design -> "bar" + ++begun[0], later, "test");
        assertSame(first, Building.of(first, BAR, design -> "again", later, "test"));
        Design sentAgain = Design.blank(2, 1).withTubes(BAR.tubes());
        Building<String> kept = Building.of(first, sentAgain, design -> "again", later, "test");
        later.runAll();
        assertSame(sentAgain, kept.design(), "held for the design sent now");
        assertSame(first.work(), kept.work());
        assertEquals("bar1", kept.latest());
        assertEquals(1, begun[0], "begun once");
    }

    @Test
    void workThatFailsLeavesWhatWasDoneBefore() {
        Later later = new Later();
        Building<String> first = Building.of(null, BAR, design -> "bar", later, "test");
        later.runAll();
        Building<String> failing = Building.of(first, OTHER, design -> {
            throw new IllegalStateException("on purpose");
        }, later, "test");
        later.runAll();
        assertEquals("bar", failing.latest());
    }
}
