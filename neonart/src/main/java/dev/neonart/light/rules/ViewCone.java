package dev.neonart.light.rules;

/**
 * A cone round a camera's picture, wide enough to hold all of it: from the camera's place, along the way it looks, out
 * to the angle of the picture's corners. A ball is seen where any of it lies inside, so a sign at the picture's edge
 * counts and one behind the camera or off to its side does not.
 */
public record ViewCone(double x, double y, double z, double aheadX, double aheadY, double aheadZ, double halfAngle) {
    /**
     * The cone of a camera at a place, looking along a direction of any length, with a field of view in degrees from
     * the picture's top to its bottom, and a picture so many times as wide as it is high.
     */
    public static ViewCone of(double x, double y, double z, double aheadX, double aheadY, double aheadZ, double fov,
        double aspect) {
        double length = Math.sqrt(aheadX * aheadX + aheadY * aheadY + aheadZ * aheadZ);
        double tall = Math.tan(Math.toRadians(fov) / 2);
        double corner = Math.atan(tall * Math.sqrt(1 + aspect * aspect));
        return new ViewCone(x, y, z, aheadX / length, aheadY / length, aheadZ / length, corner);
    }

    /** Whether any of a ball, by its center and radius, lies in the cone. */
    public boolean sees(double centerX, double centerY, double centerZ, double radius) {
        double dx = centerX - x;
        double dy = centerY - y;
        double dz = centerZ - z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance <= radius) {
            return true;
        }
        double off = Math.acos(Math.clamp((dx * aheadX + dy * aheadY + dz * aheadZ) / distance, -1, 1));
        return off - Math.asin(radius / distance) <= halfAngle;
    }
}
