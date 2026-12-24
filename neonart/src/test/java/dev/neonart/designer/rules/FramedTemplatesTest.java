package dev.neonart.designer.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.shapes.rules.Frames;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubeMesh;
import dev.neonart.tube.rules.TubeMesh.Layer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The templates framed in every style as the editor frames them, drawn at their finest, as a frame's quads and glow are
 * budgeted for: a crowded sign's wave never drawn along its points alone, as a zigzag.
 */
class FramedTemplatesTest {
    private static final int PINK = 0xFF5CB4;
    private static final int BLUE = 0x2E6BFF;

    /**
     * The templates with a frame of their own, Open, Shop Frame and the lever pair, framed in every style and glass,
     * steady pink and in their own first tube's look: their border taken away for the frame, each frame that fits is
     * drawn at the finest sampling, its glow's cells a pixel apart. Only Double and Wavy are refused, on Open, the
     * one's inner loop running through the word, the other's troughs along its letters.
     */
    @Test
    void theTemplatesFramedAlreadyHaveTheirFrameReplaced() {
        List<String> refused = new ArrayList<>();
        int laid = 0;
        for (Framed each : framed(design -> new Framing(design).found().isPresent())) {
            if (each.framing().fit(each.style(), each.look()) != Fit.SET) {
                refused.add(each.name());
                continue;
            }
            Design framed = each.framing().framed(each.style(), each.look());
            int frame = Frames.laid(each.style(), framed.width(), framed.height(), each.look().color(),
                each.look().thickness()).size();
            assertEquals(each.framing().unframed().tubes().size() + frame, framed.tubes().size(),
                each.name() + ": its border taken away");
            assertFinest(framed, each.name());
            laid++;
        }
        assertEquals(180, laid, "4 templates, 2 looks, 8 styles and 3 glasses, but Double and Wavy on Open: "
            + refused);
        assertTrue(refused.stream().allMatch(name -> name.startsWith("open DOUBLE") || name.startsWith("open WAVY")),
            refused::toString);
    }

    /**
     * Every template framed in every style and glass, steady pink and in its first tube's look, as the editor frames
     * it: each frame that fits drawn at the finest sampling, its glow a pixel apart, the crowded 2 × 2 and 3 × 1 signs
     * and the many-colored barber pole too. The food signs fill their boards, so nearly every frame clashes there.
     */
    @Test
    void everyTemplateThatTakesAFrameIsDrawnAtItsFinest() {
        List<Framed> fitting = framed(design -> true).stream()
            .filter(each -> each.framing().fit(each.style(), each.look()) == Fit.SET).toList();
        fitting.forEach(each -> assertFinest(each.framing().framed(each.style(), each.look()), each.name()));
        assertEquals(392, fitting.size(), "of 816: none on the beer, cocktail and pizza signs, a few on the barber "
            + "pole, coffee, heart and the Cocktails sign");
    }

    /**
     * The largest signs, a line lettered across 8 × 3 and across 6 × 4, framed in every style and glass, in the
     * letters' blue and in pink: past 16 blocks the tubes' cap leaves a frame no allowance of its own, and still every
     * frame fits and is drawn at the finest, its glow a pixel apart.
     */
    @Test
    void theLargestLetteredSignsFramedInEveryStyleAreDrawnAtTheirFinest() {
        List<Framing.Look> looks = Stream.of(BLUE, PINK)
            .map(color -> new Framing.Look(color, Thickness.REGULAR, Effect.STEADY, Timing.NONE)).toList();
        List<Framed> all = Stream.of(lettered(8, 3, "NEON ART", 20), lettered(6, 4, "OPEN", 32))
            .flatMap(design -> framed(design.width() + "x" + design.height(), new Framing(design), looks)).toList();
        for (Framed each : all) {
            assertEquals(Fit.SET, each.framing().fit(each.style(), each.look()), each.name());
            assertFinest(each.framing().framed(each.style(), each.look()), each.name());
        }
        assertEquals(96, all.size(), "2 signs, 2 colors, 8 styles and 3 glasses");
    }

    /** A template to frame, named with the style, glass and effect it is framed in. */
    private record Framed(String name, Framing framing, Frames.Style style, Framing.Look look) {
    }

    // Every style in every glass, in each look, round each template a test picks by its design.
    private static List<Framed> framed(Predicate<Design> picked) {
        return Templates.NAMED.stream().filter(template -> picked.test(template.design())).flatMap(template ->
            framed(template.id(), new Framing(template.design()), looks(template.design()))).toList();
    }

    // Every style in every glass, in each look given, round a design, named.
    private static Stream<Framed> framed(String name, Framing framing, List<Framing.Look> looks) {
        return looks.stream().flatMap(look -> Arrays.stream(Frames.Style.values())
            .flatMap(style -> Arrays.stream(Thickness.values()).map(thickness -> new Framed(name + " " + style + " "
                + thickness + " " + Integer.toHexString(look.color()) + " " + look.effect(), framing, style,
                new Framing.Look(look.color(), thickness, look.effect(), look.timing())))));
    }

    // A line set in bold capitals, so many pixels high, in blue, in the middle of a blank sign of a size.
    private static Design lettered(int width, int height, String line, int size) {
        Design blank = Design.blank(width, height);
        Lettering.Bounds box = Lettering.bounds(Lettering.Style.TUBE, line, size, 0, 0).orElseThrow();
        int x = (blank.pixelsAcross() - box.left() - box.right()) / 2;
        int y = (blank.pixelsUp() - box.bottom() - box.top()) / 2;
        return blank.withTubes(Lettering.set(Lettering.Style.TUBE, blank, line, size, x, y, BLUE, Thickness.BOLD));
    }

    // Steady pink in regular glass, and the design's first tube's look.
    private static List<Framing.Look> looks(Design design) {
        return List.of(new Framing.Look(PINK, Thickness.REGULAR, Effect.STEADY, Timing.NONE),
            Framing.Look.of(design.tubes().get(0)));
    }

    // A design drawn as finely as with no budget at all, its glow's cells a pixel apart.
    private static void assertFinest(Design framed, String name) {
        TubeMesh mesh = TubeMesh.of(framed);
        TubeMesh free = TubeMesh.of(framed, Integer.MAX_VALUE);
        assertEquals(quads(free), quads(mesh), name + ": its tubes sampled at the finest");
        assertTrue(mesh.picturedGlow().pictures().stream().allMatch(picture -> picture.step() == 1),
            name + ": its glow a pixel apart");
    }

    // How many quads a mesh's tubes take, their solid core and their glass.
    private static int quads(TubeMesh mesh) {
        return mesh.layer(Layer.SOLID).count() + mesh.layer(Layer.GLASS).count();
    }
}
