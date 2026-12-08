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

// What every loader's build tells its GameTest run: where they leave word that every test played.
val played = layout.buildDirectory.file("gametest/played").get().asFile
extra["gameTestProperties"] = mapOf(
    "neonart.played" to played.path,
)
// A GameTest run fails unless its tests left word that they played: a game that never started, or stopped as its mods
// loaded, ends its run without playing a test, and some loaders call that a success.
tasks.matching { it.name == "runGameTestServer" || it.name == "runGameTest" }.configureEach {
    doFirst { played.delete() }
    doLast {
        if (!played.exists()) {
            throw GradleException("The GameTests never played: the game did not start, or stopped as mods loaded")
        }
    }
}
// The other loader's half of dev/neonart/platform (its entry points, event wiring and GameTest glue) is left out of the
// node's build.
val otherLoader = if (loader == "fabric") "neoforge" else "fabric"
val otherHalf = "dev/neonart/platform/$otherLoader/**"
val treeDir = parent!!.projectDir
// What tools/generate_resources.mjs writes for this node's data format, for the mod and for its GameTests.
val dataFormat = property("data_format").toString()
val sourceSets = the<SourceSetContainer>()
sourceSets.named("main") {
    java.exclude(otherHalf)
    resources.srcDir(treeDir.resolve("src/generated/$dataFormat"))
}
// The GameTests, whichever way the loader's build makes their source set.
sourceSets.matching { it.name == "gametest" }.all {
    java.exclude(otherHalf)
    resources.srcDir(treeDir.resolve("src/gametest/generated/$dataFormat"))
}
// The classes that override Minecraft's for this node's range of versions: one tree per range.
apply(from = treeDir.resolve("version-sources.gradle.kts"))

repositories {
    mavenCentral()
}

// The Luminel API Neon Art is built against, and the Luminel versions its metadata accepts: an alpha, or any other
// prerelease, alone, as the next may change the API; a release up to the next version that may change it, the
// next minor while Luminel is 0.x, the next major after, as Maven and Fabric count a version's alphas before it.
val luminelApi = parent!!.property("luminel_api_version").toString()
val luminelPinned = luminelApi.contains('-')
val luminelNextBreak = luminelApi.substringBefore('-').split('.').let { (major, minor) ->
    if (major == "0") "0.${minor.toInt() + 1}" else "${major.toInt() + 1}.0"
}
val luminelRange = if (luminelPinned) "[$luminelApi]" else "[$luminelApi,$luminelNextBreak-alpha)"
val luminelSuggests = if (luminelPinned) luminelApi else ">=$luminelApi <$luminelNextBreak.0-"
val luminelBreaks = listOf("<$luminelApi", if (luminelPinned) ">$luminelApi" else ">=$luminelNextBreak.0-")
    .joinToString(", ") { "\"$it\"" }

// The mod's own properties, which every loader's metadata template takes beside its loader's own.
extra["modMetadata"] = mapOf(
    "mod_id" to modId,
    "mod_name" to parent!!.property("mod_name").toString(),
    "mod_version" to modVersion,
    "mod_license" to rootProject.property("mod_license").toString(),
    "luminel_version_range" to luminelRange,
    "luminel_suggests" to luminelSuggests,
    "luminel_breaks" to luminelBreaks,
)

tasks.named<Test>("test") {
    useJUnitPlatform()
    // The sources, rules and settings as checked in, which the tests about the code itself read (BoundariesTest, and
    // RenameRulesTest the rename rules and the checked-in node): inputs of the task too, so that changing them runs
    // those tests again rather than taking a result from the build cache.
    systemProperty("neonart.project", treeDir.path)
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
