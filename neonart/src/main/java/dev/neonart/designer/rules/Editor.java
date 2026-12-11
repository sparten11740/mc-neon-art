package dev.neonart.designer.rules;

import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Line;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.shapes.rules.Shapes;
import dev.neonart.shapes.rules.Shapes.Box;
import dev.neonart.tube.rules.Crossings;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * What the designer holds: the design and its history, the tool in hand, the shape the shape tool places and the line
 * the text tool sets, the tube being drawn (its points so far, none while none is), the tube selected and any others
 * selected with it, and the look the next tube is drawn with, which the tube selected shows and, editing, takes when it
 * changes, with the others. Each action gives the
 * next state, leaving this one as it was; one the design or the limits do not allow gives this one back. So does one
 * that would press a tube's glass into another's, or its own, further than a crossing would ({@link Crossings}): a
 * point laid, a loop closed, a point dragged or switched, a shape placed or a line set; but a design that already
 * presses so can still be edited, so long as an edit presses no more. Every change to the design can be undone, and
 * only a whole tube is: the points of one being drawn are not kept until it is done.
 */
public record Editor(History history, Tool tool, Shape shape, Line line, List<Point> drawing, int selected,
    List<Integer> also, int color, Thickness thickness, Effect effect, Timing timing) {
    /** Which way text typed on the board doesn't fit the grid, where it doesn't ({@link #letteringOffGrid}). */
    public enum OffGrid {
        /** A line runs off the grid's side. */
        SIDE,
        /** The lines together reach further up and down than the grid. */
        LINES,
        /** A line alone reaches further up and down than the grid. */
        LETTERS
    }

    /** What a click on the grid does. */
    public enum Tool {
        /** Lays a tube's points, one by one. */
        DRAW,
        /** Selects a tube, drags its points and switches them between smooth and sharp. */
        EDIT,
        /** Places the shape in hand, filling a box dragged on the grid. */
        SHAPE,
        /** Sets the line in hand where the grid is clicked. */
        TEXT
    }

    /** The selection where no tube is selected. */
    public static final int NONE = -1;
    /** The pixels a point snaps to every so many of, unless snapped finely, to every one. */
    public static final int SNAP = 4;

    /**
     * An editor as given, the tubes selected with the one selected kept in order, none where none is selected. A color
     * off the palette is held only while Edit has the tube kept in it selected: otherwise the pen is pink, {@link
     * Palette#FIRST}, so no color the palette doesn't offer reaches a new tube.
     */
    public Editor {
        drawing = List.copyOf(drawing);
        int first = selected;
        also = first == NONE ? List.of() : also.stream().filter(tube -> tube != first).distinct().sorted().toList();
        color = Palette.has(color) || tool == Tool.EDIT && first != NONE ? color : Palette.FIRST;
    }

    /** An editor as given, no other tube selected with the one selected. */
    public Editor(History history, Tool tool, Shape shape, Line line, List<Point> drawing, int selected, int color,
        Thickness thickness, Effect effect, Timing timing) {
        this(history, tool, shape, line, drawing, selected, List.of(), color, thickness, effect, timing);
    }

    /** The tubes selected, the one selected and those with it, in the design's order; none where none is. */
    public List<Integer> chosen() {
        if (selected == NONE) {
            return List.of();
        }
        return IntStream.concat(IntStream.of(selected), also.stream().mapToInt(Integer::intValue)).sorted().boxed()
            .toList();
    }

    /**
     * An editor holding a design, drawing, nothing drawn or selected, the next tube warm white, regular and steady, a
     * rectangle the shape in hand and no line typed, its letters a block's 12 pixels of 16 high.
     */
    public static Editor of(Design design) {
        return new Editor(History.of(design), Tool.DRAW, Shape.RECTANGLE, Line.NONE, List.of(), NONE, Palette.FIRST,
            Thickness.REGULAR, Effect.STEADY, Timing.NONE);
    }

    /**
     * Another tool in hand: a tube being drawn finished first, as Enter would. Taking up Edit, the selected tube's look
     * becomes the next tube's, as selecting it does, since a look picked while drawing left that tube as it was.
     */
    public Editor using(Tool newTool) {
        Editor done = finished();
        Editor next = new Editor(done.history, newTool, done.shape, done.line, List.of(), done.selected, done.also,
            done.color, done.thickness, done.effect, done.timing);
        return newTool == Tool.EDIT && done.selected != NONE ? next.focusing(done.selected) : next;
    }

    /** The shape tool taken up, as {@link #using} takes it, with a shape in hand. */
    public Editor holding(Shape newShape) {
        Editor next = using(Tool.SHAPE);
        return new Editor(next.history, next.tool, newShape, next.line, next.drawing, next.selected, next.also,
            next.color, next.thickness, next.effect, next.timing);
    }

    /**
     * The shape in hand filling a box dragged on the grid, in the next tube's look, its last tube selected, given the
     * editor as the drag began: the drag's first shape a change of its own, each after it amending that one, so the
     * whole drag is undone at once. The box is held the next tube's reach in from the grid's edges, so no tube is cut
     * by one. A box too small for any of the shape's strokes leaves the design as the drag found it; one the limits
     * have no room for, or whose strokes would press into a tube already there, as the last that did not.
     */
    public Editor shaped(Box box, Editor dragFrom) {
        return shaped(box, dragFrom, true);
    }

    /**
     * Whether a shape's box is refused only for its glass pressing into a tube already there ({@link #shaped}), so the
     * designer can say why the shape stopped growing.
     */
    public boolean refusesShaping(Box box, Editor dragFrom) {
        return shaped(box, dragFrom, true) == this && shaped(box, dragFrom, false) != this;
    }

    // The shape's box placed, as shaped tells, minding where its glass would press, or not.
    private Editor shaped(Box box, Editor dragFrom, boolean minding) {
        Design grid = dragFrom.design();
        Box held = box.heldIn(grid.pixelsAcross(), grid.pixelsUp(), thickness.reach());
        List<Tube> placed = Shapes.filled(shape, held, color, thickness).stream()
            .map(tube -> tube.withEffect(effect).withTiming(timing)).toList();
        if (placed.isEmpty()) {
            return dragFrom;
        }
        Design before = dragFrom.design();
        int points = before.pointCount() + placed.stream().mapToInt(tube -> tube.points().size()).sum();
        if (before.tubes().size() + placed.size() > Limits.MAX_TUBES || points > Limits.MAX_POINTS) {
            return this;
        }
        List<Tube> tubes = new ArrayList<>(before.tubes());
        tubes.addAll(placed);
        Design changed = before.withTubes(tubes);
        if (minding && pressesInto(changed, before.tubes().size())) {
            return this;
        }
        History next = history != dragFrom.history() ? history.amended(changed) : history.then(changed);
        return new Editor(next, tool, shape, line, List.of(), tubes.size() - 1, from(before.tubes().size(), tubes),
            color, thickness, effect, timing);
    }

    /** The text typed for the text tool replaced, lines parted by a line break; the tool and all else kept. */
    public Editor writing(String text) {
        return new Editor(history, tool, shape, line.withText(text), drawing, selected, also, color, thickness,
            effect, timing);
    }

    /**
     * The text tool taken up, as {@link #using} takes it, with the letters so many pixels high: one of {@link
     * Lettering#HEIGHTS}, any other height leaving the editor as it was.
     */
    public Editor lettersHigh(int height) {
        if (!Lettering.HEIGHTS.contains(height)) {
            return this;
        }
        return lettering(line.withHeight(height));
    }

    /**
     * The text tool taken up, as {@link #using} takes it, with its lines set in a style, at the height last asked for
     * or the style's smallest where that is larger ({@link Line#height}); text typed on the board takes it at once.
     */
    public Editor inStyle(Lettering.Style style) {
        return lettering(line.inStyle(style));
    }

    // The text tool taken up with another line to set.
    private Editor lettering(Line next) {
        Editor taken = using(Tool.TEXT);
        return new Editor(taken.history, taken.tool, taken.shape, next, taken.drawing, taken.selected, taken.also,
            taken.color, taken.thickness, taken.effect, taken.timing);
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
    public Point letteringPlace(Point at, int caretRow) {
        Design design = design();
        int inset = thickness.reach();
        int left = Math.min(inset, design.pixelsAcross());
        int x = Math.clamp(at.x(), left, Math.max(left, design.pixelsAcross() - inset));
        int[] span = letteringSpan(new Point(x, at.y(), at.sharp()), caretRow);
        return new Point(x, Math.max(0, at.y() + heldUp(span[0], span[1], design.pixelsUp(), inset)), at.sharp());
    }

    /** As {@link #letteringPlace(Point, int)}, the caret on the last row, as typing on at the text's end puts it. */
    public Point letteringPlace(Point at) {
        return letteringPlace(at, Typing.of(line.text()).lines().size() - 1);
    }

    /**
     * Which way the text typed on the board doesn't fit the grid, for text that doesn't, by the key points typed: a
     * line's alone reaching further up and down than the grid, the lines' together, or else, as a place moves what is
     * typed onto the grid wherever its key points fit and never across, a line running off its side.
     */
    public OffGrid letteringOffGrid() {
        int most = design().pixelsUp();
        boolean letters = Typing.of(line.text()).lines().stream().filter(one -> !one.isBlank())
            .anyMatch(one -> writing(one).letteringBox(Point.sharp(0, 0)).filter(box -> tall(box) > most).isPresent());
        boolean lines = letteringBox(Point.sharp(0, 0)).filter(box -> tall(box) > most).isPresent();
        return letters ? OffGrid.LETTERS : lines ? OffGrid.LINES : OffGrid.SIDE;
    }

    // How tall a box is.
    private static int tall(Lettering.Bounds box) {
        return box.top() - box.bottom();
    }

    // How low and how high the text typed reaches as kept on the grid, its first line's top left at a point and its
    // caret on a row: the key points typed, with the capitals of the lines from the first typed on, or the caret's
    // above it, to the last, those after the last typed on given up from the bottom as don't fit, then the caret's
    // above from the top; else the key points alone. With nothing typed, the caret's line counts as typed on.
    private int[] letteringSpan(Point at, int caretRow) {
        List<String> lines = Typing.of(line.text()).lines();
        int caret = Math.clamp(caretRow, 0, lines.size() - 1);
        int[] typed = IntStream.range(0, lines.size()).filter(row -> !lines.get(row).isBlank()).toArray();
        int first = typed.length == 0 ? caret : typed[0];
        int last = typed.length == 0 ? caret : typed[typed.length - 1];
        Optional<Lettering.Bounds> box = letteringBox(at);
        int from = Math.min(first, caret);
        int to = lines.size() - 1;
        while (true) {
            int[] span = capitals(at, from, to, box);
            if (span[1] - span[0] <= design().pixelsUp()) {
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
        int low = lineTop(at, to) - line.height();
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
     * The text typed set, its first line's top left at a point and each next line {@link Lettering#leading} below, in
     * the next tube's look, its last tube selected: one change. Text that doesn't fit there, as {@link #letteringFit}
     * tells, leaves the editor as it was.
     */
    public Editor lettered(Point at) {
        Design before = design();
        Setting setting = setting(at, effect, timing);
        if (setting.fit() != Fit.SET) {
            return this;
        }
        List<Tube> tubes = new ArrayList<>(before.tubes());
        tubes.addAll(setting.tubes());
        Design changed = before.withTubes(tubes);
        if (pressesInto(changed, before.tubes().size())) {
            return this;
        }
        return new Editor(history.then(changed), tool, shape, line, List.of(), tubes.size() - 1,
            from(before.tubes().size(), tubes), color, thickness, effect, timing);
    }

    /**
     * Whether the text typed sets with its first line's top left at a point, as {@link #lettered} sets it there, or
     * why not: the first line refused, as {@link Lettering#fit} tells, the lines above it counted in the limits;
     * nothing to set where every line is blank; or its glass would press into a tube already there.
     */
    public Fit letteringFit(Point at) {
        Fit fit = setting(at, effect, timing).fit();
        return fit == Fit.SET && lettered(at) == this ? Fit.CLASHES : fit;
    }

    /**
     * The design as the board shows it while text is typed with its first line's top left at a point: with the text
     * set as {@link #lettered} sets it, but steady, as an effect starts only once it is; where it doesn't set there,
     * as it is, the text drawn unlit over it ({@link #typingTubes}).
     */
    public Design typingShown(Point at) {
        Design before = design();
        Setting setting = setting(at, Effect.STEADY, Timing.NONE);
        List<Tube> tubes = new ArrayList<>(before.tubes());
        tubes.addAll(setting.tubes());
        boolean sets = setting.fit() == Fit.SET && !pressesInto(before.withTubes(tubes), before.tubes().size());
        return sets ? before.withTubes(tubes) : before;
    }

    /**
     * The tubes of the text typed, its first line's top left at a point, in the next tube's look, whether they set or
     * not, as a board draws them unlit where they don't: a glyph reaching left of the grid or below it left out.
     */
    public List<Tube> typingTubes(Point at) {
        List<String> lines = Typing.of(line.text()).lines();
        return IntStream.range(0, lines.size())
            .mapToObj(row -> Lettering.drawn(line.style(), lines.get(row), line.height(), at.x(), lineTop(at, row),
                color, thickness))
            .flatMap(List::stream)
            .toList();
    }

    /**
     * The box the key points of the text typed reach, its first line's top left at a point: none for nothing typed but
     * spaces. It may reach off the grid.
     */
    public Optional<Lettering.Bounds> letteringBox(Point at) {
        List<String> lines = Typing.of(line.text()).lines();
        return IntStream.range(0, lines.size())
            .mapToObj(row -> Lettering.bounds(line.style(), lines.get(row), line.height(), at.x(), lineTop(at, row)))
            .flatMap(Optional::stream)
            .reduce((one, other) -> new Lettering.Bounds(Math.min(one.left(), other.left()), Math.min(one.bottom(),
                other.bottom()), Math.max(one.right(), other.right()), Math.max(one.top(), other.top())));
    }

    // What setting the text typed comes to, its first line's top left at a point, in an effect and timing: the first
    // refusal of a line not blank, each counted in the limits after the lines above it, with no tubes; or set, with
    // every line's tubes; or empty, with none, where every line is blank.
    private Setting setting(Point at, Effect in, Timing timed) {
        Design onto = design();
        List<Tube> set = new ArrayList<>();
        List<String> lines = Typing.of(line.text()).lines();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            Fit fit = Lettering.fit(line.style(), onto, lines.get(i), line.height(), at.x(), lineTop(at, i));
            if (fit != Fit.SET) {
                return new Setting(fit, List.of());
            }
            List<Tube> one = Lettering.set(line.style(), onto, lines.get(i), line.height(), at.x(), lineTop(at, i),
                color, thickness).stream().map(tube -> tube.withEffect(in).withTiming(timed)).toList();
            set.addAll(one);
            List<Tube> more = new ArrayList<>(onto.tubes());
            more.addAll(one);
            onto = onto.withTubes(more);
        }
        return new Setting(set.isEmpty() ? Fit.EMPTY : Fit.SET, set);
    }

    // Where a line of the text typed has its top, counted from the first, whose top left is at a point.
    private int lineTop(Point at, int row) {
        return at.y() - row * Lettering.leading(line.style(), line.height());
    }

    /** What setting the text typed comes to, and its tubes where it sets. */
    private record Setting(Fit fit, List<Tube> tubes) {
    }

    /** The design held now. */
    public Design design() {
        return history.now();
    }

    /** Whether a tube is being drawn. */
    public boolean isDrawing() {
        return !drawing.isEmpty();
    }

    /**
     * A point on a design's grid nearest a place on it, in pixels: on every {@link #SNAP}th pixel, or on every pixel
     * when fine, within the grid, sharp.
     */
    public static Point snapped(Design design, double x, double y, boolean fine) {
        int step = fine ? 1 : SNAP;
        return Point.sharp(onGrid(x, step, design.pixelsAcross()), onGrid(y, step, design.pixelsUp()));
    }

    private static int onGrid(double at, int step, int most) {
        return Math.max(0, Math.min(most, (int) Math.round(at / step) * step));
    }

    /**
     * The next point of the tube being drawn, or the first of a new one, which leaves the tube selected unselected: on
     * the first point of three or more, it closes the tube into a loop; on the last, or past the most a tube or the
     * design holds, it is not laid; the most a tube holds laid finishes it.
     */
    public Editor laid(Point point) {
        return laid(point, true);
    }

    /**
     * Whether a click at a point would lay nothing for the tube being drawn only because the tube, reaching it, would
     * press its glass into another tube's, or its own, further than a crossing would.
     */
    public boolean refusesReaching(Point next) {
        return isDrawing() && laid(next, true) == this && laid(next, false) != this;
    }

    // The next point laid, as laid tells, minding where the tube's glass would press, or not.
    private Editor laid(Point point, boolean minding) {
        if (!drawing.isEmpty() && samePlace(point, drawing.get(drawing.size() - 1))) {
            return this;
        }
        if (drawing.size() >= Limits.MIN_LOOP_POINTS && samePlace(point, drawing.get(0))) {
            Tube loop = new Tube(drawing, true, color, thickness, effect, timing);
            return minding && presses(loop) ? this : done(loop);
        }
        if (drawing.size() >= 2 && samePlace(point, drawing.get(0))) {
            return this;
        }
        List<Point> more = new ArrayList<>(drawing);
        more.add(point);
        if (design().pointCount() + more.size() > Limits.MAX_POINTS || design().tubes().size() >= Limits.MAX_TUBES) {
            return this;
        }
        boolean drawn = more.size() >= Limits.MIN_TUBE_POINTS;
        if (minding && drawn && presses(new Tube(more, false, color, thickness, effect, timing))) {
            return this;
        }
        Editor next = new Editor(history, tool, shape, line, more, drawing.isEmpty() ? NONE : selected, color,
            thickness, effect, timing);
        return more.size() == Limits.MAX_TUBE_POINTS ? next.finished() : next;
    }

    /**
     * The design as the designer shows it: with the tube being drawn in it, open, once it has two points, where the
     * design has room for it.
     */
    public Design shown() {
        if (drawing.size() < Limits.MIN_TUBE_POINTS) {
            return design();
        }
        Tube drawn = Tube.open(color, drawing).withThickness(thickness).withEffect(effect).withTiming(timing);
        return design().hasRoomFor(drawn) ? design().withTube(drawn) : design();
    }

    /**
     * The design as it would show once a click laid the next point of the tube being drawn at a point: the tube
     * reaching it, closed into a loop where the click would close it, or as it is where the click would lay nothing.
     */
    public Design shownReaching(Point next) {
        Editor after = laid(next);
        return after.isDrawing() ? after.shown() : after.design();
    }

    /** The tube being drawn finished open, where it has two points or more, selected; dropped where it has fewer. */
    public Editor finished() {
        if (drawing.size() < Limits.MIN_TUBE_POINTS) {
            return dropped();
        }
        return done(new Tube(drawing, false, color, thickness, effect, timing));
    }

    /** The tube being drawn dropped, the design as it was. */
    public Editor dropped() {
        return new Editor(history, tool, shape, line, List.of(), selected, also, color, thickness, effect, timing);
    }

    private Editor done(Tube tube) {
        if (!design().hasRoomFor(tube)) {
            return dropped();
        }
        Design drawn = design().withTube(tube);
        return new Editor(history.then(drawn), tool, shape, line, List.of(), drawn.tubes().size() - 1, color,
            thickness, effect, timing);
    }

    /** A tube selected, its look now the next tube's; none where the index is no tube's. Drops a tube being drawn. */
    public Editor selecting(int tube) {
        if (tube < 0 || tube >= design().tubes().size()) {
            return new Editor(history, tool, shape, line, List.of(), NONE, color, thickness, effect, timing);
        }
        Tube chosen = design().tubes().get(tube);
        return new Editor(history, tool, shape, line, List.of(), tube, chosen.color(), chosen.thickness(),
            chosen.effect(), chosen.timing());
    }

    /**
     * A tube selected as {@link #selecting} selects it, the others selected kept where it was selected among them, so a
     * drag from it carries them all.
     */
    public Editor focusing(int tube) {
        List<Integer> others = alongWith(tube);
        Editor one = selecting(tube);
        return new Editor(one.history, one.tool, one.shape, one.line, one.drawing, one.selected, others, one.color,
            one.thickness, one.effect, one.timing);
    }

    /**
     * A tube put among those selected, as a Ctrl click does, or taken out where it was among them: put in, it is the
     * one selected, its look the next tube's; taken out, the last of those left is, or none. Nothing where the index is
     * no tube's.
     */
    public Editor choosing(int tube) {
        if (tube < 0 || tube >= design().tubes().size()) {
            return this;
        }
        List<Integer> chosen = new ArrayList<>(chosen());
        if (!chosen.remove(Integer.valueOf(tube))) {
            Editor one = selecting(tube);
            return new Editor(one.history, one.tool, one.shape, one.line, one.drawing, tube, chosen, one.color,
                one.thickness, one.effect, one.timing);
        }
        return chosen.isEmpty() ? selecting(NONE) : selectingAll(chosen);
    }

    /** Every tube selected, the last the one selected; none where there are none. */
    public Editor choosingAll() {
        return selectingAll(IntStream.range(0, design().tubes().size()).boxed().toList());
    }

    /**
     * The tubes whose curves pass through a box on the grid selected, from x to x and y to y in pixels, as a drag on
     * the grid's empty space boxes them in, given the editor as the drag began: in place of those selected then, or
     * with them, as a Ctrl drag adds; the last of them the one selected.
     */
    public Editor boxing(double x1, double y1, double x2, double y2, Editor dragFrom, boolean adding) {
        List<Integer> caught = new ArrayList<>(adding ? dragFrom.chosen() : List.of());
        caught.addAll(Hits.within(design(), x1, y1, x2, y2));
        List<Integer> sorted = caught.stream().distinct().sorted().toList();
        return sorted.isEmpty() ? dragFrom.selecting(NONE) : dragFrom.selectingAll(sorted);
    }

    // Tubes selected, in the design's order, the last the one selected, its look the next tube's.
    private Editor selectingAll(List<Integer> tubes) {
        if (tubes.isEmpty()) {
            return selecting(NONE);
        }
        Editor last = selecting(tubes.get(tubes.size() - 1));
        return new Editor(last.history, last.tool, last.shape, last.line, last.drawing, last.selected, tubes,
            last.color, last.thickness, last.effect, last.timing);
    }

    /**
     * A tube's point moved by a drag, the tube selected, given the editor as the drag began: the drag's first change a
     * change of its own, each after it amending that one, so the whole drag is undone at once, and a drag back to
     * where it began leaving nothing of it to undo. A move that changes nothing, as one snapping where the point
     * already was, is no change. A point moved onto its neighbor merges with it; a move that would leave a tube too
     * few points is not made.
     */
    public Editor moved(int tube, int point, Point to, Editor dragFrom) {
        return moved(tube, point, to, dragFrom, true);
    }

    /**
     * Whether a tube's point moved is refused only for the tube's glass pressing into more tubes than it did ({@link
     * #moved}), so the designer can say why the drag stopped.
     */
    public boolean refusesMoving(int tube, int point, Point to, Editor dragFrom) {
        return moved(tube, point, to, dragFrom, true) == this && moved(tube, point, to, dragFrom, false) != this;
    }

    // The point moved, as moved tells, minding where the tube's glass would press, or not.
    private Editor moved(int tube, int point, Point to, Editor dragFrom, boolean minding) {
        Tube moving = design().tubes().get(tube);
        List<Point> points = new ArrayList<>(moving.points());
        points.set(point, points.get(point).movedTo(to.x(), to.y()));
        List<Point> kept = Tube.withoutRepeats(points, moving.closed());
        if (kept.size() < (moving.closed() ? Limits.MIN_LOOP_POINTS : Limits.MIN_TUBE_POINTS)) {
            return this;
        }
        Design changed = withTube(tube, moving.withPoints(kept));
        if (changed.equals(design()) || minding && pressesMore(changed, tube)) {
            return this;
        }
        // Every change makes a new history, so the drag has changed the design where this is not the one it began with.
        boolean dragChanged = history != dragFrom.history();
        History next = !dragChanged ? history.then(changed)
            : changed.equals(dragFrom.design()) ? dragFrom.history() : history.amended(changed);
        return new Editor(next, tool, shape, line, List.of(), tube, alongWith(tube), color, thickness, effect, timing);
    }

    /**
     * A whole tube carried by a drag, given the editor as the drag began, with the others selected with it then: every
     * point moved as far across and up as the mouse has gone since, held within the grid so the tubes stop at its edge,
     * the tube selected. As for a point
     * moved, the drag's first change is a change of its own and each after it amends that one, a carry back to where
     * it began leaving nothing to undo. A carry that would press the tube's glass into more tubes than it did as the
     * drag began is not made, so the tube stays where it last fitted.
     */
    public Editor carried(int tube, int across, int up, Editor dragFrom) {
        return carried(tube, across, up, dragFrom, true);
    }

    /**
     * Whether a tube carried is refused only for its glass pressing into more tubes than it did ({@link #carried}), so
     * the designer can say why the tube stopped.
     */
    public boolean refusesCarrying(int tube, int across, int up, Editor dragFrom) {
        return carried(tube, across, up, dragFrom, true) == this && carried(tube, across, up, dragFrom, false) != this;
    }

    // The tube carried, as carried tells, minding where its glass would press, or not.
    private Editor carried(int tube, int across, int up, Editor dragFrom, boolean minding) {
        Design from = dragFrom.design();
        List<Integer> group = dragFrom.chosen().contains(tube) ? dragFrom.chosen() : List.of(tube);
        Offset held = held(group.stream().map(from.tubes()::get).toList(), from, across, up);
        int dx = held.across();
        int dy = held.up();
        List<Tube> tubes = new ArrayList<>(from.tubes());
        for (int each : group) {
            Tube was = tubes.get(each);
            tubes.set(each, was.withPoints(was.points().stream().map(p -> p.movedTo(p.x() + dx, p.y() + dy)).toList()));
        }
        Design changed = from.withTubes(tubes);
        if (changed.equals(design()) || minding && clashes(changed, group) > clashes(from, group)) {
            return this;
        }
        boolean dragChanged = history != dragFrom.history();
        History next = !dragChanged ? history.then(changed)
            : changed.equals(from) ? dragFrom.history() : history.amended(changed);
        return new Editor(next, tool, shape, line, List.of(), tube, dragFrom.alongWith(tube), color, thickness,
            effect, timing);
    }

    /**
     * How far tubes move, nearest to as far across and up as given, to stand on a design's grid, as a carry stops them
     * at its edge: their lowest and leftmost points no lower than 0, their highest no higher than the grid's top.
     */
    private static Offset held(List<Tube> tubes, Design onto, int across, int up) {
        List<Point> all = tubes.stream().flatMap(each -> each.points().stream()).toList();
        IntSummaryStatistics xs = all.stream().mapToInt(Point::x).summaryStatistics();
        IntSummaryStatistics ys = all.stream().mapToInt(Point::y).summaryStatistics();
        return new Offset(Math.max(-xs.getMin(), Math.min(onto.pixelsAcross() - xs.getMax(), across)),
            Math.max(-ys.getMin(), Math.min(onto.pixelsUp() - ys.getMax(), up)));
    }

    /** How far tubes are moved, across and up the design's pixels. */
    public record Offset(int across, int up) {
        /** Not moved. */
        public static final Offset NONE = new Offset(0, 0);
    }

    /**
     * The tubes selected, to copy or duplicate: a design of this one's size holding only them, in the design's order,
     * each whole; none where none is selected. It carries no backing or switching.
     */
    public Optional<Design> copied() {
        Design from = design();
        List<Integer> chosen = chosen();
        return chosen.isEmpty() ? Optional.empty() : Optional.of(Design.blank(from.width(), from.height())
            .withTubes(chosen.stream().map(from.tubes()::get).toList()));
    }

    /**
     * Whether a clip's tubes may float over this design to be pasted, or why not: nothing to paste; wider or taller
     * than the grid; or more tubes or points than the design has room for.
     */
    public Fit pasteRoom(Design clip) {
        if (clip.tubes().isEmpty()) {
            return Fit.EMPTY;
        }
        Design onto = design();
        List<Point> all = clip.tubes().stream().flatMap(tube -> tube.points().stream()).toList();
        IntSummaryStatistics xs = all.stream().mapToInt(Point::x).summaryStatistics();
        IntSummaryStatistics ys = all.stream().mapToInt(Point::y).summaryStatistics();
        if (xs.getMax() - xs.getMin() > onto.pixelsAcross() || ys.getMax() - ys.getMin() > onto.pixelsUp()) {
            return Fit.OFF_GRID;
        }
        boolean room = onto.tubes().size() + clip.tubes().size() <= Limits.MAX_TUBES
            && onto.pointCount() + clip.pointCount() <= Limits.MAX_POINTS;
        return room ? Fit.SET : Fit.PAST_LIMITS;
    }

    /**
     * How far a clip's tubes move to stand on this design's grid, nearest to as far across and up as given, as a carry
     * holds tubes at its edge: none for a clip copied here that hasn't moved.
     */
    public Offset heldIn(Design clip, int across, int up) {
        return clip.tubes().isEmpty() ? new Offset(across, up) : held(clip.tubes(), design(), across, up);
    }

    /**
     * Whether a clip's tubes, moved across and up, paste there, or why not: as {@link #pasteRoom} tells; off the grid;
     * or their glass would press into a tube already there further than a crossing would. How they press into each
     * other counts for nothing, as a design copied from may.
     */
    public Fit pasteFit(Design clip, int across, int up) {
        Fit room = pasteRoom(clip);
        if (room != Fit.SET) {
            return room;
        }
        if (!heldIn(clip, across, up).equals(new Offset(across, up))) {
            return Fit.OFF_GRID;
        }
        Design before = design();
        return pressesInto(withPasted(clip, across, up, false), before.tubes().size()) ? Fit.CLASHES : Fit.SET;
    }

    /**
     * A clip's tubes pasted, moved across and up, after the design's own, in their order and look: one change, Edit in
     * hand, every one of them selected, the last the one selected. Where they don't paste there, as {@link #pasteFit}
     * tells, the editor as it was.
     */
    public Editor pasted(Design clip, int across, int up) {
        if (pasteFit(clip, across, up) != Fit.SET) {
            return this;
        }
        Design changed = withPasted(clip, across, up, false);
        Editor edited = new Editor(history.then(changed), Tool.EDIT, shape, line, List.of(), NONE, color, thickness,
            effect, timing);
        return edited.selectingAll(from(design().tubes().size(), changed.tubes()));
    }

    /**
     * The design as the board shows it while a clip floats, moved across and up: with its tubes pasted where they
     * paste, steady, as an effect starts only once they are; where they don't, as it is, the clip drawn unlit over it
     * ({@link #moved}).
     */
    public Design pasteShown(Design clip, int across, int up) {
        return pasteFit(clip, across, up) == Fit.SET ? floatShown(clip, across, up) : design();
    }

    /**
     * The design with a clip's tubes, moved across and up, after its own, steady and untimed, as the board shows them
     * floating where they paste, without asking whether they do: for a caller that knows, as {@link #pasteFit} told.
     */
    public Design floatShown(Design clip, int across, int up) {
        return withPasted(clip, across, up, true);
    }

    /** A clip's tubes moved across and up, in their order and look. */
    public static List<Tube> moved(Design clip, int across, int up) {
        return clip.tubes().stream().map(tube -> tube.withPoints(tube.points().stream()
            .map(point -> point.movedTo(point.x() + across, point.y() + up)).toList())).toList();
    }

    // The design with a clip's tubes moved across and up after its own, steady and untimed or as they are.
    private Design withPasted(Design clip, int across, int up, boolean steady) {
        List<Tube> tubes = new ArrayList<>(design().tubes());
        moved(clip, across, up).stream()
            .map(tube -> steady ? tube.withEffect(Effect.STEADY).withTiming(Timing.NONE) : tube)
            .forEach(tubes::add);
        return design().withTubes(tubes);
    }

    /** A tube's point switched between smooth and sharp. */
    public Editor toggled(int tube, int point) {
        Tube switching = design().tubes().get(tube);
        List<Point> points = new ArrayList<>(switching.points());
        Point was = points.get(point);
        points.set(point, was.withSharp(!was.sharp()));
        Design switched = withTube(tube, switching.withPoints(points));
        return pressesMore(switched, tube) ? this : changed(switched, tube);
    }

    /** The tubes selected taken away, none selected after; nothing where none is selected. */
    public Editor deleted() {
        if (selected == NONE) {
            return this;
        }
        List<Integer> going = chosen();
        List<Tube> left = IntStream.range(0, design().tubes().size()).filter(tube -> !going.contains(tube))
            .mapToObj(design().tubes()::get).toList();
        return changed(design().withTubes(left), NONE);
    }

    /**
     * The next tube's color, the one being drawn's, and, editing, the selected tube's too. Drawing, the tube just
     * finished stays selected but keeps its color, as a pen's next stroke does.
     */
    public Editor colored(int rgb) {
        Editor next = new Editor(history, tool, shape, line, drawing, selected, also, rgb & 0xFFFFFF, thickness,
            effect, timing);
        return !restylesSelected() ? next : next.changed(restyled(tube -> tube.withColor(rgb & 0xFFFFFF)), selected);
    }

    /**
     * The next tube's thickness, the one being drawn's, and, editing, the selected tube's too: nothing where that would
     * press the selected tube into more tubes.
     */
    public Editor thickened(Thickness newThickness) {
        Editor next = new Editor(history, tool, shape, line, drawing, selected, also, color, newThickness, effect,
            timing);
        if (!restylesSelected()) {
            return next;
        }
        Design restyled = restyled(tube -> tube.withThickness(newThickness));
        return pressesMore(restyled, chosen()) ? this : next.changed(restyled, selected);
    }

    /** The next tube's effect, the one being drawn's, and, editing, the selected tube's too. */
    public Editor animated(Effect newEffect) {
        Editor next = new Editor(history, tool, shape, line, drawing, selected, also, color, thickness, newEffect,
            timing);
        return !restylesSelected() ? next : next.changed(restyled(tube -> tube.withEffect(newEffect)), selected);
    }

    /**
     * The next tube's delay, in twelfths of its effect's cycle, the one being drawn's, and, editing, every selected
     * tube's too, each keeping its own speed: one change.
     */
    public Editor delayed(int newDelay) {
        Editor next = new Editor(history, tool, shape, line, drawing, selected, also, color, thickness, effect,
            timing.withDelay(newDelay));
        return !restylesSelected() ? next
            : next.changed(restyled(tube -> tube.withTiming(tube.timing().withDelay(newDelay))), selected);
    }

    /** The next tube's speed, as {@link #delayed} sets its delay, each selected tube keeping its own delay. */
    public Editor sped(Speed newSpeed) {
        Editor next = new Editor(history, tool, shape, line, drawing, selected, also, color, thickness, effect,
            timing.withSpeed(newSpeed));
        return !restylesSelected() ? next
            : next.changed(restyled(tube -> tube.withTiming(tube.timing().withSpeed(newSpeed))), selected);
    }

    // Whether a look picked restyles the selected tubes: only while editing, with one selected.
    private boolean restylesSelected() {
        return tool == Tool.EDIT && selected != NONE && !isDrawing();
    }

    /**
     * Whether a part of the look picked would show on a tube it sets: on the next tube, in its effect, or while editing
     * on any tube selected, in its own; as a delay shows only where a tube's effect has a cycle.
     */
    public boolean shows(Predicate<Effect> shownIn) {
        return shownIn.test(effect) || restylesSelected() && chosen().stream()
            .anyMatch(tube -> shownIn.test(design().tubes().get(tube).effect()));
    }

    // The design with each tube selected restyled.
    private Design restyled(UnaryOperator<Tube> restyle) {
        List<Tube> tubes = new ArrayList<>(design().tubes());
        for (int tube : chosen()) {
            tubes.set(tube, restyle.apply(tubes.get(tube)));
        }
        return design().withTubes(tubes);
    }

    /** The design with a backing, or without. */
    public Editor backed(Backing backing) {
        return changed(design().withBacking(backing), selected);
    }

    /** The design answering redstone another way, undone as any change is. */
    public Editor switched(Switching switching) {
        return changed(design().withSwitching(switching), selected);
    }

    /** The design at another size, keeping the tubes that still fit; nothing at a size past the limits. */
    public Editor resized(int width, int height) {
        if (!Limits.sizeFits(width, height)) {
            return this;
        }
        return changed(design().resized(width, height), NONE);
    }

    /** Another design taken whole in place of this one, as opening a saved one does, undone as any change is. */
    public Editor replaced(Design other) {
        return changed(other, NONE);
    }

    /** Every tube taken away, the size, backing and switching kept. */
    public Editor cleared() {
        return changed(design().withTubes(List.of()), NONE);
    }

    /** The design before the last change, a tube being drawn dropped. */
    public Editor undone() {
        return afterHistory(history.undone());
    }

    /** The design last undone, a tube being drawn dropped. */
    public Editor redone() {
        return afterHistory(history.redone());
    }

    /**
     * The editor holding another design of its history, the tube selected kept: by its place where the design has as
     * many tubes, as a tube moved or recolored; otherwise, as a tube put back or taken away shifts those after it, the
     * same tube found again, or none. Editing, the tube kept selected gives its look again, as selecting it does, so a
     * recolor undone shows the color the tube is back in.
     */
    private Editor afterHistory(History moved) {
        List<Tube> tubes = moved.now().tubes();
        boolean same = tubes.size() == design().tubes().size();
        int kept = selected == NONE || same ? selected : tubes.indexOf(selectedTube());
        List<Integer> others = same ? also : List.of();
        if (tool != Tool.EDIT || kept == NONE) {
            return new Editor(moved, tool, shape, line, List.of(), kept, others, color, thickness, effect, timing);
        }
        Tube look = tubes.get(kept);
        return new Editor(moved, tool, shape, line, List.of(), kept, others, look.color(), look.thickness(),
            look.effect(), look.timing());
    }

    private Tube selectedTube() {
        return design().tubes().get(selected);
    }

    private Design withTube(int index, Tube tube) {
        List<Tube> tubes = new ArrayList<>(design().tubes());
        tubes.set(index, tube);
        return design().withTubes(tubes);
    }

    // A change to the design, a tube selected after it, the others selected kept where it was selected.
    private Editor changed(Design design, int newSelected) {
        return new Editor(history.then(design), tool, shape, line, List.of(), newSelected, alongWith(newSelected),
            color, thickness, effect, timing);
    }

    // The other tubes selected with one, where it is selected; none where it is not.
    private List<Integer> alongWith(int tube) {
        List<Integer> chosen = chosen();
        return chosen.contains(tube) ? chosen.stream().filter(other -> other != tube).toList() : List.of();
    }

    // The places of a list's tubes from one on.
    private static List<Integer> from(int first, List<Tube> tubes) {
        return IntStream.range(first, tubes.size()).boxed().toList();
    }

    // Whether a tube, put in the design as its last, would press its glass into a tube there, or into its own.
    private boolean presses(Tube tube) {
        Design with = design().withTube(tube);
        return Crossings.clashing(with, with.tubes().size() - 1, other -> true) > 0;
    }

    // Whether a design changed in one tube has that tube pressing into more tubes than it did.
    private boolean pressesMore(Design changed, int tube) {
        return pressesMore(changed, List.of(tube));
    }

    // Whether a design changed in some tubes has them pressing into more tubes, all told, than they did.
    private boolean pressesMore(Design changed, List<Integer> tubes) {
        return clashes(changed, tubes) > clashes(design(), tubes);
    }

    // How many tubes some tubes of a design press into, all told.
    private static int clashes(Design design, List<Integer> tubes) {
        return tubes.stream().mapToInt(tube -> Crossings.clashing(design, tube, other -> true)).sum();
    }

    // Whether any of a design's tubes from one on presses into one of those before it.
    private static boolean pressesInto(Design changed, int from) {
        return IntStream.range(from, changed.tubes().size())
            .anyMatch(tube -> Crossings.clashing(changed, tube, other -> other < from) > 0);
    }

    private static boolean samePlace(Point a, Point b) {
        return a.x() == b.x() && a.y() == b.y();
    }
}
