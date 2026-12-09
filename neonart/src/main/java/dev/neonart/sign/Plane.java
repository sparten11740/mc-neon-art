package dev.neonart.sign;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * The plane a sign lies in: upright, on a wall or free, or flat, lying on a floor or under a ceiling. Its cells keep it
 * in their state ({@link SignBlock#PLANE}), as each finds its anchor along the plane; signs saved before it came load
 * upright.
 */
public enum Plane implements StringRepresentable {
    UPRIGHT,
    FLOOR,
    CEILING;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
