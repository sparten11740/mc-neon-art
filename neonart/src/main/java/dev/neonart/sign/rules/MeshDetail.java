package dev.neonart.sign.rules;

import dev.neonart.design.rules.Limits;
import dev.neonart.tube.rules.TubeMesh.Detail;

/**
 * How plainly a sign is drawn for how large it shows on the screen ({@link Detail}), so a sign far off costs a small
 * share of one near: plain once a pixel of its design spans no more than three quarters of a pixel of the screen, as
 * no pixel shows its tubes' faces or its glow's cells finer; flat from three eighths. Each held until the sign shows a
 * quarter larger than it turned at, so a sign seen from about where it turns is not built again and again. By its
 * pixels, not its blocks, so a sign seen through a spyglass or on a tall window is drawn as finely as it shows.
 */
public final class MeshDetail {
    // The screen pixels a pixel of a design spans at most for each plainer detail, and how much larger a sign shows
    // before a plainer detail is left.
    private static final double[] UNDER = {0.75, 0.375};
    private static final double BACK = 1.25;

    private MeshDetail() {
    }

    /** How plainly a sign is drawn where a pixel of its design spans so many pixels of the screen, drawn so now. */
    public static Detail of(double pixels, Detail now) {
        Detail detail = Detail.FINE;
        for (int i = 0; i < UNDER.length; i++) {
            Detail plainer = Detail.values()[i + 1];
            if (pixels <= UNDER[i] * (plainer.compareTo(now) <= 0 ? BACK : 1)) {
                detail = plainer;
            }
        }
        return detail;
    }

    /**
     * How many blocks off the camera a sign turns to a plainer detail coming from nearer, where a pixel of the screen
     * spans so many blocks a block off: where a pixel of its design spans as many of the screen's as that detail takes
     * at most. Fine, 0, as it is turned to only coming from farther.
     */
    public static double from(Detail detail, double span) {
        return detail == Detail.FINE ? 0 : 1.0 / Limits.PIXELS / (UNDER[detail.ordinal() - 1] * span);
    }

    /**
     * The pixels of the screen a pixel of a design spans so many blocks off the camera, where a pixel of the screen
     * spans so many blocks a block off; past any count up close.
     */
    public static double pixels(double blocks, double span) {
        return 1.0 / Limits.PIXELS / Math.max(blocks * span, Double.MIN_NORMAL);
    }
}
