package dev.neonart.compat;

import dev.neonart.NeonArt;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The other mods Neon Art works with, each optional: an integration, under its mod's own package here, is entered only
 * where its mod is loaded, and named here by its class's name, so a node built without the mod (its integration's
 * sources left out, see integrations.gradle.kts) and a game without it never load a class that names the mod's. An
 * integration the mod present does not fit, as an older version with other classes would not, is skipped with a
 * warning rather than stopping the game.
 */
public final class Compat {
    /**
     * An integration: the mod's id, and the class that enters it, which has a constructor taking nothing and takes the
     * client's platform.
     */
    private record Integration(String modId, String className) {
    }

    /** Every integration of the client half, entered on a client only with the client's platform. */
    private static final List<Integration> CLIENT_INTEGRATIONS = List.of(
        new Integration("luminel", "dev.neonart.compat.luminel.client.LuminelLights"),
        new Integration("blockpilot", "dev.neonart.compat.blockpilot.client.BlockpilotCommands"));

    private Compat() {
    }

    /**
     * Enters every integration of the client half whose mod is loaded, as the {@link Consumer} of the client's
     * platform, which says what is loaded; called on a client only, so a server never loads one.
     */
    public static <P> void initClient(P clientPlatform, Predicate<String> loaded) {
        CLIENT_INTEGRATIONS.stream().filter(integration -> loaded.test(integration.modId()))
            .forEach(integration -> enter(integration, clientPlatform));
    }

    /**
     * Enters an integration; where this jar was built without it, as a node with nothing of the mod's to compile
     * against is, says so and goes on.
     */
    @SuppressWarnings("unchecked")
    private static <P> void enter(Integration integration, P platform) {
        try {
            ((Consumer<P>) Class.forName(integration.className()).asSubclass(Consumer.class).getConstructor()
                .newInstance()).accept(platform);
            NeonArt.LOG.info("Neon Art works with {}", integration.modId());
        } catch (ClassNotFoundException e) {
            NeonArt.LOG.info("Neon Art was built without its {} integration, so it leaves {} be", integration.modId(),
                integration.modId());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            NeonArt.LOG.warn("Neon Art could not work with {} as it is here", integration.modId(), e);
        }
    }
}
