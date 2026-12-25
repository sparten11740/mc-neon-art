package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.templates.rules.Templates;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** A street's signs' detail, set together so their lights in sight fit the cap. */
class StreetDetailTest {
    private static final int CAP = 256;
    private static final List<DetailLevels> LEVELS = Templates.ALL.stream().map(DetailLevels::of).toList();
    private static final DetailLevels HELLO = LEVELS.get(4);

    /** A sign so many blocks off, in sight or not. */
    private static final class Hung implements SignDetail.Group<Integer> {
        private final DetailLevels levels;
        private final SignDetail<Integer> detail;
        private double blocks;
        private boolean inSight = true;
        private int lights;

        Hung(DetailLevels levels, double blocks, StreetDetail street) {
            this.levels = levels;
            this.blocks = blocks;
            detail = new SignDetail<>(this, (stretches, stretch) -> levels.fitted(stretches, stretch) == null ? null
                : stretch, street.fewest(levels, blocks), 0);
        }

        @Override
        public boolean inSight(int key) {
            return inSight;
        }

        @Override
        public void set(Map<Integer, Integer> set) {
            lights = set.size();
        }
    }

    /** A street of signs on both sides, every one of the templates in turn, before the camera. */
    private static final class Street {
        private final List<Hung> signs;
        private final StreetDetail detail = new StreetDetail();
        private int cap = CAP;
        private long now;

        Street(int count) {
            signs = new ArrayList<>(IntStream.range(0, count)
                .mapToObj(sign -> new Hung(LEVELS.get(sign * 7 % LEVELS.size()), 10 + 3 * (sign / 2), detail))
                .toList());
        }

        // So many client ticks; how many times a sign changed its lights meanwhile.
        int pass(int ticks) {
            int changes = 0;
            for (long until = now + ticks; now < until;) {
                now++;
                signs.forEach(sign -> sign.detail.tick());
                changes += now % 10 == 0 ? check() : 0;
            }
            return changes;
        }

        private int check() {
            List<Integer> before = details();
            detail.check(signs.stream().map(sign -> new StreetDetail.Sign(sign.detail, sign.levels, sign.blocks))
                .toList(), cap, now);
            List<Integer> after = details();
            return (int) IntStream.range(0, signs.size()).filter(sign -> !before.get(sign).equals(after.get(sign)))
                .count();
        }

        List<Integer> details() {
            return signs.stream().map(sign -> sign.detail.stretches()).toList();
        }

        int lights() {
            return signs.stream().mapToInt(sign -> sign.inSight ? sign.lights : 0).sum();
        }
    }

    /** While there is room for all, every sign casts all its lights, however far off. */
    @Test
    void signsWithRoomCastAllTheirLights() {
        Street street = new Street(24);
        street.signs.forEach(sign -> sign.blocks += 200);
        assertEquals(0, street.pass(1000));
        assertEquals(street.signs.stream().mapToInt(sign -> sign.levels.lights(SignDetail.MOST)).sum(),
            street.lights());
    }

    /**
     * A street past the cap turns once to as many lights as fit it, but for a few, and changes no more: whole near by,
     * fewer far off.
     */
    @Test
    void aCrowdedStreetFitsAtOnceAndHolds() {
        for (int count : new int[] {40, 66, 132}) {
            Street street = new Street(count);
            street.pass(60);
            assertEquals(0, street.pass(4000), count + " signs");
            assertTrue(street.lights() <= CAP - 16 && street.lights() > CAP - 32, street.lights() + " lights");
            assertEquals(SignDetail.MOST, street.details().get(0), "the nearest whole");
            assertTrue(street.details().stream().anyMatch(lights -> lights < SignDetail.MOST));
        }
    }

    /** Under Luminel's lowest cap, 8, a sign alone still casts all its lights. */
    @Test
    void aSignAloneCastsAllItsLightsUnderTheLowestCap() {
        Street street = new Street(0);
        street.signs.add(new Hung(HELLO, 10, street.detail));
        street.cap = SignDetail.MOST;
        assertEquals(0, street.pass(200));
        assertEquals(SignDetail.MOST, street.lights());
    }

    /** Of signs alike, none casts fewer lights than one farther off. */
    @Test
    void theFarthestOfSignsAlikeTurnFirst() {
        Street street = new Street(0);
        IntStream.range(0, 60).forEach(sign -> street.signs.add(new Hung(HELLO, 5 + 3 * sign, street.detail)));
        street.pass(200);
        List<Integer> details = street.details();
        assertEquals(details.stream().sorted(Comparator.reverseOrder()).toList(), details);
        assertTrue(details.get(0) > details.get(59));
    }

    /** With more signs than the cap has room for, the ones near by stay whole, and the cap is left to cut the rest. */
    @Test
    void nearSignsStayWholeHoweverManyThereAre() {
        Street street = new Street(0);
        IntStream.range(0, 400).forEach(sign -> street.signs.add(new Hung(HELLO, 5 + 3 * sign, street.detail)));
        street.pass(200);
        assertEquals(SignDetail.MOST, street.details().get(0));
        assertEquals(1, street.details().get(399));
        assertEquals(1, street.detail.fewest(HELLO, 1000), "and a sign newly hung far off");
        assertEquals(SignDetail.MOST, new StreetDetail().fewest(HELLO, 1000), "unlike on an empty street");
    }

    /** A glance away from half a crowded street, or all of it, and back, changes nothing. */
    @Test
    void aGlanceAwayChangesNothing() {
        Street street = new Street(66);
        street.pass(200);
        for (int left : new int[] {33, 0}) {
            street.signs.subList(left, 66).forEach(sign -> sign.inSight = false);
            assertEquals(0, street.pass(80), left + " signs left in sight");
            street.signs.forEach(sign -> sign.inSight = true);
            assertEquals(0, street.pass(400));
        }
    }

    /** Looking away for longer the signs left in sight get more lights, and turned back to the street fits at once. */
    @Test
    void aStreetLeftIsFoundFitting() {
        Street street = new Street(66);
        street.pass(200);
        street.signs.subList(33, 66).forEach(sign -> sign.inSight = false);
        assertTrue(street.pass(400) > 0);
        street.signs.forEach(sign -> sign.inSight = true);
        street.pass(40);
        assertTrue(street.lights() <= CAP, street.lights() + " lights");
    }

    /** A sign turned to fewer lights turns back only a quarter nearer, so walking back and forth changes nothing. */
    @Test
    void aSignTurnsBackOnlyAQuarterNearer() {
        Street street = new Street(66);
        street.pass(200);
        double nearer = 1.1;
        for (int walk = 0; walk < 10; walk++) {
            double by = walk % 2 == 0 ? nearer : 1 / nearer;
            street.signs.forEach(sign -> sign.blocks /= by);
            int changes = street.pass(40);
            assertTrue(walk == 0 || changes == 0, changes + " changes");
        }
    }

    /** A cap lowered merges at once, and raised gives the lights back after 5 seconds. */
    @Test
    void aStreetFollowsTheCap() {
        Street street = new Street(66);
        street.pass(200);
        street.cap = 128;
        street.pass(60);
        assertTrue(street.lights() <= 128, street.lights() + " lights");
        street.cap = CAP;
        assertEquals(0, street.pass(80));
        street.pass(60);
        assertTrue(street.lights() > 192, street.lights() + " lights");
    }
}
