package dev.neonart.light.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * Which signs' halos go over the light this frame, and which of those keep part of their halo as their lights show
 * whole ({@code HaloShares.KEEP}). First each sign's halo as it would give way whole, its owed quads, as {@link
 * Crowding} lets them: the nearest first, each whole or not at all, so the glow a light left out or fading in stands
 * in for goes first. Then, of the signs going over the light, the nearest first, the more quads each takes to keep
 * part of its halo, in the room the owed quads leave and at most {@link #KEPT_QUADS} a frame in all, by a second
 * Crowding, so a sign moves between keeping and giving way no faster than its dwell. A sign whose kept quads find no
 * room gives its halo way whole, as before anything was kept: keeping never crowds a sign into the frame's pass, nor
 * takes another sign's owed room. Signs are known weakly, by identity.
 *
 * @param <T> what a sign is known by
 */
final class HaloRoom<T> {
    /**
     * The most quads a frame every sign's kept halo takes together: an eighth of the 8,192 a frame Luminel
     * (1.0.0-alpha.10) holds for every mod's drawings, leaving the rest to the halos owed and to the other mods.
     */
    static final int KEPT_QUADS = 1024;

    /** A sign drawn this frame: its halo's quads giving way whole, and how many more it takes to keep part of it. */
    record Drawn<T>(T sign, int owed, int kept) {
    }

    /**
     * A frame's plan: the signs whose halos go over the light, the nearest first, those of them keeping part of it,
     * how many signs were crowded into the frame's pass, and how many of those over the light gave their halo way
     * whole for want of room to keep it.
     */
    record Planned<T>(List<T> over, Set<T> keeping, int crowded, int unkept) {
    }

    private final Crowding<T> crowding = new Crowding<>();
    private final Crowding<T> keeping = new Crowding<>();

    /** Whether a sign's glow is left out of the frame's pass, for its halo over the light: not while it is crowded. */
    boolean leftOut(T sign) {
        return crowding.leftOut(sign);
    }

    /** One frame: the signs drawn, nearest first, planned in a batch with room for so many more quads. */
    Planned<T> next(List<Drawn<T>> drawn, IntPredicate room) {
        Map<T, Drawn<T>> bySign = new HashMap<>();
        drawn.forEach(sign -> bySign.put(sign.sign(), sign));
        List<T> over = new ArrayList<>();
        int[] owed = {0};
        Consumer<T> goesOver = sign -> {
            over.add(sign);
            owed[0] += bySign.get(sign).owed();
        };
        int crowded = crowding.next(drawn.stream().map(sign -> new Crowding.Drawn<>(sign.sign(), sign.owed())).toList(),
            quads -> room.test(owed[0] + quads), goesOver).size();
        Set<T> keeps = new HashSet<>();
        int[] kept = {0};
        Consumer<T> keepsPart = sign -> {
            keeps.add(sign);
            kept[0] += bySign.get(sign).kept();
        };
        IntPredicate keptRoom = quads -> kept[0] + quads <= KEPT_QUADS && room.test(owed[0] + kept[0] + quads);
        int unkept = keeping.next(over.stream().map(sign -> new Crowding.Drawn<>(sign, bySign.get(sign).kept()))
            .toList(), keptRoom, keepsPart).size();
        return new Planned<>(over, keeps, crowded, unkept);
    }
}
