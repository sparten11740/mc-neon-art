package dev.neonart.tube.rules;

import dev.neonart.design.rules.Numbers;

/**
 * How a tube looks, alike wherever it is shown, built into a mesh in the world ({@link TubeMesh}) or painted in the
 * designer: a bright core, a little whiter than the tube's color, inside glass of that color, round as a tube is, and a
 * glow of it round the glass, a tight bright halo inside a wide faint one ({@link #glow}); the dark board behind. Lit,
 * the glass is lit from inside ({@link #lit}): the gas fills it, nearly white down its middle, its color at its rims.
 * Unlit it is coated glass lit from outside ({@link #glass}), see-through, denser at its rims and shining. A tube
 * dimmed by its effect turns from the one to the other ({@link #mixed}), dulls its glass and core toward
 * {@link #UNLIT} and fades its glow out.
 */
public final class TubeLook {
    /** How far the glow reaches beyond the glass, in pixels: about half a block, its wide halo faded to nothing. */
    public static final float GLOW = 9F;
    /** How far the glow's tight halo alone reaches beyond the glass, in pixels, faded to nothing. */
    public static final float TIGHT_GLOW = 4.5F;
    /** The core's radius as a share of the glass's. */
    public static final float CORE = 0.4F;
    /** How opaque the glass is, of 255. */
    public static final int GLASS_ALPHA = 0xA0;
    /** The board's color, as ARGB. */
    public static final int BOARD_COLOR = 0xFF15141A;
    /** How bright an unlit tube's glass and core still look, as a share of lit: dull glass, the color of its coat. */
    public static final float UNLIT = 0.3F;
    // How far the core's color lies toward white from the tube's.
    private static final float CORE_WHITE = 0.65F;
    // How opaque the glass is seen edge-on, at its rims, where the eye looks through the most of it, of 255.
    private static final int RIM_ALPHA = 0xF0;
    // How far the glass's color deepens toward black at its rims.
    private static final float RIM_DEEP = 0.5F;
    // The way halfway between the light, up and to the left in front of the sign, and the eye straight in front of it,
    // x right, y up and z out, as a unit: where the glass faces it, it shines.
    private static final float HALF_X = -0.2244F;
    private static final float HALF_Y = 0.3927F;
    private static final float HALF_Z = 0.8919F;
    // How opaque the glow's tight halo is where it starts, under the glass, from 0 to 1, and how far out it falls to
    // about a third of that, in pixels: about the tube's width.
    private static final float TIGHT = 0.5F;
    private static final float TIGHT_FALL = 0.9F;
    // How opaque the glow's wide halo is where it starts, and how far out it falls to about a third of that, in pixels:
    // a quarter of a block, so it washes faintly over the wall round the sign as real neon's light does.
    private static final float WIDE = 0.22F;
    private static final float WIDE_FALL = 4.5F;
    // How tight the shine is: the higher, the smaller.
    private static final int SHINE = 24;
    // How far toward white the glass is where it shines most.
    private static final float SHINE_WHITE = 0.85F;
    // How opaque a lit tube's glass is, of 255: the gas fills it, so what stands behind does not show through.
    private static final int LIT_ALPHA = 0xF0;
    // How far toward white a lit tube's glass is down its middle, where the gas glows whitest: hot as real neon is,
    // short of white, so its color still shows there and the palette's pinks and blues stay apart.
    private static final float LIT_WHITE = 0.7F;
    // How far from a lit tube's middle, as a share of its radius seen from the front, its white band starts to fade,
    // and where it is gone: the band is about the middle 35% of its width, the mesh's middle face (half its width,
    // its corners at half its radius) a little less white, the rest falling to its color, undarkened, at the rims.
    private static final float LIT_BAND = 0.35F;
    private static final float LIT_BAND_GONE = 0.8F;
    // How far toward white a lit tube's glass is where it shines most: faint, as its light outshines what it reflects.
    private static final float LIT_SHINE_WHITE = 0.22F;

