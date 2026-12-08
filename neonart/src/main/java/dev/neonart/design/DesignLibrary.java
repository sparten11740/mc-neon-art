package dev.neonart.design;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.neonart.NeonArt;
import dev.neonart.design.rules.Design;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A player's saved designs, kept across worlds in a folder of their own ({@code config/neonart/designs/}): each a file
 * named for it, {@code <name>.json}, holding the design as {@link DesignCodecs#CODEC} writes it, so it loads through
 * the design's own checks. A file that fails to load (broken, too large, a design past the limits) is skipped with a
 * log line, never thrown. Names are what a player types, cleaned to letters, digits, spaces, dashes and underscores;
 * two names differing only in case are one design, so a save under one replaces the other and keeps its name, alike
 * whether the file system tells case apart or not. A save is written whole or not at all.
 */
public final class DesignLibrary {
    /** The longest name, in characters. */
    public static final int LONGEST_NAME = 32;
    /** The largest file read, in bytes: more than any design within the limits takes. */
    static final int MOST_BYTES = 64 * 1024;
    private static final String SUFFIX = ".json";

    /** A design saved under a name. */
    public record Saved(String name, Design design) {
    }

    private final Path folder;

    private DesignLibrary(Path folder) {
        this.folder = folder;
    }

    /** The library kept in a folder, made as the first design is saved. */
    public static DesignLibrary in(Path folder) {
        return new DesignLibrary(folder);
    }

    /**
     * A typed name as the library keeps it: trimmed, only letters, digits, spaces, dashes and underscores kept, runs of
     * spaces closed up, at most {@link #LONGEST_NAME} characters; none where nothing is left.
     */
    public static Optional<String> cleaned(String typed) {
        StringBuilder kept = new StringBuilder();
        for (char each : typed.strip().toCharArray()) {
            boolean allowed = Character.isLetterOrDigit(each) || each == ' ' || each == '-' || each == '_';
            boolean doubled = each == ' ' && !kept.isEmpty() && kept.charAt(kept.length() - 1) == ' ';
            if (allowed && !doubled && kept.length() < LONGEST_NAME) {
                kept.append(each);
            }
        }
        String name = kept.toString().strip();
        return name.isEmpty() ? Optional.empty() : Optional.of(name);
    }

    /** Every design that loads, by name, case aside; none where the folder is not there yet. */
    public List<Saved> designs() {
        List<Saved> designs = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            return designs;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + SUFFIX)) {
            for (Path file : files) {
                loaded(file).ifPresent(designs::add);
            }
        } catch (IOException e) {
            NeonArt.LOG.warn("Couldn't list the saved designs in {}: {}", folder, e.toString());
        }
        designs.sort(Comparator.comparing((Saved saved) -> saved.name().toLowerCase(Locale.ROOT))
            .thenComparing(Saved::name));
        return designs;
    }

    /**
     * Saves a design under a typed name, cleaned ({@link #cleaned}), in place of any of that name, case aside, whose
     * name it keeps; the name it was saved under. Refused for a name of nothing.
     */
    public String save(String typed, Design design) throws IOException {
        String name = cleaned(typed).orElseThrow(() -> new IllegalArgumentException("A design needs a name"));
        JsonElement json = DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow(IOException::new);
        Files.createDirectories(folder);
        Path target = fileOf(name).orElse(folder.resolve(name + SUFFIX));
        Path written = Files.createTempFile(folder, "saving-", ".tmp");
        try {
            Files.writeString(written, json.toString(), StandardCharsets.UTF_8);
            moved(written, target);
        } finally {
            Files.deleteIfExists(written);
        }
        return nameOf(target);
    }

    /** The name of the saved design a save under a typed name would replace, case aside; none for a new name. */
    public Optional<String> savedAs(String typed) throws IOException {
        Optional<String> name = cleaned(typed);
        if (name.isEmpty()) {
            return Optional.empty();
        }
        return fileOf(name.get()).map(DesignLibrary::nameOf);
    }

    /** Deletes the design of a name, case aside; nothing where there is none. */
    public void delete(String name) throws IOException {
        Optional<Path> file = fileOf(name);
        if (file.isPresent()) {
            Files.deleteIfExists(file.get());
        }
    }

    // The file of the design of a name, case aside, if there is one: of that very name before another's case.
    private Optional<Path> fileOf(String name) throws IOException {
        if (!Files.isDirectory(folder)) {
            return Optional.empty();
        }
        List<String> names = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*" + SUFFIX)) {
            files.forEach(file -> names.add(nameOf(file)));
        }
        return matching(names, name).map(kept -> folder.resolve(kept + SUFFIX));
    }

    /**
     * Of the names kept, the one a name means, case aside: that very name where it is kept, as a folder on a file
     * system telling case apart may keep both Shop and shop, or else the first differing from it only in case.
     */
    static Optional<String> matching(List<String> kept, String name) {
        if (kept.contains(name)) {
            return Optional.of(name);
        }
        return kept.stream().filter(each -> each.equalsIgnoreCase(name)).findFirst();
    }

    // A file's design, or none with a log line saying why.
    private static Optional<Saved> loaded(Path file) {
        try {
            if (Files.size(file) > MOST_BYTES) {
                NeonArt.LOG.warn("Skipped the saved design {}: larger than {} bytes", file.getFileName(), MOST_BYTES);
                return Optional.empty();
            }
            JsonElement json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            Design design = DesignCodecs.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(IOException::new);
            return Optional.of(new Saved(nameOf(file), design));
        } catch (IOException | RuntimeException e) {
            NeonArt.LOG.warn("Skipped the saved design {}: {}", file.getFileName(), e.getMessage());
            return Optional.empty();
        }
    }

    // A file's design's name: the file's, its suffix left off.
    private static String nameOf(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - SUFFIX.length());
    }

    // A file moved into its place in one step where the file system can, else replacing what is there.
    private static void moved(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
