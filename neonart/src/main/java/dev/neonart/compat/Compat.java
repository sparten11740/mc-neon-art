package dev.neonart.compat;

import dev.neonart.BuildInfo;
import dev.neonart.NeonArt;
import dev.neonart.Platform;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.annotation.Nullable;

/**
 * The other mods Neon Art works with, each optional: an integration, under its mod's own package here, is entered only
 * where its mod is loaded, and named here by its class's name, so a node built without the mod (its integration's
 * sources left out, see integrations.gradle.kts) and a game without it never load a class that names the mod's. An
 * integration the mod present does not fit, as an older version with other classes would not, is skipped with a
 * warning rather than stopping the game.
 */
public final class Compat {
    /**
     * An integration: the mod's id, the class that enters it, which has a constructor taking nothing and takes the
     * platform of its half (the client's, or the shared one), and the version of the mod's API it was built against,
     * where only a version that fits it (VersionFit) may be worked with; none where any may.
     */
    private record Integration(String modId, String className, @Nullable String builtFor) {
    }

    /** Every integration of the shared half, entered on a client and on a server alike with the shared platform. */
    private static final List<Integration> COMMON_INTEGRATIONS = List.of(
        new Integration("common-protection-api", "dev.neonart.compat.protection.CommonProtectionClaims", null));

    /** Every integration of the client half, entered on a client only with the client's platform. */
    private static final List<Integration> CLIENT_INTEGRATIONS = List.of(
        new Integration("luminel", "dev.neonart.compat.luminel.client.LuminelLights", BuildInfo.luminelApi()),
        new Integration("iris", "dev.neonart.compat.iris.client.IrisPacks", null),
        new Integration("oculus", "dev.neonart.compat.iris.client.IrisPacks", null),
        new Integration("blockpilot", "dev.neonart.compat.blockpilot.client.BlockpilotCommands", null));

    private Compat() {
    }

    /**
     * Enters every integration of the shared half whose mod is loaded at a version it fits, as the {@link Consumer} of
     * the platform, which says what is loaded at which version; called as the mod starts, on a client and a server.
     */
    public static void initCommon(Platform platform) {
        COMMON_INTEGRATIONS.stream().filter(integration -> loadedToWorkWith(integration, platform::modVersion))
            .forEach(integration -> enter(integration, platform));
    }

    /**
     * Enters every integration of the client half whose mod is loaded at a version it fits, as the {@link Consumer}
     * of the client's platform, which says what is loaded at which version; called on a client only, so a server
     * never loads one.
     */
    public static <P> void initClient(P clientPlatform, Function<String, Optional<String>> versions) {
        CLIENT_INTEGRATIONS.stream().filter(integration -> loadedToWorkWith(integration, versions))
            .forEach(integration -> enter(integration, clientPlatform));
    }

    // Whether an integration's mod is loaded, at a version it works with.
    private static boolean loadedToWorkWith(Integration integration, Function<String, Optional<String>> versions) {
        Optional<String> loaded = versions.apply(integration.modId());
        return loaded.isPresent() && worksWith(integration.modId(), integration.builtFor(), loaded.get());
    }

    /**
     * Whether an integration built against a version of its mod's API, or none where any version does, works with the
     * version loaded; where it does not, says so: the mod is left be, never stopping the game. An empty version built
     * against is the build's fault, said as such.
     */
    static boolean worksWith(String modId, @Nullable String builtFor, String loaded) {
        if (builtFor == null || VersionFit.fits(builtFor, loaded)) {
            return true;
        }
        if (builtFor.isEmpty()) {
            NeonArt.LOG.error("Neon Art's build left out the {} version it was built for, so it leaves {} be", modId,
                modId);
            return false;
        }
        NeonArt.LOG.warn("Neon Art was built for {} {}, not the {} {} here, so it leaves {} be until it is updated",
            modId, builtFor, modId, loaded, modId);
        return false;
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