    // How far short of its reach a glow eases the rest of the way to nothing, in pixels, so its grid, which ends at its
    // reach, ends on none of it: the faint wide halo of several tubes summed would otherwise stop at a visible edge.
    private static final float FADE = 2F;

    private TubeLook() {
    }

    /**
     * How opaque a lit tube's glow is at a distance beyond its glass, in pixels, from 0 to 1, whole under the glass: a
     * tight bright halo about the tube's width, falling off fast, and a wide faint one, falling off softly, so a tube
     * reads as neon's light rather than a colored line; easing to nothing over its last {@link #FADE} pixels, none
     * from {@link #GLOW} out.
     */
    public static float glow(float beyond) {
        float out = Math.max(0, beyond);
        return (tight(out) + WIDE * (float) Math.exp(-square(out / WIDE_FALL))) * faded(out, GLOW);
    }

    /**
     * How opaque a lit tube's tight halo alone is at a distance beyond its glass, in pixels, from 0 to 1: the glow the
     * designer's canvas paints, so its grid and the points near a tube stay clear; easing to nothing over its last
     * {@link #FADE} pixels, none from {@link #TIGHT_GLOW} out.
     */
    public static float tightGlow(float beyond) {
        float out = Math.max(0, beyond);
        return tight(out) * faded(out, TIGHT_GLOW);
    }

    // How much of a glow is left at a distance out, in pixels, given how far it reaches: all of it until FADE short of
    // its reach, then easing smoothly down to none at its reach and beyond.
    private static float faded(float out, float reach) {
        float left = Numbers.clamp((reach - out) / FADE, 0F, 1F);
        return left * left * (3 - 2 * left);
    }

    // The tight halo at a distance beyond the glass, in pixels, from 0 to 1, reaching on without end.
    private static float tight(float beyond) {
        return TIGHT * (float) Math.exp(-beyond / TIGHT_FALL);
    }

    /** The core's color, as RGB, for a tube's color as RGB. */
    public static int core(int rgb) {
        return towardWhite(rgb & 0xFFFFFF, CORE_WHITE);
    }

    /**
     * An unlit tube's glass, as ARGB, where its surface faces a way, x right, y up and z out of the sign, as a unit:
     * see-through in its color as {@link #GLASS_ALPHA} where it faces out, deeper and denser toward its rims, where the
     * eye looks through more of it, and shining white where it faces halfway between the eye and a light up and to the
     * left, so a tube reads as round glass rather than a flat line.
     */
    public static int glass(int rgb, float x, float y, float z) {
        float edge = edge(z);
        float shine = shine(x, y, z) * SHINE_WHITE;
        float alpha = GLASS_ALPHA + (RIM_ALPHA - GLASS_ALPHA) * edge;
        alpha += (0xFF - alpha) * shine;
        return Math.round(alpha) << 24 | towardWhite(towardBlack(rgb & 0xFFFFFF, RIM_DEEP * edge), shine);
    }

    /**
     * A lit tube's glass, as ARGB, where its surface faces a way, x right, y up and z out of the sign, as a unit: lit
     * from inside, so nearly opaque ({@link #LIT_ALPHA}), its middle band well toward white, its rims in its color,
     * and a faint shine up and to the left, as the light it gives outshines the light it reflects.
     */
    public static int lit(int rgb, float x, float y, float z) {
        float out = Math.max(0, Math.min(1, z));
        float across = (float) Math.sqrt(1 - out * out);
        float band = 1 - smoothstep(LIT_BAND, LIT_BAND_GONE, across);
        float shine = shine(x, y, z) * LIT_SHINE_WHITE;
        float alpha = LIT_ALPHA + (0xFF - LIT_ALPHA) * shine;
        int color = towardWhite(rgb & 0xFFFFFF, LIT_WHITE * band);
        return Math.round(alpha) << 24 | towardWhite(color, shine);
    }

