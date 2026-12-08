package dev.neonart.design;

import dev.neonart.NeonArt;
import dev.neonart.design.rules.Design;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import javax.annotation.Nullable;

/**
 * Work done for a sign's design off the thread that asks for it, as its mesh is built or its lights fitted: the design
 * it was asked for, the work in hand, and what was done for the design before, used until the work lands and let go
 * once it has. Asked again for the same design, or an equal one sent again as a chunk's update carries it, it keeps
 * the work in hand.
 *
 * @param <T> what the work makes of the design
 */
public record Building<T>(Design design, CompletableFuture<T> work, @Nullable T before) {
    /**
     * The work for a design: the work in hand where it was asked for that design or an equal one; otherwise begun on
     * an executor, what was done last kept until it lands. Work that fails is logged as what could not be done and
     * lands as nothing, what was done before kept.
     */
    public static <T> Building<T> of(@Nullable Building<T> was, Design design, Function<Design, T> work,
        Executor executor, String what) {
        if (was != null && was.design() == design) {
            return was.before() != null && was.work().getNow(null) != null ? new Building<>(design, was.work(), null)
                : was;
        }
        if (was != null && was.design().equals(design)) {
            return new Building<>(design, was.work(), was.before());
        }
        return new Building<>(design, begun(design, work, executor, what), was == null ? null : was.latest());
    }

    /**
     * The same design's work done again another way, as a mesh built coarser: begun on an executor, what was done last
     * kept until it lands.
     */
    public static <T> Building<T> redo(Building<T> was, Function<Design, T> work, Executor executor, String what) {
        return new Building<>(was.design(), begun(was.design(), work, executor, what), was.latest());
    }

    private static <T> CompletableFuture<T> begun(Design design, Function<Design, T> work, Executor executor,
        String what) {
        return CompletableFuture.supplyAsync(() -> work.apply(design), executor)
            .exceptionally(failure -> failed(what, failure));
    }

    @Nullable
    private static <T> T failed(String what, Throwable failure) {
        NeonArt.LOG.error("Could not {}", what, failure);
        return null;
    }

    /** What was done last: for the design asked for once it lands, for the one before until then; null for neither. */
    @Nullable
    public T latest() {
        T done = landed();
        return done != null ? done : before;
    }

    /** What the work asked for came to, once it lands; null until then, or where it failed. */
    @Nullable
    public T landed() {
        return work.getNow(null);
    }
}
