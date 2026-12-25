package dev.neonart.light.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.effects.rules.Animation;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/**
 * A picture of a sign's glow is whole while its kind's lights don't show and keeps KEEP of itself once they all do: the
 * lights of its color, effect and timing, and of its tube where the effect runs along one.
 */
class HaloSharesTest {
    private static final int PINK = 0xFF2D95;
    private static final int BLUE = 0x2D6BFF;
    private static final Animation BLINK = Animation.of(Effect.BLINK);
    private static final Animation CHASE = Animation.of(Effect.CHASE);

    @Test
    void aHaloIsWholeWhileItsLightDoesNotShowAndKeepsSomeOfItselfOnceItDoes() {
        assertTrue(HaloShares.KEEP > 0 && HaloShares.KEEP < 1, "some of the halo kept, not all: " + HaloShares.KEEP);
        assertEquals(1, HaloShares.strength(0), 1e-6);
        assertEquals(HaloShares.KEEP, HaloShares.strength(1), 1e-6);
        assertEquals((1 + HaloShares.KEEP) / 2, HaloShares.strength(0.5F), 1e-6);
    }

    /** Two pink bars two blocks apart, one's light shown and the other's not: their one picture's half shows. */
    @Test
    void aKindShowsAsMuchAsItsLightsDoOnTheWhole() {
        List<LightFit.Segment> lights = DetailLevels.of(Design.blank(2, 3).withTubes(List.of(bar(0, PINK),
            bar(38, PINK)))).at(SignDetail.MOST);
        assertEquals(2, lights.stream().filter(Objects::nonNull).count());
        assertEquals(0.5F, HaloShares.shown(lights, PINK, Animation.STEADY, 0, stretch -> stretch == 0 ? 1 : 0));
    }

    /** Bars of one kind each: each shows as its own light does, none as another's. */
    @Test
    void aKindShowsAsItsOwnLightsDo() {
        Animation later = new Animation(Effect.BLINK, new Timing(Timing.STEPS / 2, Speed.NORMAL));
        List<Tube> tubes = List.of(bar(0, PINK), bar(4, 0xFFE6C4), bar(8, BLUE),
            bar(12, PINK).withEffect(Effect.BLINK),
            bar(16, PINK).withEffect(Effect.BLINK).withTiming(later.timing()), bar(20, PINK).withEffect(Effect.CHASE),
            bar(24, PINK).withEffect(Effect.CHASE));
        List<LightFit.Segment> lights = DetailLevels.of(Design.blank(2, 2).withTubes(tubes)).at(SignDetail.MOST);
        // Each light shows as much as its tube's place among them, in tenths.
        assertEquals(2, shown(lights, tubes, 2) * 10, 1e-6, "blue alone");
        assertEquals(3, shown(lights, tubes, 3) * 10, 1e-6, "blinking alone");
        assertEquals(4, shown(lights, tubes, 4) * 10, 1e-6, "blinking half a cycle later");
        assertEquals(5, shown(lights, tubes, 5) * 10, 1e-6, "chasing, by its tube");
        assertEquals(6, shown(lights, tubes, 6) * 10, 1e-6, "the other chasing one");
        assertEquals(0, HaloShares.shown(lights, BLUE, BLINK, 2, stretch -> 1), "no light of the kind");
        assertEquals(0, HaloShares.shown(lights, PINK, CHASE, 0, stretch -> 1), "none of the tube");
    }

    /** Every template's pictures have a light of their kind at the finest detail, but Cocktails' past its eight. */
    @Test
    void aTemplatesPicturesHaveLightsOfTheirKind() {
        for (Templates.Template template : Templates.NAMED) {
            TubeMesh mesh = TubeMesh.of(template.design());
            List<LightFit.Segment> lights = DetailLevels.of(template.design()).at(SignDetail.MOST);
            long without = mesh.picturedGlow().pictures().stream().filter(picture -> HaloShares.shown(lights,
                picture.color(), mesh.animations().get(picture.tube()), picture.tube(), stretch -> 1) != 1).count();
            assertEquals(template.id().equals("cocktails") ? 7 : 0, without, template.id());
        }
    }

    // How much of a tube's kind's lights shows, each light showing a tenth for each place its tube has.
    private static float shown(List<LightFit.Segment> lights, List<Tube> tubes, int tube) {
        return HaloShares.shown(lights, tubes.get(tube).color(), Animation.of(tubes.get(tube)), tube,
            stretch -> lights.get(stretch).stretch().tube() / 10.0);
    }

    private static Tube bar(int up, int color) {
        return Tube.open(color, List.of(Point.sharp(4, 2 + up), Point.sharp(28, 2 + up)));
    }
}
