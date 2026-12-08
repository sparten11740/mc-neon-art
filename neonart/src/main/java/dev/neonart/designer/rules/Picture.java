package dev.neonart.designer.rules;

/** A picture for a texture: its size in texels and its texels as ARGB, row by row from the top. */
public interface Picture {
    /** The picture's width in texels. */
    int width();

    /** The picture's height in texels. */
    int height();

    /** The picture's texels, as ARGB, row by row from the top: the picture's own, not to be changed. */
    int[] pixels();
}
