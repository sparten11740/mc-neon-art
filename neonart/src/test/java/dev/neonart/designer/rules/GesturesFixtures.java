package dev.neonart.designer.rules;

import dev.neonart.design.rules.Point;
import java.util.List;

/** What the tests of the designer's gestures share: the reach a press is given, and the points of a tube. */
final class GesturesFixtures {
    // How near a point, in the design's pixels, a press counts as on it.
    static final double REACH = 1.5;

    // The points of the gestures' first tube.
    static List<Point> points(Gestures gestures) {
        return points(gestures, 0);
    }

    // The points of one of the gestures' tubes.
    static List<Point> points(Gestures gestures, int tube) {
        return gestures.editor().design().tubes().get(tube).points();
    }

    private GesturesFixtures() {
    }
}
