package dev.neonart.design.rules;

/** Numbers held within bounds, as Java 21's {@code Math.clamp} holds them: Minecraft 1.20.1 runs on Java 17. */
public final class Numbers {
    private Numbers() {
    }

    /** A value, or the nearer bound where it lies outside them. */
    public static int clamp(int value, int least, int most) {
        return Math.min(most, Math.max(value, least));
    }

    /** A value, or the nearer bound where it lies outside them. */
    public static float clamp(float value, float least, float most) {
        return Math.min(most, Math.max(value, least));
    }

    /** A value, or the nearer bound where it lies outside them. */
    public static double clamp(double value, double least, double most) {
        return Math.min(most, Math.max(value, least));
    }
}
