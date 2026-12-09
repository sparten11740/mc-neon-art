package dev.neonart;

import dev.neonart.compat.Compat;
import dev.neonart.net.DesignPackets;
import dev.neonart.sign.Signs;
import dev.neonart.survival.SignCosts;
import javax.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Neon Art, neon signs you draw yourself, whose glow lights the walls round them in its own color (see docs/plan.md).
 * The shared half of the mod: each loader's entry point (in {@code dev.neonart.platform}) starts it once the game loads
 * it, on the client and on a dedicated server alike.
 */
public final class NeonArt {
    /** The mod's id: its namespace for blocks, items and assets. */
    public static final String MOD_ID = "neonart";
    /** The version of Neon Art's own packets, which NeoForge has a client and a server agree on. */
    public static final String PROTOCOL = "1";
    /** Where the mod logs, under its own name. */
    public static final Logger LOG = LoggerFactory.getLogger("Neon Art");
    /** The loader the mod started on, by its name as players know it; null until it has started. */
    @Nullable
    private static volatile String loadedOn;

    private NeonArt() {
    }

    /**
     * Starts the mod on the loader whose platform is given. Its log line is what the play tests and the production boot
     * checks look for, to know the mod loaded.
     */
    public static void init(Platform platform) {
        Signs.register(platform);
        DesignPackets.register(platform);
        SignCosts.register(platform);
        Compat.initCommon(platform);
        loadedOn = platform.name();
        LOG.info("Neon Art loaded on {}", platform.name());
    }

    /** The loader the mod started on, by its name as players know it, or null where it has not started. */
    @Nullable
    public static String loadedOn() {
        return loadedOn;
    }
}
