package dev.neonart.compat;

/**
 * Whether the version of a mod loaded fits the one Neon Art was built against, for a mod whose API may change from one
 * version to the next, as Luminel's: built against an alpha, or any other prerelease, only that version fits, as the
 * next may change the API; built against a release, it and every later version up to the next that may change the API
 * fit (the next minor while the mod is 0.x, the next major after), that version's prereleases left out. Build
 * metadata, after a +, is left out of both.
 */
public final class VersionFit {
    private VersionFit() {
    }

    /** Whether a version loaded fits the version built against; never one that is not a version. */
    public static boolean fits(String built, String loaded) {
        String builtVersion = withoutBuild(built);
        String loadedVersion = withoutBuild(loaded);
        if (builtVersion.contains("-")) {
            return builtVersion.equals(loadedVersion);
        }
        int[] from = core(builtVersion);
        int[] at = core(loadedVersion);
        if (from.length == 0 || at.length == 0) {
            return false;
        }
        boolean sameLine = from[0] == 0 ? at[0] == 0 && at[1] == from[1] : at[0] == from[0];
        int order = compare(at, from);
        return sameLine && (order > 0 || order == 0 && !loadedVersion.contains("-"));
    }

    // A version without its build metadata.
    private static String withoutBuild(String version) {
        int plus = version.indexOf('+');
        return plus < 0 ? version : version.substring(0, plus);
    }

    // A version's major, minor and patch, a missing one 0; none where they are not numbers.
    private static int[] core(String version) {
        String[] parts = version.split("-", 2)[0].split("\\.");
        int[] core = new int[3];
        for (int part = 0; part < Math.min(parts.length, core.length); part++) {
            if (!parts[part].matches("\\d{1,9}")) {
                return new int[0];
            }
            core[part] = Integer.parseInt(parts[part]);
        }
        return core;
    }

    // Two versions' cores in order: negative where the first comes before.
    private static int compare(int[] first, int[] second) {
        for (int part = 0; part < first.length; part++) {
            if (first[part] != second[part]) {
                return Integer.compare(first[part], second[part]);
            }
        }
        return 0;
    }
}
