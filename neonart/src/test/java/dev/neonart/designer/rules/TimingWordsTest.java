package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** A delay named as its share of the cycle in lowest terms; a timing reported as its delay and speed. */
class TimingWordsTest {
    @Test
    void aDelayIsItsShareOfTheCycleInLowestTerms() {
        assertEquals(List.of("0", "1/12", "1/6", "1/4", "1/3", "5/12", "1/2", "7/12", "2/3", "3/4", "5/6", "11/12"),
            IntStream.range(0, 12).mapToObj(TimingWords::share).toList());
    }

    @Test
    void aTimingIsReportedAsItsDelayAndSpeed() {
        assertEquals(List.of("0:normal", "6:fast", "11:slow"), List.of(Timing.NONE, new Timing(6, Speed.FAST),
            new Timing(11, Speed.SLOW)).stream().map(TimingWords::reported).toList());
    }
}
