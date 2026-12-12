package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.lettering.rules.Lettering.Fit;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;

/**
 * Tubes copied as a clip, floating over a design to be pasted (docs/backlog/25-copy-paste-duplicate.md): whether they
 * may, where they stand on its grid, whether they paste where they float, and how the board shows them meanwhile. It
 * changes nothing: {@link Editor#pasted} pastes them.
 */
record Pasting(Design onto) {
    /**
     * Whether a clip's tubes may float over this design to be pasted, or why not: nothing to paste; wider or taller
     * than the grid; or more tubes or points than the design has room for.
     */
    public Fit room(Design clip) {
        if (clip.tubes().isEmpty()) {
            return Fit.EMPTY;
        }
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
    Editor.Offset heldIn(Design clip, int across, int up) {
        return clip.tubes().isEmpty() ? new Editor.Offset(across, up) : Editor.held(clip.tubes(), onto, across, up);
    }

    /**
     * Whether a clip's tubes, moved across and up, paste there, or why not: as {@link #room} tells; off the grid;
     * or their glass would press into a tube already there further than a crossing would. How they press into each
     * other counts for nothing, as a design copied from may.
     */
    public Fit fit(Design clip, int across, int up) {
        Fit room = room(clip);
        if (room != Fit.SET) {
            return room;
        }
        if (!heldIn(clip, across, up).equals(new Editor.Offset(across, up))) {
            return Fit.OFF_GRID;
        }
        return Editor.pressesInto(withPasted(clip, across, up, false), onto.tubes().size()) ? Fit.CLASHES : Fit.SET;
    }

    /**
     * The design as the board shows it while a clip floats, moved across and up: with its tubes pasted where they
     * paste, steady, as an effect starts only once they are; where they don't, as it is, the clip drawn unlit over it
     * ({@link #moved}).
     */
    Design shown(Design clip, int across, int up) {
        return fit(clip, across, up) == Fit.SET ? floatShown(clip, across, up) : onto;
    }

    /**
     * The design with a clip's tubes, moved across and up, after its own, steady and untimed, as the board shows them
     * floating where they paste, without asking whether they do: for a caller that knows, as {@link #fit} told.
     */
    Design floatShown(Design clip, int across, int up) {
        return withPasted(clip, across, up, true);
    }

    /** A clip's tubes moved across and up, in their order and look. */
    static List<Tube> moved(Design clip, int across, int up) {
        return clip.tubes().stream().map(tube -> tube.withPoints(tube.points().stream()
            .map(point -> point.movedTo(point.x() + across, point.y() + up)).toList())).toList();
    }

    // The design with a clip's tubes moved across and up after its own, steady and untimed or as they are.
    Design withPasted(Design clip, int across, int up, boolean steady) {
        List<Tube> tubes = new ArrayList<>(onto.tubes());
        moved(clip, across, up).stream()
            .map(tube -> steady ? tube.withEffect(Effect.STEADY).withTiming(Timing.NONE) : tube)
            .forEach(tubes::add);
        return onto.withTubes(tubes);
    }
}
