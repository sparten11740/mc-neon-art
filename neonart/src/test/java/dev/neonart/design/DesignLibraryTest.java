package dev.neonart.design;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.neonart.design.DesignLibrary.Saved;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Tube;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The saved designs' folder: a design saved under a name loads back as it was, every setting kept; a broken file, one
 * too large or one past the limits is skipped and the others still load; names are cleaned, and a save under one
 * differing only in case replaces the other, keeping its name; a save says which saved design it would replace; a name
 * means its own file before one differing in case; a design is deleted by name, case aside.
 */
class DesignLibraryTest {
    private static final Design HEART = Design.blank(2, 1).withBacking(Backing.BOARD)
        .withSwitching(Switching.ON_WHILE_POWERED).withTubes(List.of(
            Tube.loop(0xFF2D95, List.of(Point.sharp(8, 2), Point.smooth(2, 10), Point.sharp(8, 14))),
            Tube.open(0x2D6BFF, List.of(Point.sharp(18, 8), Point.sharp(30, 8))).withEffect(Effect.BLINK)));
    private static final Design BAR = Design.blank(1, 1)
        .withTube(Tube.open(0xFFE6C4, List.of(Point.sharp(2, 8), Point.sharp(14, 8))));

    @TempDir
    Path folder;

    @Test
    void aSavedDesignLoadsBackAsItWas() throws IOException {
        DesignLibrary library = DesignLibrary.in(folder.resolve("designs"));
        assertEquals(List.of(), library.designs(), "none before the folder is made");
        assertEquals("Heart", library.save("Heart", HEART));
        library.save("bar", BAR);
        assertEquals(List.of(new Saved("bar", BAR), new Saved("Heart", HEART)), library.designs(),
            "by name, case aside");
        assertTrue(Files.exists(folder.resolve("designs/Heart.json")));
        try (Stream<Path> files = Files.list(folder.resolve("designs"))) {
            assertEquals(2, files.count(), "nothing left over from saving");
        }
    }

    @Test
    void aFileThatFailsToLoadIsSkipped() throws IOException {
        DesignLibrary library = DesignLibrary.in(folder);
        library.save("bar", BAR);
        Files.writeString(folder.resolve("broken.json"), "{\"width\": 2, \"tubes\": [");
        Files.writeString(folder.resolve("too wide.json"), "{\"width\": 99, \"height\": 1, \"tubes\": []}");
        library.save("large", BAR);
        Files.writeString(folder.resolve("large.json"), " ".repeat(DesignLibrary.MOST_BYTES),
            StandardOpenOption.APPEND);
        Files.writeString(folder.resolve("notes.txt"), "not a design");
        assertEquals(List.of(new Saved("bar", BAR)), library.designs());
    }

    @Test
    void aNameIsCleanedAndASaveUnderOneDifferingInCaseReplacesIt() throws IOException {
        assertEquals(Optional.of("Bar 2-a_b"), DesignLibrary.cleaned("  Bar   2-a_b/../ "));
        assertEquals(Optional.empty(), DesignLibrary.cleaned(" ./* "));
        assertEquals(DesignLibrary.LONGEST_NAME, DesignLibrary.cleaned("x".repeat(40)).orElseThrow().length());
        DesignLibrary library = DesignLibrary.in(folder);
        library.save("Heart", HEART);
        assertEquals("Heart", library.save("heart", BAR), "the name kept");
        assertEquals(List.of(new Saved("Heart", BAR)), library.designs());
        assertThrows(IllegalArgumentException.class, () -> library.save("//", BAR), "a name of nothing");
    }

    /** A save under a name says which saved design it would replace, case aside; none for a new name. */
    @Test
    void aSaveSaysWhichDesignItWouldReplace() throws IOException {
        DesignLibrary library = DesignLibrary.in(folder);
        assertEquals(Optional.empty(), library.savedAs("Heart"), "nothing saved yet");
        library.save("Heart", HEART);
        assertEquals(Optional.of("Heart"), library.savedAs(" heart "));
        assertEquals(Optional.empty(), library.savedAs("Hearts"));
        assertEquals(Optional.empty(), library.savedAs("//"), "a name of nothing");
    }

    /**
     * A name means that very name where it is kept, as a folder telling case apart may keep both Shop and shop, and
     * else the first name differing from it only in case.
     */
    @Test
    void aNameMeansItsOwnFileBeforeAnotherCase() {
        assertEquals(Optional.of("shop"), DesignLibrary.matching(List.of("Shop", "shop"), "shop"));
        assertEquals(Optional.of("Shop"), DesignLibrary.matching(List.of("Shop", "shop"), "Shop"));
        assertEquals(Optional.of("Shop"), DesignLibrary.matching(List.of("bar", "Shop", "shop"), "SHOP"));
        assertEquals(Optional.empty(), DesignLibrary.matching(List.of("bar"), "shop"));
    }

    @Test
    void aDesignIsDeletedByName() throws IOException {
        DesignLibrary library = DesignLibrary.in(folder);
        library.save("Heart", HEART);
        library.save("bar", BAR);
        library.delete("HEART");
        library.delete("nothing of the name");
        assertEquals(List.of(new Saved("bar", BAR)), library.designs());
    }
}
