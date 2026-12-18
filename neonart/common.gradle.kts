// What every node's build does alike: its identity, Java, license and tests, and its maven coordinates. The
// loader's own build script applies this and keeps what only that loader needs.
val modId = parent!!.property("mod_id").toString()
val modVersion = parent!!.property("mod_version").toString()
val minecraft = property("minecraft_version").toString()
val loader = name.substringAfterLast('-')

version = "$modVersion+$minecraft-$loader"
group = parent!!.property("mod_group_id").toString()

the<BasePluginExtension>().archivesName = modId

the<JavaPluginExtension>().toolchain.languageVersion =
    JavaLanguageVersion.of(property("java_version").toString().toInt())

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

// Include the mod ID so the license has a unique name on the classpath.
tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE")) { rename { "${it}_$modId" } }
}

dependencies {
    "testImplementation"(platform("org.junit:junit-bom:5.11.4"))
    "testImplementation"("org.junit.jupiter:junit-jupiter")
    "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
}

// What every loader's build tells its GameTest run: where they leave word that every test played, the save fixtures
// frozen at releases, where this node's GameTests record its own and the commit built (SaveFixtures;
// tools/fixtures.mjs freezes them).
val played = layout.buildDirectory.file("gametest/played").get().asFile
val fixtureRecord = layout.buildDirectory.dir("fixture").get().asFile
val fixturePending = layout.buildDirectory.dir("fixture-pending").get().asFile
// The commit built, marked dirty where the tree has changes not committed, so a recording is frozen only as its own.
fun git(vararg args: String) = providers.exec {
    workingDir = rootDir
    commandLine("git", *args)
    isIgnoreExitValue = true
}.standardOutput.asText.get().trim()
val commit = git("rev-parse", "HEAD") + if (git("status", "--porcelain").isEmpty()) "" else "-dirty"
extra["gameTestProperties"] = mapOf(
    "neonart.played" to played.path,
    "neonart.fixtures" to parent!!.projectDir.resolve("src/test/resources/fixtures").path,
    "neonart.fixtureRecord" to fixtureRecord.path,
    "neonart.commit" to commit,
)
// A GameTest run fails unless its tests left word that they played: a game that never started, or stopped as its mods
// loaded, ends its run without playing a test, and some loaders call that a success. A recording left by an earlier
// run is taken away first, so one stopped halfway leaves none to freeze.
tasks.matching { it.name == "runGameTestServer" || it.name == "runGameTest" }.configureEach {
    doFirst {
        played.delete()
        fixtureRecord.deleteRecursively()
        fixturePending.deleteRecursively()
    }
    doLast {
        if (!played.exists()) {
            throw GradleException("The GameTests never played: the game did not start, or stopped as mods loaded")
        }
    }
}
// The halves of dev/neonart/platform each loader's build takes: its own, and forgelike/ for NeoForge and Forge alike.
// The other loaders' halves (their entry points, event wiring and GameTest glue) are left out of the node's build.
val platformHalves = mapOf(
    "fabric" to setOf("fabric"),
    "neoforge" to setOf("neoforge", "forgelike"),
    "forge" to setOf("forge", "forgelike"),
)
val otherHalves = (platformHalves.values.flatten().toSet() - platformHalves.getValue(loader))
    .map { "dev/neonart/platform/$it/**" }
val treeDir = parent!!.projectDir
// What tools/generate_resources.mjs writes for this node's data format, for the mod and for its GameTests.
val dataFormat = property("data_format").toString()
val sourceSets = the<SourceSetContainer>()
sourceSets.named("main") {
    java.exclude(otherHalves)
    resources.srcDir(treeDir.resolve("src/generated/$dataFormat"))
}
// The GameTests, whichever way the loader's build makes their source set.
sourceSets.matching { it.name == "gametest" }.all {
    java.exclude(otherHalves)
    resources.srcDir(treeDir.resolve("src/gametest/generated/$dataFormat"))
}
// The classes that override Minecraft's for this node's range of versions: one tree per range.
apply(from = treeDir.resolve("version-sources.gradle.kts"))

repositories {
    mavenCentral()
}

// The Luminel API Neon Art is built against, written beside BuildInfo for the code: Compat enters the Luminel
// integration only with a Luminel that fits it (compat/VersionFit), and the metadata accepts any, so another
// Luminel never stops the game; the signs keep their own glow with it.
val luminelApi = parent!!.property("luminel_api_version").toString()
val generateBuildInfo = tasks.register<ProcessResources>("generateBuildInfo") {
    val properties = mapOf("luminel_api_version" to luminelApi)
    inputs.properties(properties)
    expand(properties)
    from(treeDir.resolve("src/main/templates")) {
        include("dev/neonart/build.properties")
    }
    into(layout.buildDirectory.dir("generated/sources/buildInfo"))
}
sourceSets.named("main") {
    resources.srcDir(generateBuildInfo)
}

// The mod's own properties, which every loader's metadata template takes beside its loader's own.
extra["modMetadata"] = mapOf(
    "mod_id" to modId,
    "mod_name" to parent!!.property("mod_name").toString(),
    "mod_version" to modVersion,
    "mod_license" to rootProject.property("mod_license").toString(),
)

tasks.named<Test>("test") {
    useJUnitPlatform()
    // The sources, rules and settings as checked in, which the tests about the code itself read (BoundariesTest, and
    // RenameRulesTest the rename rules and the checked-in node): inputs of the task too, so that changing them runs
    // those tests again rather than taking a result from the build cache.
    systemProperty("neonart.project", treeDir.path)
    // The Luminel API built against, which BuildInfoTest finds read back from what generateBuildInfo wrote.
    systemProperty("neonart.luminelApi", luminelApi)
    inputs.files(
        fileTree(treeDir.resolve("src")) { include("**/*.java") },
        treeDir.resolve("stonecutter.gradle.kts"),
        rootProject.file("settings.gradle.kts"),
    ).withPropertyName("sources").withPathSensitivity(PathSensitivity.RELATIVE)
}

// mavenLocal() coordinates for other mods' dev environments: dev.neonart:neonart-<loader>:<version>+<minecraft>.
pluginManager.withPlugin("maven-publish") {
    configure<PublishingExtension> {
        publications {
            register<MavenPublication>("mod") {
                artifactId = "$modId-$loader"
                version = "$modVersion+$minecraft"
                from(components["java"])
            }
        }
    }
}
