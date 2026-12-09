// The other mods Neon Art works with, each optional, and the mods run beside it in development. Applied by every
// loader's build after it sets extra["integrationRuntime"], the configuration that remaps a mod's jar to the
// development names where its loader needs it.

// Luminel, whose colored light the signs cast, has one API jar for every node it serves, dev.luminel:luminel-api, in
// no public repository yet: a node whose gradle.properties says `luminel=true` compiles compat/luminel against it from
// the local Maven repository, where `./gradlew :luminel-api:publishToMavenLocal` in Luminel's repository puts it.
// Without it there, as on CI, the integration is left out, and that node's signs keep their own glow beside Luminel
// too. Its unit tests run against Luminel's test kit, dev.luminel:luminel-api-testkit, where `./gradlew
// :luminel-api-testkit:publishToMavenLocal` has put it beside the API, and are left out without it.
// -Pneonart.requireLuminel refuses a build missing either instead, for one meant to have the integration and its tests.
// Both are pinned to that version alone, as an alpha's API changes from one to the next.
val luminelVersion = parent!!.property("luminel_api_version").toString()
val luminelApi = "dev.luminel:luminel-api:[$luminelVersion]"
val luminelTestKit = "dev.luminel:luminel-api-testkit:[$luminelVersion]"
val mavenLocalRepository = System.getProperty("maven.repo.local") ?: "${System.getProperty("user.home")}/.m2/repository"
val luminelApiHere = file("$mavenLocalRepository/dev/luminel/luminel-api/$luminelVersion").isDirectory
val luminelTestKitHere = file("$mavenLocalRepository/dev/luminel/luminel-api-testkit/$luminelVersion").isDirectory
val luminelNode = findProperty("luminel")?.toString() == "true"
val luminelRequired = luminelNode && providers.gradleProperty("neonart.requireLuminel").isPresent
if (luminelRequired && !luminelApiHere) {
    throw GradleException("$luminelApi is not in the local Maven repository, $mavenLocalRepository: run ./gradlew " +
        ":luminel-api:publishToMavenLocal in Luminel's repository, or build without -Pneonart.requireLuminel")
}
if (luminelRequired && !luminelTestKitHere) {
    throw GradleException("$luminelTestKit is not in the local Maven repository, $mavenLocalRepository: run " +
        "./gradlew :luminel-api-testkit:publishToMavenLocal in Luminel's repository, or build without " +
        "-Pneonart.requireLuminel")
}
if (luminelNode && luminelApiHere) {
    repositories {
        mavenLocal {
            content { includeGroup("dev.luminel") }
        }
    }
    dependencies { add("compileOnly", luminelApi) }
} else {
    the<SourceSetContainer>().named("main") { java.exclude("dev/neonart/compat/luminel/**") }
}
if (luminelNode && luminelApiHere && luminelTestKitHere) {
    dependencies { add("testImplementation", luminelTestKit) }
} else {
    the<SourceSetContainer>().named("test") { java.exclude("dev/neonart/compat/luminel/**") }
}

// The Common Protection API, eu.pb4:common-protection-api, which most Fabric claim mods implement, asked whether a
// player may place each cell of a sign (compat/protection): a Fabric node's `common_protection_api` names the version
// it compiles against, from Nucleoid's Maven repository, 1.0.0 (in intermediary names, remapped) up to 1.21.x and 2.0.0
// (in Mojang's) on 26.x, and puts it in its development runs, where the GameTests' make-believe claim mod registers
// through it. Without the property, as on NeoForge, whose place event shows a claim mod every cell, the integration
// and its GameTests are left out.
val commonProtectionApi = findProperty("common_protection_api")?.toString()
if (commonProtectionApi != null) {
    repositories {
        exclusiveContent {
            forRepository {
                maven("https://maven.nucleoid.xyz") { name = "Nucleoid" }
            }
            filter { includeModule("eu.pb4", "common-protection-api") }
        }
    }
    // The API alone: its own Fabric Loader dependency would put a second loader in the runs.
    val runtime = extra["integrationRuntime"].toString()
    val api = "eu.pb4:common-protection-api:$commonProtectionApi"
    dependencies {
        add(if (runtime == "modLocalRuntime") "modCompileOnly" else "compileOnly", api) { isTransitive = false }
        add(runtime, api) { isTransitive = false }
    }
} else {
    the<SourceSetContainer>().named("main") { java.exclude("dev/neonart/compat/protection/**") }
    the<SourceSetContainer>().matching { it.name == "gametest" }.all {
        java.exclude("dev/neonart/gametest/ClaimGameTests.java")
    }
}

