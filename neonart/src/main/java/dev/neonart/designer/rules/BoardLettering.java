package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Numbers;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * The text typed for the text tool as it stands on an editor's board (docs/backlog/22-lettering.md): where it is held
 * on the grid, which way it doesn't fit, what setting it comes to, and how it shows meanwhile, in the editor's line
 * and the next tube's look. It changes nothing: {@link Editor#lettered} sets the text.
 */
record BoardLettering(Editor editor) {
    // The line the text tool sets, which holds the text typed, its font and its letters' height.
    private Line line() {
        return editor.line();
    }

    /**
     * Where the text typed on the board has its first line's top left, asked for at a point, worked out afresh from
     * the point, the text and its look: moved across by as little as keeps that corner the next tube's reach in from
     * the grid's sides, and up or down by as little as keeps all of it within the grid, that reach in from its top and
     * bottom: the key points of what is typed, its descenders and its marks above the capitals among them, with the
     * capitals of the lines from the first typed on, or the caret's where it is on a blank line above, to the last
     * line, as many of the lines after the last typed on, new lines not yet typed on, given up from the bottom as don't
     * fit, then the caret's blank lines above from the top; else what is typed alone. With nothing typed, the caret's
     * line counts as typed on. So the caret's line shows on the grid where there's room for it with what is typed, and
     * moving the caret moves text only onto a blank line before it, by a line where the one after it gives way. Text
     * taller than the grid hangs from its top, though never above where the grid's top would move its corner off the
     * grid. The caret is on a row of the text, counted from the first.
     */
    Point place(Point at, int caretRow) {
        Design design = editor.design();
        int inset = editor.thickness().reach();
        int left = Math.min(inset, design.pixelsAcross());
        int x = Numbers.clamp(at.x(), left, Math.max(left, design.pixelsAcross() - inset));
        int[] span = span(new Point(x, at.y(), at.sharp()), caretRow);
        return new Point(x, Math.max(0, at.y() + heldUp(span[0], span[1], design.pixelsUp(), inset)), at.sharp());
    }

    /**
     * Which way the text typed on the board doesn't fit the grid, for text that doesn't, by the key points typed: a
     * line's alone reaching further up and down than the grid, the lines' together, or else, as a place moves what is
     * typed onto the grid wherever its key points fit and never across, a line running off its side.
     */
    Editor.OffGrid offGrid() {
        int most = editor.design().pixelsUp();
        boolean letters = Typing.of(line().text()).lines().stream().filter(one -> !one.isBlank())
            .anyMatch(one -> editor.writing(one).letteringBox(Point.sharp(0, 0)).filter(box -> tall(box) > most)
                .isPresent());
        boolean lines = box(Point.sharp(0, 0)).filter(box -> tall(box) > most).isPresent();
        return letters ? Editor.OffGrid.LETTERS : lines ? Editor.OffGrid.LINES : Editor.OffGrid.SIDE;
    }

    /**
     * Whether even the line's shortest letters stand taller than the grid at its height, so no letter typed would set:
     * a capital in the Tube style, which has capitals alone, and an n in Script, its lowercase without ascender or
     * descender. Asked before anything is typed, as the caret shows.
     */
    boolean lettersTooTall() {
        return tallAt(shortest(), line().height()) > editor.design().pixelsUp();
    }

    /**
     * Where even the line's shortest letters stand taller than the grid ({@link #lettersTooTall}), the largest height a
     * line is set at, under the line's and down to its style's smallest, at which they don't; none where they fit
     * already, or at no height. So a click fits only what the hint would tell of: Script's capitals, taller than its n,
     * are refused as they are typed where its n fits.
     */
    OptionalInt fittingHeight() {
        int most = editor.design().pixelsUp();
        int height = line().height();
        if (tallAt(shortest(), height) <= most) {
            return OptionalInt.empty();
        }
        return Lettering.HEIGHTS.stream().mapToInt(Integer::intValue)
            .filter(each -> each < height && each >= line().style().smallest() && tallAt(shortest(), each) <= most)
            .max();
    }

    // The line's style's shortest letter: a capital in the Tube style, an n in Script.
    private String shortest() {
        return line().style() == Lettering.Style.SCRIPT ? "n" : "N";
    }

    // How tall a letter stands, its key points, set at a height in the line's style.
    private int tallAt(String letter, int height) {
        return Lettering.bounds(line().style(), letter, height, 0, 0).map(BoardLettering::tall).orElse(height);
    }

    // How tall a box is.
    private static int tall(Lettering.Bounds box) {
        return box.top() - box.bottom();
    }

