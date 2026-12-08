package dev.neonart.tube.rules;

/**
 * How a lit tube looks, alike wherever it is shown, built into a mesh in the world ({@link TubeMesh}) or painted in the
 * designer: a bright core, a little whiter than the tube's color, inside see-through glass of that color, and a glow of
 * it fading out round the glass; the dark board behind. A tube dimmed by its effect dulls its glass and core toward
 * {@link #UNLIT} and fades its glow out.
 */
public final class TubeLook {
    /** How far the glow reaches beyond the glass, in pixels. */
    public static final float GLOW = 3F;
    /** The core's radius as a share of the glass's. */
    public static final float CORE = 0.4F;
    /** How opaque the glass is, of 255. */
    public static final int GLASS_ALPHA = 0xA0;
    /** How opaque the glow is where it starts, under the glass, of 255; it fades to nothing at its reach. */
    public static final int GLOW_ALPHA = 0x48;
    /** The board's color, as ARGB. */
    public static final int BOARD_COLOR = 0xFF15141A;
    /** How bright an unlit tube's glass and core still look, as a share of lit: dull glass, the color of its coat. */
    public static final float UNLIT = 0.3F;
    // How far the core's color lies toward white from the tube's.
    private static final float CORE_WHITE = 0.65F;

    private TubeLook() {
    }

    /** The core's color, as RGB, for a tube's color as RGB. */
    public static int core(int rgb) {
        return towardWhite(rgb & 0xFFFFFF, CORE_WHITE);
    }

    /**
     * A lit tube's glass or core color, as ARGB, as a tube at a brightness from 0 to 1 shows it: dulled toward
     * {@link #UNLIT} of itself as the brightness falls; its alpha kept.
     */
    public static int dimmed(int argb, float brightness) {
        float share = UNLIT + (1 - UNLIT) * Math.max(0, Math.min(1, brightness));
        int r = Math.round((argb >> 16 & 0xFF) * share);
        int g = Math.round((argb >> 8 & 0xFF) * share);
        int b = Math.round((argb & 0xFF) * share);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** A color, as ARGB, its alpha scaled by a strength from 0 to 1: a glow at a brightness, or a halo at its share. */
    public static int faded(int argb, float strength) {
        return Math.round((argb >>> 24) * Math.max(0, Math.min(1, strength))) << 24 | argb & 0xFFFFFF;
    }

    // A color moved a share of the way toward white.
    private static int towardWhite(int rgb, float share) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        r += Math.round((255 - r) * share);
        g += Math.round((255 - g) * share);
        b += Math.round((255 - b) * share);
        return r << 16 | g << 8 | b;
    }
}
