package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.shapes.rules.Frames;
import dev.neonart.shapes.rules.Frames.Style;
import dev.neonart.tube.rules.Crossings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * A frame round a whole sign as the designer lays it (docs/backlog/23-sign-frames.md). Nothing marks a frame: it is
 * found again by its points, as {@link Frames} lays the same tubes for a style at a size, in any look, so the designs
 * saved, sent and pasted are as they were, and a frame edited by hand becomes tubes like any other. It changes nothing
 * itself: {@link Editor#framed}, {@link Editor#unframed} and {@link Editor#resized} change the design.
 */
public final class Framing {
    private final Design on;
    // Every style's frame round the design, in each glass its points differ in, and where each of them runs.
    private final List<Laid> laid;
    private final Set<Course> courses;
    // How far the design's frame presses into its other tubes, traced once asked; -1 until then.
    private int pressing = -1;

    /** A frame's look: its color, its glass and how it is lit. */
    public record Look(int color, Thickness thickness, Effect effect, Timing timing) {
        /** A tube's look. */
        static Look of(Tube tube) {
            return new Look(tube.color(), tube.thickness(), tube.effect(), tube.timing());
        }

        // A frame's tube in this look.
        Tube on(Tube tube) {
            return tube.withColor(color).withThickness(thickness).withEffect(effect).withTiming(timing);
        }
    }

    /** A frame found on a design: its style and the look its first tube has. */
    public record Found(Style style, Look look) {
    }

    /** A design resized, and whether the frame it had was left off at the new size, there being no room for it. */
    public record Resized(Design design, boolean frameDropped) {
    }

    /** The frames a design may have, found and laid. */
    public Framing(Design on) {
        this.on = on;
        this.laid = laidRound(on.width(), on.height());
        this.courses = laid.stream().flatMap(frame -> frame.tubes().stream()).map(Course::of)
            .collect(Collectors.toSet());
    }

    /**
     * The frame the design has: a style every tube of whose frame at this size it holds, in any look and glass; of two,
     * the one with more tubes, as a double frame holds a straight one's loop. None where no style's frame is whole.
     */
    public Optional<Found> found() {
        return foundIn(on);
    }

    /**
     * Whether an edit, leaving the design another of its size, took its frame apart by hand: the frame found no longer,
     * every other tube kept, and more tubes left than those, as a frame's tubes moved, or some of them deleted. Taking
     * a whole frame away, or undoing one laid, takes it apart no more than replacing the design does.
     */
    public boolean loosenedInto(Design after) {
        boolean same = after.width() == on.width() && after.height() == on.height();
        if (!same || found().isEmpty() || foundIn(after).isPresent()) {
            return false;
        }
        List<Tube> left = new ArrayList<>(after.tubes());
        List<Tube> others = unframed().tubes();
        return others.stream().allMatch(left::remove) && !left.isEmpty();
    }

    /**
     * Whether a style's frame may be laid in a look, in place of any frame's tubes the design has, or why not: its
     * pattern too small to show round the sign ({@link Frames#shows}, {@code EMPTY}); no room for its tubes and points;
     * or its glass would press into the other tubes more than the frame it replaces does, as an edit may press no more
     * than it did.
     */
    public Fit fit(Style style, Look look) {
        if (!Frames.shows(style, on.width(), on.height())) {
            return Fit.EMPTY;
        }
        return fitting(unframed(), laid(style, on.width(), on.height(), look));
    }

    /**
     * The design with a style's frame in a look, first among its tubes so the rest cross over it, in place of every
     * tube of any frame at this size, whole or left of one, as {@link #fit} tells may be laid.
     */
    public Design framed(Style style, Look look) {
        return withFrame(unframed(), laid(style, on.width(), on.height(), look));
    }

    /** The design without its frame's tubes: every tube of any style's frame at this size, whole or left of one. */
    public Design unframed() {
        return on.withTubes(on.tubes().stream().filter(tube -> !courses.contains(Course.of(tube))).toList());
    }

    /**
     * The design at another size, as {@link Design#resized} keeps its tubes, its frame, where it has one, laid again
     * round the new size in its look, where it fits there as {@link #fit} tells; left off where it does not, which is
     * said.
     */
    public Resized resized(int width, int height) {
        Optional<Found> frame = found();
        if (frame.isEmpty()) {
            return new Resized(on.resized(width, height), false);
        }
        Design content = unframed().resized(width, height);
        List<Tube> again = laid(frame.get().style(), width, height, frame.get().look());
        boolean fits = Frames.shows(frame.get().style(), width, height) && fitting(content, again) == Fit.SET;
        return new Resized(fits ? withFrame(content, again) : content, !fits);
    }

    /** How many of the design's tubes, its frame's aside, a resize to another size drops, as lying off its grid. */
    public int droppedResizing(int width, int height) {
        Design content = found().isPresent() ? unframed() : on;
        return content.tubes().size() - content.resized(width, height).tubes().size();
    }

    // Whether a frame may be laid first among a design's other tubes, as fit tells.
    private Fit fitting(Design content, List<Tube> frame) {
        boolean room = content.tubes().size() + frame.size() <= Limits.MAX_TUBES
            && content.pointCount() + frame.stream().mapToInt(tube -> tube.points().size()).sum() <= Limits.MAX_POINTS;
        if (!room) {
            return Fit.PAST_LIMITS;
        }
        int pressed = Crossings.clashing(withFrame(content, frame), tube -> tube < frame.size(),
            other -> other >= frame.size());
        return pressed > pressing() ? Fit.CLASHES : Fit.SET;
    }

    // How far the design's frame's tubes, whole or left of one, press into its other tubes: none where it has none.
    // Traced once, as a menu asks it of every style.
    private int pressing() {
        if (pressing < 0) {
            List<Boolean> framing = on.tubes().stream().map(tube -> courses.contains(Course.of(tube))).toList();
            pressing = framing.contains(true) ? Crossings.clashing(on, framing::get, other -> !framing.get(other)) : 0;
        }
        return pressing;
    }

    // The frame a design of this size has, as found tells.
    private Optional<Found> foundIn(Design design) {
        Set<Course> held = design.tubes().stream().map(Course::of).collect(Collectors.toSet());
        return laid.stream().filter(frame -> frame.tubes().stream().map(Course::of).allMatch(held::contains))
            .max(Comparator.comparingInt(frame -> frame.tubes().size())).map(frame -> new Found(frame.style(),
                Look.of(design.tubes().get(indexOf(design, Course.of(frame.tubes().getFirst()))))));
    }

    // A style's frame round a sign so many blocks across and up, in a look.
    private static List<Tube> laid(Style style, int across, int up, Look look) {
        return Frames.laid(style, across, up, look.color(), look.thickness()).stream().map(look::on).toList();
    }

    // A design with a frame's tubes first, its own after them.
    private static Design withFrame(Design design, List<Tube> frame) {
        List<Tube> tubes = new ArrayList<>(frame);
        tubes.addAll(design.tubes());
        return design.withTubes(tubes);
    }

    // Every style's frame round a sign so many blocks across and up, in each glass its points differ in.
    private static List<Laid> laidRound(int across, int up) {
        List<Laid> laid = new ArrayList<>();
        for (Style style : Style.values()) {
            List<Thickness> glass = Frames.swings(style) ? List.of(Thickness.values()) : List.of(Thickness.REGULAR);
            glass.forEach(thickness -> laid.add(new Laid(style, Frames.laid(style, across, up, 0, thickness))));
        }
        return List.copyOf(laid);
    }

    // The place of a design's first tube running a course.
    private static int indexOf(Design design, Course course) {
        return IntStream.range(0, design.tubes().size())
            .filter(tube -> Course.of(design.tubes().get(tube)).equals(course)).findFirst().orElseThrow();
    }

    /** A style's frame as laid in one glass. */
    private record Laid(Style style, List<Tube> tubes) {
    }

    /** Where a tube runs, its look aside: its points, sharp or smooth, and whether it is a loop. */
    private record Course(List<Point> points, boolean closed) {
        static Course of(Tube tube) {
            return new Course(tube.points(), tube.closed());
        }
    }
}