    /**
     * A tube's glass, as ARGB, where its surface faces a way, as bright as it is from 0 to 1: unlit glass at none, lit
     * at full, between them mixed ({@link #mixed}).
     */
    public static int glass(int rgb, float x, float y, float z, float brightness) {
        return mixed(glass(rgb, x, y, z), lit(rgb, x, y, z), brightness);
    }

    /**
     * A color, as ARGB, as far from its unlit look toward its lit look as a brightness from 0 to 1 has it, its alpha
     * too, so a tube blinking or flickering turns from coated glass to glowing gas and back rather than snapping.
     */
    public static int mixed(int unlit, int lit, float brightness) {
        float share = Math.max(0, Math.min(1, brightness));
        int argb = 0;
        for (int shift = 0; shift < Integer.SIZE; shift += Byte.SIZE) {
            int from = unlit >>> shift & 0xFF;
            argb |= Math.round(from + ((lit >>> shift & 0xFF) - from) * share) << shift;
        }
        return argb;
    }

    /**
     * A lit tube's glass or core color, as ARGB, as a tube at a brightness from 0 to 1 shows it: dulled toward
     * {@link #UNLIT} of itself as the brightness falls; its alpha kept.
     */
    public static int dimmed(int argb, float brightness) {
        return shaded(argb, UNLIT + (1 - UNLIT) * Math.max(0, Math.min(1, brightness)));
    }

    /** A color, as ARGB, its red, green and blue scaled by a shade from 0 to 1, its alpha kept. */
    public static int shaded(int argb, float shade) {
        int r = Math.round((argb >> 16 & 0xFF) * shade);
        int g = Math.round((argb >> 8 & 0xFF) * shade);
        int b = Math.round((argb & 0xFF) * shade);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** A color, as ARGB, its alpha scaled by a strength from 0 to 1: a glow at a brightness, or a halo at its share. */
    public static int faded(int argb, float strength) {
        return Math.round((argb >>> 24) * Math.max(0, Math.min(1, strength))) << 24 | argb & 0xFFFFFF;
    }

    /** A see-through color over an opaque one, as opaque ARGB: what the one shows through the other. */
    public static int over(int argb, int under) {
        float alpha = (argb >>> 24) / 255F;
        int color = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            float channel = (argb >> shift & 0xFF) * alpha + (under >> shift & 0xFF) * (1 - alpha);
            color |= Math.round(channel) << shift;
        }
        return color;
    }

    /** The mean of the first so many colors, as ARGB, each channel its own, alpha too. */
    public static int mean(int[] colors, int count) {
        int argb = 0;
        for (int shift = 0; shift < Integer.SIZE; shift += Byte.SIZE) {
            long sum = 0;
            for (int i = 0; i < count; i++) {
                sum += colors[i] >>> shift & 0xFF;
            }
            argb |= (int) Math.round((double) sum / Math.max(1, count)) << shift;
        }
        return argb;
    }

    private static float square(float value) {
        return value * value;
    }

    // How far toward its rim glass facing a way out of the sign lies, eased: none where it faces straight out.
    private static float edge(float z) {
        float rim = 1 - Math.max(0, Math.min(1, z));
        return rim * rim;
    }

    // How much glass facing a way shines, from 0 to 1: most where it faces halfway between the eye and the light.
    private static float shine(float x, float y, float z) {
        float facing = Math.max(0, x * HALF_X + y * HALF_Y + z * HALF_Z);
        return (float) Math.pow(Math.min(1, facing), SHINE);
    }

    // Where a value lies between two edges, eased in and out: 0 at the first and before it, 1 at the second and after.
    private static float smoothstep(float from, float to, float value) {
        float t = Math.max(0, Math.min(1, (value - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    // A color moved a share of the way toward black.
    private static int towardBlack(int rgb, float share) {
        int r = Math.round((rgb >> 16 & 0xFF) * (1 - share));
        int g = Math.round((rgb >> 8 & 0xFF) * (1 - share));
        int b = Math.round((rgb & 0xFF) * (1 - share));
        return r << 16 | g << 8 | b;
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
