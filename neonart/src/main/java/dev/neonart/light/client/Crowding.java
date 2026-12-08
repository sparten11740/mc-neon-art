package dev.neonart.light.client;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * Which signs' halos go over the light, frame by frame, as a batch holds only so many quads a frame: the nearest first,
 * each whole or not at all. A sign finding no room is crowded: it draws its glow in the frame's pass from the next
 * frame, for at least {@link #DWELL} frames, and goes back over the light only where its quads fit with a quarter more
 * to spare, held for meanwhile so a farther sign does not take its room. So a sign at the edge of the room moves at
 * most once a second or so, not each frame the room or its own quads change; a crowded sign out of view for a while
 * keeps its dwell. A sign with nothing to write is never crowded. Signs are known weakly, by identity.
 *
 * @param <T> what a sign is known by
 */
final class Crowding<T> {
    /** The fewest frames a crowded sign draws its glow in the pass before it may go back over the light. */
    static final int DWELL = 20;

    /** A sign drawn this frame, with its halo's quads at any strength. */
    record Drawn<T>(T sign, int quads) {
    }

    // Each crowded sign, by the frame it was crowded in.
    private final Map<T, Long> crowded = new WeakHashMap<>();
    private long frame;

    /** Whether a sign's glow is left out of the frame's pass, for its halo over the light: not while it is crowded. */
    boolean leftOut(T sign) {
        return !crowded.containsKey(sign);
    }

    /**
     * One frame: the signs drawn, nearest first, each written whole where its glow was left out and there is room,
     * held room for where it goes back over the light next frame, and crowded where there is none. The signs crowded.
     */
    Set<T> next(List<Drawn<T>> drawn, IntPredicate room, Consumer<T> write) {
        frame++;
        Set<T> now = new HashSet<>();
        int held = 0;
        for (Drawn<T> sign : drawn) {
            Long since = crowded.get(sign.sign());
            if (sign.quads() > 0 && (waiting(since) || !room.test(held + needs(sign, since)))) {
                now.add(sign.sign());
            } else if (since == null) {
                write.accept(sign.sign());
            } else {
                held += sign.quads();
            }
        }
        Set<T> asked = new HashSet<>();
        drawn.forEach(sign -> asked.add(sign.sign()));
        crowded.entrySet().removeIf(sign -> asked.contains(sign.getKey()) ? !now.contains(sign.getKey())
            : !waiting(sign.getValue()));
        now.forEach(sign -> crowded.putIfAbsent(sign, frame));
        return now;
    }

    // Whether a sign crowded since a frame must stay in the pass still.
    private boolean waiting(Long since) {
        return since != null && frame - since < DWELL;
    }

    // The room a sign needs: its quads, and a quarter more to go back over the light.
    private static int needs(Drawn<?> sign, Long since) {
        return since == null ? sign.quads() : sign.quads() + (sign.quads() + 3) / 4;
    }
}
