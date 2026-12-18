package dev.neonart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The boundaries the code keeps: each feature's rules know no level, loader or version tree; loaders are reached only
 * from their own halves; nothing shared or server-side loads a client class; and an integration is entered only by
 * name, so its mod stays optional. Each test names every file and import that crosses its boundary, and each boundary
 * is seen catching a crossing planted on purpose.
 */
class BoundariesTest {
    /** What a feature's rules may not import: the level, the server, the client, a version tree's names or a loader. */
    private static final Pattern LEVEL_LOADER_OR_VERSION =
        Pattern.compile("import (static )?(net\\.minecraft\\.(world|server|client)|dev\\.neonart\\.(mc|platform))\\.");
    private static final Pattern LOADER =
        Pattern.compile("import (static )?(net\\.neoforged|net\\.minecraftforge|net\\.fabricmc)\\.");
    /** A client class: the game's client, its renderer (blaze3d, which a dedicated server lacks) or a loader's. */
    private static final Pattern CLIENT = Pattern.compile("import (static )?(net\\.minecraft\\.client"
        + "|com\\.mojang\\.blaze3d|net\\.neoforged\\.neoforge\\.client|net\\.minecraftforge\\.client"
        + "|net\\.fabricmc\\.fabric\\.api\\.client)\\.");
    /** An integration's class, its mod's folder under compat in the second group. */
    private static final Pattern INTEGRATION =
        Pattern.compile("import (static )?dev\\.neonart\\.compat\\.([a-z0-9]+)\\.");

    /** The rules are the same on every version and unit-tested without a game, so they touch only their own world. */
    private static final Boundary RULES = new Boundary("A feature's rules import the level, a loader or a version tree",
        LEVEL_LOADER_OR_VERSION, (file, imported) -> inFolder(file, "rules"));
    /** Shared code compiles on every loader's nodes, each knowing only its own loader and that loader's platform. */
    private static final Boundary LOADERS = new Boundary("A loader is imported outside platform", LOADER,
        (file, imported) -> !inFolder(file, "platform"));
    /** A dedicated server has no client classes, so loading one from shared or server code crashes it. */
    private static final Boundary CLIENT_CLASSES = new Boundary("A client class is imported outside a client folder",
        CLIENT, (file, imported) -> !inFolder(file, "client"));
    /**
     * An integration's mod may be missing, so it is entered by its class's name once its mod is loaded, or the mod
     * finds it; imported from anywhere else, it would load the missing mod's classes and crash the game.
     */
    private static final Boundary INTEGRATIONS = new Boundary("An integration is imported from outside its own folder",
        INTEGRATION, (file, imported) -> !inFolder(file, imported.group(2)));

    /** A boundary: its crossing's name, the imports that may cross it, and whether one does from a file under src. */
    private record Boundary(String crossing, Pattern imports, BiPredicate<Path, Matcher> crosses) {
        /** Every import in these sources, by their paths under src, that crosses this boundary, with its file. */
        List<String> crossings(Map<Path, List<String>> sources) {
            List<String> found = new ArrayList<>();
            sources.forEach((file, lines) -> found.addAll(crossingsIn(file, lines)));
            return found;
        }

        /** Every import in one file that crosses this boundary. */
        private List<String> crossingsIn(Path file, List<String> lines) {
            List<String> found = new ArrayList<>();
            for (String line : lines) {
                Matcher imported = imports.matcher(line.strip());
                if (imported.lookingAt() && crosses.test(file, imported)) {
                    found.add(file + ": " + line.strip());
                }
            }
            return found;
        }
    }

    @Test
    void rulesKnowNoLevelLoaderOrVersionTree() throws IOException {
        assertNoneCross(RULES, Sources.codeTrees());
    }

    @Test
    void onlyPlatformImportsALoader() throws IOException {
        assertNoneCross(LOADERS, Sources.trees());
    }

    @Test
    void nothingSharedLoadsAClientClass() throws IOException {
        assertNoneCross(CLIENT_CLASSES, Sources.trees());
    }

    @Test
    void integrationsAreEnteredByName() throws IOException {
        assertNoneCross(INTEGRATIONS, Sources.trees());
    }

    /** The level imported into a rule is caught; into the block beside the rules, it is not. */
    @Test
    void aRuleImportingTheLevelIsCaught() {
        String level = "import net.minecraft.world.level.Level;";
        assertCaught(RULES, level, "main/java/dev/neonart/sign/rules/Stroke.java");
        assertLetBy(RULES, level, "main/java/dev/neonart/sign/SignBlockEntity.java");
    }

    /** A loader imported into shared code is caught; into its platform half, it is not. */
    @Test
    void aLoaderImportedOutsidePlatformIsCaught() {
        for (String loader : List.of("import net.neoforged.neoforge.common.NeoForge;",
            "import net.minecraftforge.common.MinecraftForge;", "import net.fabricmc.loader.api.FabricLoader;")) {
            assertCaught(LOADERS, loader, "main/java/dev/neonart/NeonArt.java");
            assertLetBy(LOADERS, loader, "main/java/dev/neonart/platform/neoforge/NeoForgeEntrypoint.java");
        }
    }

    /** The client, its renderer or a loader's client imported into a block entity is caught; in client, it is not. */
    @Test
    void aClientClassImportedIntoSharedCodeIsCaught() {
        for (String client : List.of("import net.minecraft.client.Minecraft;",
            "import com.mojang.blaze3d.vertex.VertexConsumer;",
            "import net.neoforged.neoforge.client.event.RenderLevelStageEvent;",
            "import net.minecraftforge.client.event.RenderLevelStageEvent;",
            "import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;")) {
            assertCaught(CLIENT_CLASSES, client, "main/java/dev/neonart/sign/SignBlockEntity.java");
            assertLetBy(CLIENT_CLASSES, client, "main/java/dev/neonart/sign/client/SignRenderer.java");
        }
    }

    /** Luminel's integration imported into a sign is caught; within its own folder, it is not. */
    @Test
    void anIntegrationImportedFromOutsideIsCaught() {
        String lights = "import dev.neonart.compat.luminel.client.LuminelLights;";
        assertCaught(INTEGRATIONS, lights, "main/java/dev/neonart/sign/client/SignRenderer.java");
        assertLetBy(INTEGRATIONS, lights, "test/java/dev/neonart/compat/luminel/client/LuminelLightsTest.java");
    }

    /** Fails naming every import in the Java files of these trees that crosses the boundary. */
    private static void assertNoneCross(Boundary boundary, List<Path> trees) throws IOException {
        List<String> found = boundary.crossings(Sources.javaSources(trees));
        assertTrue(found.isEmpty(), boundary.crossing() + ":\n" + String.join("\n", found));
    }

    /** Fails unless the boundary catches the import in a file at this path under src. */
    private static void assertCaught(Boundary boundary, String line, String file) {
        List<String> found = boundary.crossings(Map.of(Path.of(file), List.of(line)));
        assertEquals(1, found.size(), "missed: " + line + " in " + file);
    }

    /** Fails where the boundary catches the import in a file at this path under src. */
    private static void assertLetBy(Boundary boundary, String line, String file) {
        assertEquals(List.of(), boundary.crossings(Map.of(Path.of(file), List.of(line))), "caught: " + line);
    }

    /** Whether a file lies in a folder of that name, anywhere along its path. */
    private static boolean inFolder(Path file, String folder) {
        for (Path name : file.getParent()) {
            if (name.toString().equals(folder)) {
                return true;
            }
        }
        return false;
    }
}
