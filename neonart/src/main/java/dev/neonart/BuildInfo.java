package dev.neonart;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * What the code knows of its build, written beside this class by common.gradle.kts as build.properties: the Luminel
 * API it was compiled against, which Compat checks the Luminel loaded against.
 */
public final class BuildInfo {
    private static final Properties PROPERTIES = load();

    private BuildInfo() {
    }

    /** The version of luminel-api this jar was compiled against; empty where the build left it out. */
    public static String luminelApi() {
        return PROPERTIES.getProperty("luminel_api_version", "");
    }

    // build.properties, or nothing where it is missing, said once.
    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = BuildInfo.class.getResourceAsStream("build.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            NeonArt.LOG.warn("Neon Art could not read what it was built against", e);
        }
        return properties;
    }
}
