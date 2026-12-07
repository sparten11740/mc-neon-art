package dev.neonart;

/**
 * What Neon Art asks of the loader it runs on. Each loader's half of the mod (in {@code dev.neonart.platform}) is one
 * and hands itself to {@link NeonArt#init} as the loader starts the mod, so nothing else in the mod names a loader. It
 * grows with what the features need of the loader: registering their blocks, block entities and items, say.
 */
public interface Platform {
    /** The loader's name, as players know it. */
    String name();
}
