package dev.neonart.designer.rules;

import dev.neonart.design.rules.Tube;
import dev.neonart.tube.rules.TubePath;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tubes drawn unlit on the board, as text typed there that won't set: no glass, core or glow, only each tube's outline,
 * dashed along both its edges, its thickness apart, in {@link Chrome#REFUSED} over an ink edge, so it shows on a white
 * board and a black one alike, and reads apart from a lit tube in any color. The dashes run on along the tube, round
 * its bends, {@link Chrome#DASH} units lit and as many dark.
 */
public final class HollowTubes {
    // How closely a tube's curves are followed, in pixels.
    private static final double TOLERANCE = 0.1;

    private HollowTubes() {
    }

    /** The fills drawing tubes unlit on a grid: the ink edges first, then the dashes over them. */
    public static List<Chrome.Fill> of(Grid grid, List<Tube> tubes) {
        Set<Long> lit = new LinkedHashSet<>();
        for (Tube tube : tubes) {
            edges(grid, TubePath.sample(tube, TOLERANCE), tube.closed(), tube.thickness().pixels() / 2 * grid.scale(),
                lit);
        }
        List<Chrome.Fill> ink = new ArrayList<>();
        List<Chrome.Fill> dashes = new ArrayList<>();
        for (long unit : lit) {
            int x = (int) (unit >> 32);
            int y = (int) unit;
            ink.add(new Chrome.Fill(x - 1, y - 1, x + 2, y + 2, Chrome.INK));
            dashes.add(new Chrome.Fill(x, y, x + 1, y + 1, Chrome.REFUSED));
        }
        ink.addAll(dashes);
        return ink;
    }

    // The units lit along both edges of a sampled path, half its thickness either side, in screen units: a step a unit
    // long at a time, lit or dark by how far along the path it lies.
    private static void edges(Grid grid, float[] path, boolean closed, float half, Set<Long> lit) {
        int samples = path.length / 2;
        int segments = closed ? samples : samples - 1;
        double along = 0;
        for (int i = 0; i < segments; i++) {
            int j = (i + 1) % samples;
            double x0 = grid.screenX(0) + path[2 * i] * (double) grid.scale();
            double y0 = grid.screenY(0) - path[2 * i + 1] * (double) grid.scale();
            double x1 = grid.screenX(0) + path[2 * j] * (double) grid.scale();
            double y1 = grid.screenY(0) - path[2 * j + 1] * (double) grid.scale();
            along = segment(x0, y0, x1, y1, along, half, lit);
        }
    }

    // The units lit along both edges of a line from one place to another, how far along the path it starts given:
    // how far along the path it ends.
    private static double segment(double x0, double y0, double x1, double y1, double along, float half,
        Set<Long> lit) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double length = Math.hypot(dx, dy);
        for (double step = 0; step < length; step++) {
            if ((int) ((along + step) / Chrome.DASH) % 2 != 0) {
                continue;
            }
            double x = x0 + dx * step / length;
            double y = y0 + dy * step / length;
            lit.add(unit(x - dy / length * half, y + dx / length * half));
            lit.add(unit(x + dy / length * half, y - dx / length * half));
        }
        return along + length;
    }

    // A screen unit, x and y packed in one number.
    private static long unit(double x, double y) {
        return (long) Math.floor(x) << 32 | (int) Math.floor(y) & 0xFFFFFFFFL;
    }
}
