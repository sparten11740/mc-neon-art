package dev.neonart.sign.rules;

/**
 * How far off a sign is drawn: while the box round all it draws lies within the reach of the camera across the ground,
 * by its nearest side or corner, as the game draws a beacon's beam and the world's chunks round the camera whatever
 * their height. So a wide sign shows as soon as its nearest end is in reach, and one high on a tower as long as the
 * ground under it.
 */
public final class SignReach {
    private SignReach() {
    }

    /**
     * Whether a box, from its least x and z to its most, lies within so many blocks of a camera at x, z across the
     * ground: by its nearest side or corner, at once where the camera stands over or under it.
     */
    public static boolean within(double minX, double minZ, double maxX, double maxZ, double x, double z,
        double blocks) {
        double acrossX = Math.max(0, Math.max(minX - x, x - maxX));
        double acrossZ = Math.max(0, Math.max(minZ - z, z - maxZ));
        return acrossX * acrossX + acrossZ * acrossZ <= blocks * blocks;
    }
}