    // How low and how high the text typed reaches as kept on the grid, its first line's top left at a point and its
    // caret on a row: the key points typed, with the capitals of the lines from the first typed on, or the caret's
    // above it, to the last, those after the last typed on given up from the bottom as don't fit, then the caret's
    // above from the top; else the key points alone. With nothing typed, the caret's line counts as typed on.
    private int[] span(Point at, int caretRow) {
        List<String> lines = Typing.of(line().text()).lines();
        int caret = Numbers.clamp(caretRow, 0, lines.size() - 1);
        int[] typed = IntStream.range(0, lines.size()).filter(row -> !lines.get(row).isBlank()).toArray();
        int first = typed.length == 0 ? caret : typed[0];
        int last = typed.length == 0 ? caret : typed[typed.length - 1];
        Optional<Lettering.Bounds> box = box(at);
        int from = Math.min(first, caret);
        int to = lines.size() - 1;
        while (true) {
            int[] span = capitals(at, from, to, box);
            if (span[1] - span[0] <= editor.design().pixelsUp()) {
                return span;
            }
            if (to > last) {
                to--;
            } else if (from < first) {
                from++;
            } else {
                return box.map(reached -> new int[] {reached.bottom(), reached.top()}).orElse(span);
            }
        }
    }

    // How low and how high the key points typed reach with the capitals of the lines from one to another, the first
    // line's top left at a point.
    private int[] capitals(Point at, int from, int to, Optional<Lettering.Bounds> box) {
        int low = lineTop(at, to) - line().height();
        int high = lineTop(at, from);
        return box.map(reached -> new int[] {Math.min(low, reached.bottom()), Math.max(high, reached.top())})
            .orElse(new int[] {low, high});
    }

    // How far a span from low to high moves up or down to lie an inset in from 0 and the most: by as little as brings
    // it there, onto the grid alone where it is too tall for the inset, its top to the most where it is taller still.
    private static int heldUp(int low, int high, int most, int inset) {
        if (high - low > most) {
            return most - high;
        }
        int keep = high - low <= most - 2 * inset ? inset : 0;
        return low < keep ? keep - low : Math.min(0, most - keep - high);
    }

    /**
     * The design as the board shows it while text is typed with its first line's top left at a point: with the text
     * set as {@link Editor#lettered} sets it, but steady, as an effect starts only once it is; where it doesn't set
     * there, as it is, the text drawn unlit over it ({@link #tubes}).
     */
    Design shown(Point at) {
        Design before = editor.design();
        Setting setting = setting(at, Effect.STEADY, Timing.NONE);
        List<Tube> tubes = new ArrayList<>(before.tubes());
        tubes.addAll(setting.tubes());
        boolean sets = setting.fit() == Fit.SET && !Editor.pressesInto(before.withTubes(tubes), before.tubes().size());
        return sets ? before.withTubes(tubes) : before;
    }

    /**
     * The tubes of the text typed, its first line's top left at a point, in the next tube's look, whether they set or
     * not, as a board draws them unlit where they don't: a glyph reaching left of the grid or below it left out.
     */
    List<Tube> tubes(Point at) {
        List<String> lines = Typing.of(line().text()).lines();
        return IntStream.range(0, lines.size())
            .mapToObj(row -> Lettering.drawn(line().style(), lines.get(row), line().height(), at.x(), lineTop(at, row),
                editor.color(), editor.thickness()))
            .flatMap(List::stream)
            .toList();
    }

    /**
     * The box the key points of the text typed reach, its first line's top left at a point: none for nothing typed but
     * spaces. It may reach off the grid.
     */
    public Optional<Lettering.Bounds> box(Point at) {
        List<String> lines = Typing.of(line().text()).lines();
        return IntStream.range(0, lines.size())
            .mapToObj(row -> Lettering.bounds(line().style(), lines.get(row), line().height(), at.x(),
                lineTop(at, row)))
            .flatMap(Optional::stream)
            .reduce((one, other) -> new Lettering.Bounds(Math.min(one.left(), other.left()), Math.min(one.bottom(),
                other.bottom()), Math.max(one.right(), other.right()), Math.max(one.top(), other.top())));
    }

    // What setting the text typed comes to, its first line's top left at a point, in an effect and timing: the first
    // refusal of a line not blank, each counted in the limits after the lines above it, with no tubes; or set, with
    // every line's tubes; or empty, with none, where every line is blank.
    Setting setting(Point at, Effect in, Timing timed) {
        Design onto = editor.design();
        List<Tube> set = new ArrayList<>();
        List<String> lines = Typing.of(line().text()).lines();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            Fit fit = Lettering.fit(line().style(), onto, lines.get(i), line().height(), at.x(), lineTop(at, i));
            if (fit != Fit.SET) {
                return new Setting(fit, List.of());
            }
            List<Tube> one = Lettering.set(line().style(), onto, lines.get(i), line().height(), at.x(), lineTop(at, i),
                editor.color(), editor.thickness()).stream().map(tube -> tube.withEffect(in).withTiming(timed))
                .toList();
            set.addAll(one);
            List<Tube> more = new ArrayList<>(onto.tubes());
            more.addAll(one);
            onto = onto.withTubes(more);
        }
        return new Setting(set.isEmpty() ? Fit.EMPTY : Fit.SET, set);
    }

    // Where a line of the text typed has its top, counted from the first, whose top left is at a point.
    private int lineTop(Point at, int row) {
        return at.y() - row * Lettering.leading(line().style(), line().height());
    }

    /** What setting the text typed comes to, and its tubes where it sets. */
    record Setting(Fit fit, List<Tube> tubes) {
    }
}
