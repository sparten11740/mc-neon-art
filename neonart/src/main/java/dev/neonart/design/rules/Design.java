package dev.neonart.design.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * A neon sign's drawing: its size in blocks across and up, the tubes drawn on its grid, what stands behind them and how
 * it answers redstone.
 * Held to {@link Limits} as it is made, so every design the game holds keeps them: its size, its tubes and points
 * counted, and every point on its grid, from 0 to {@link Limits#PIXELS} times its width across and its height up.
 */
public record Design(int width, int height, List<Tube> tubes, Backing backing, Switching switching) {
    public Design {
        if (!Limits.sizeFits(width, height)) {
            throw new IllegalArgumentException("a design " + width + " by " + height + " blocks, past the limits");
        }
        tubes = List.copyOf(tubes);
        if (tubes.size() > Limits.MAX_TUBES) {
            throw new IllegalArgumentException("a design of " + tubes.size() + " tubes, more than " + Limits.MAX_TUBES);
        }
        int points = tubes.stream().mapToInt(tube -> tube.points().size()).sum();
        if (points > Limits.MAX_POINTS) {
            throw new IllegalArgumentException("a design of " + points + " points, more than " + Limits.MAX_POINTS);
        }
        int across = width * Limits.PIXELS;
        int up = height * Limits.PIXELS;
        if (!tubes.stream().allMatch(tube -> tube.fitsWithin(across, up))) {
            throw new IllegalArgumentException("a tube off the grid of " + across + " by " + up + " pixels");
        }
        if (backing == null) {
            throw new IllegalArgumentException("a design with no backing");
        }
        if (switching == null) {
            throw new IllegalArgumentException("a design with no switching");
        }
    }

    /** A design of a size with nothing drawn on it yet, always on. */
    public static Design blank(int width, int height) {
        return new Design(width, height, List.of(), Backing.NONE, Switching.ALWAYS_ON);
    }

    /** The grid's pixels across. */
    public int pixelsAcross() {
        return width * Limits.PIXELS;
    }

    /** The grid's pixels up. */
    public int pixelsUp() {
        return height * Limits.PIXELS;
    }

    /** Whether the design has nothing drawn on it. */
    public boolean isBlank() {
        return tubes.isEmpty();
    }

    /** How many points its tubes hold in all. */
    public int pointCount() {
        return tubes.stream().mapToInt(tube -> tube.points().size()).sum();
    }

    /** Whether a tube could be added, within the limits on tubes and points. */
    public boolean hasRoomFor(Tube tube) {
        return tubes.size() < Limits.MAX_TUBES && pointCount() + tube.points().size() <= Limits.MAX_POINTS;
    }

    /** The same design with other tubes. */
    public Design withTubes(List<Tube> newTubes) {
        return new Design(width, height, newTubes, backing, switching);
    }

    /** The same design with a tube added at the end, drawn over the others. */
    public Design withTube(Tube tube) {
        List<Tube> more = new ArrayList<>(tubes);
        more.add(tube);
        return withTubes(more);
    }

    /** The same design with another backing. */
    public Design withBacking(Backing newBacking) {
        return new Design(width, height, tubes, newBacking, switching);
    }

    /** The same design answering redstone another way. */
    public Design withSwitching(Switching newSwitching) {
        return new Design(width, height, tubes, backing, newSwitching);
    }

    /**
     * The design at another size, from the same lower left corner, keeping the tubes that still lie wholly on its grid
     * and dropping the rest.
     */
    public Design resized(int newWidth, int newHeight) {
        int across = newWidth * Limits.PIXELS;
        int up = newHeight * Limits.PIXELS;
        return new Design(newWidth, newHeight, tubes.stream().filter(tube -> tube.fitsWithin(across, up)).toList(),
            backing, switching);
    }
}