// Blockpilot, which plays the development client in the play tests (tools/playtest.mjs), takes commands other mods add
// through its API jar, dev.blockpilot:blockpilot-api, which holds nothing of Minecraft's or a loader's and is in no
// public repository: compat/blockpilot adds Neon Art's (neonart:halos, what the eye cannot tell from a frame), compiled
// against it from the local Maven repository, where `./gradlew :blockpilot-api:publishToMavenLocal` in Blockpilot's
// repository puts it, and left out without it there, as on CI. Entered only where Blockpilot is loaded.
val blockpilotApiVersion = parent!!.property("blockpilot_api_version").toString()
if (file("$mavenLocalRepository/dev/blockpilot/blockpilot-api/$blockpilotApiVersion").isDirectory) {
    repositories {
        mavenLocal {
            // The API alone: Blockpilot's own jar for the runs comes from its releases (blockpilot.gradle.kts), so a
            // stale one in the local repository is never taken.
            content { includeModule("dev.blockpilot", "blockpilot-api") }
        }
    }
    dependencies { add("compileOnly", "dev.blockpilot:blockpilot-api:$blockpilotApiVersion") }
} else {
    the<SourceSetContainer>().named("main") { java.exclude("dev/neonart/compat/blockpilot/**") }
}

// Other mods to run beside Neon Art in a node's development runs for a while: Sodium and Iris for a look under
// shaders, say, or Luminel's jar for the node, built locally, for its integration's play test.
// -Pneonart.runMods=<Modrinth project>:<version> or <a jar's whole path>,... (tools/playtest.mjs --mods) names them;
// nothing names them otherwise, so they never reach a build. Taken this way, a mod is remapped where the loader's
// development runs need it, as on Fabric up to 1.21.11, a local jar served from its own folder as a module, which
// Loom's remapping takes. On NeoForge a mod that carries itself inside its own jar, as Sodium does, does not start
// from here: its jar goes in the node's run/mods instead. Only the node whose task the run names takes them
// (:neonart:<node>:runClient): every node is set up on every run, and a jar made for another loader or version would
// fail another node's setup.
val runModsHere = gradle.startParameter.taskNames.any { it.startsWith("${project.path}:") }
val runMods = findProperty("neonart.runMods")?.toString().orEmpty().split(",").map { it.trim() }
    .filter { it.isNotEmpty() && runModsHere }
val localMods = runMods.filter { it.endsWith(".jar") }.map { file(it) }
repositories {
    if (runMods.any { !it.endsWith(".jar") }) {
        exclusiveContent {
            forRepository {
                maven("https://api.modrinth.com/maven") { name = "Modrinth" }
            }
            filter { includeGroup("maven.modrinth") }
        }
    }
    if (localMods.isNotEmpty()) {
        exclusiveContent {
            forRepository {
                flatDir {
                    name = "Local mods"
                    dirs(localMods.map { it.parentFile })
                }
            }
            filter { includeGroup("neonart.local") }
        }
    }
}
// A local jar's version: the first 16 hex digits of the SHA-256 of what it holds. Loom keeps a mod's remap by its name
// and version, so a jar built again under the same file name, versioned alike, would run the first one's remap: old
// code under the new build's name (Glowline, 26 Nov 2026).
fun heldVersion(jar: File) = java.security.MessageDigest.getInstance("SHA-256").digest(jar.readBytes())
    .joinToString("") { "%02x".format(it) }.take(16)
val runtimeConfiguration = extra["integrationRuntime"].toString()
for (mod in runMods) {
    val jar = file(mod)
    val notation = if (mod.endsWith(".jar")) "neonart.local:${jar.nameWithoutExtension}:${heldVersion(jar)}"
        else "maven.modrinth:$mod"
    dependencies { add(runtimeConfiguration, notation) { isTransitive = false } }
}
