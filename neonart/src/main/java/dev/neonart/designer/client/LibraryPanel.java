package dev.neonart.designer.client;

import dev.neonart.NeonArt;
import dev.neonart.design.DesignLibrary;
import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.LibraryIcons;
import dev.neonart.designer.rules.LibraryPicker;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The designer's library (docs/backlog/12-saved-designs.md): the designs kept in the player's library, shown over the
 * grid as a panel of their pictures ({@link LibraryPicker}, painted by {@link LibraryIcons}), each named under its
 * picture, the examples that come with the mod first. A click opens one in the designer; a right click on a saved one
 * asks, over the hint, and a second on the same one deletes it. Saving keeps the design open under a typed name; under
 * another saved design's name, the first Save asks and a second while the ask shows replaces it, and the design last
 * saved or opened is replaced unasked. The library is read afresh as the panel opens and after each save or delete.
 * Without a library, as before the client has set one, it lists only the examples and saves nothing.
 */
final class LibraryPanel {
    /** How long something said of the library shows in the hint, and a Save's ask to replace stays, in milliseconds. */
    static final long SAID_MILLIS = 3000;
    private static final String KEY = NeonArt.MOD_ID + ".designer.library.";
    // The largest side of a cell, in the screen's units.
    private static final int CELL = 48;
    private static final int FRAME = 0xFF101014;
    private static final int NAME = 0xFFE6E6E6;
    private static final int EXAMPLE = 0xFFA8A8B0;
    private static final int PICKED = 0xC0FF6EC7;
    private static final int ASKED = 0xFFFF5A5A;
    // The most room a name takes in the hint, in the screen's units, so a long one doesn't wrap the hint onto more
    // lines than the grid leaves room for.
    private static final int NAME_ROOM = 80;

    /** A design the panel lists: its name, the design, and whether it came with the mod, which can't be deleted. */
    record Entry(String name, Design design, boolean example) {
    }

    @Nullable
    private final DesignLibrary library;
    private final List<Entry> examples;
    private final DesignerTexture icons = new DesignerTexture("library");
    private List<Entry> entries = List.of();
    // Whether the pictures uploaded show the entries as listed now.
    private boolean painted;
    private boolean open;
    private int scroll;
    // The wheel's turns not yet come to a whole row, as a trackpad turns it a little at a time.
    private double turning;
    // The saved design a right click asks to delete, by name; null while none is asked.
    @Nullable
    private String asking;
    // The saved design a Save asked to replace, by name, and until when the ask stands; null while none is asked.
    @Nullable
    private String replacing;
    private long replacingUntil;
    // The saved design the designer holds, by name: the one last saved, or opened from the library; null for none.
    @Nullable
    private String own;

    LibraryPanel(@Nullable DesignLibrary library, List<Entry> examples) {
        this.library = library;
        this.examples = List.copyOf(examples);
    }

    boolean isOpen() {
        return open;
    }

    /** Opened, read afresh, or shut. */
    void toggle() {
        open = !open;
        asking = null;
        replacing = null;
        if (open) {
            read();
        }
    }

    void close() {
        open = false;
        asking = null;
        replacing = null;
    }

    /** A Save's ask to replace dropped, as the designer moves on to something else. */
    void dropAsk() {
        replacing = null;
    }

    /** The designer's design moved off its own by Undo or Redo: a Save under its name asks again. */
    void disowned() {
        own = null;
    }

    /** An entry opened in the designer: a saved one is then the designer's own, which a Save replaces unasked. */
    void opened(Entry entry) {
        own = entry.example() ? null : entry.name();
    }

    /** The entries, in the panel's order. */
    List<Entry> entries() {
        return entries;
    }

    /** The panel while it is open, in a room on the screen as left, top, right and bottom. */
    Optional<LibraryPicker> shown(int[] room) {
        return open ? Optional.of(LibraryPicker.fit(room[0], room[1], room[2], room[3], CELL, entries.size(), scroll))
            : Optional.empty();
    }

    /**
     * The panel scrolled a row up for each notch the wheel turned up, or down, a part of a notch kept for the next turn
     * the same way and dropped for one the other way, as the game's own wheel does.
     */
    void scrolled(LibraryPicker panel, double turned) {
        if (turning * turned > 0) {
            turning = 0;
        }
        turning -= turned;
        int rows = (int) turning;
        turning -= rows;
        scroll = panel.scrolled(rows).scroll();
    }

    /** The entry whose picture or name is at a place on the screen; none off them. */
    Optional<Entry> entryAt(LibraryPicker panel, double x, double y) {
        OptionalInt index = panel.entryAt(x, y);
        return index.isPresent() ? Optional.of(entries.get(index.getAsInt())) : Optional.empty();
    }

    /**
     * A right click on an entry: on a saved design asked about already, deleting it; on another, asking. What to say
     * of it, if anything: an example can't be deleted.
     */
    Optional<Component> rightClicked(Entry entry) {
        if (entry.example() || library == null) {
            asking = null;
            return Optional.of(said("example_kept", entry.name()));
        }
        if (!entry.name().equals(asking)) {
            asking = entry.name();
            return Optional.empty();
        }
        asking = null;
        try {
            library.delete(entry.name());
            read();
            return Optional.of(said("deleted", entry.name()));
        } catch (IOException e) {
            NeonArt.LOG.warn("Couldn't delete the saved design {}: {}", entry.name(), e.toString());
            return Optional.of(said("not_deleted", entry.name()));
        }
    }

    /**
     * Saves a design under a typed name, at a moment in milliseconds; what to say of it. Where another saved design
     * has that name, case aside, the first Save asks, and a second while the ask shows replaces it; the designer's own
     * design, last saved or opened, is replaced unasked.
     */
    Component save(String typed, Design design, long now) {
        if (library == null) {
            return Component.translatable(KEY + "no_library");
        }
        if (DesignLibrary.cleaned(typed).isEmpty()) {
            return Component.translatable(KEY + "no_name");
        }
        try {
            Optional<String> kept = library.savedAs(typed);
            boolean another = kept.isPresent() && !kept.get().equals(own);
            if (another && !(kept.get().equals(replacing) && now < replacingUntil)) {
                replacing = kept.get();
                replacingUntil = now + SAID_MILLIS;
                return said("replace", kept.get());
            }
            replacing = null;
            String name = library.save(typed, design);
            own = name;
            read();
            return said(another ? "replaced" : "saved", name);
        } catch (IOException e) {
            NeonArt.LOG.warn("Couldn't save the design as {}: {}", typed, e.toString());
            return said("not_saved", typed);
        }
    }

    /** What the hint says over the panel: of the entry under the mouse, or of an empty library; none elsewhere. */
    Optional<Component> hint(LibraryPicker panel, double x, double y) {
        Optional<Entry> hovered = entryAt(panel, x, y);
        if (hovered.isEmpty()) {
            return entries.size() > examples.size() || !panel.contains(x, y) ? Optional.empty()
                : Optional.of(Component.translatable(KEY + "empty"));
        }
        Entry entry = hovered.get();
        String about = entry.example() ? "example" : entry.name().equals(asking) ? "asking" : "saved";
        return Optional.of(said("hint." + about, entry.name()));
    }

    /**
     * The panel drawn: each entry's picture in its cell, its name under it (an example's dimmer), the one under the
     * mouse lit round, the one a right click asks about outlined red.
     */
    void draw(GuiGraphics graphics, Font font, LibraryPicker panel, int mouseX, int mouseY) {
        if (!painted) {
            icons.upload(LibraryIcons.of(entries.stream().map(Entry::design).toList()));
            painted = true;
        }
        graphics.fill(panel.left() - 2, panel.top() - 2, panel.left() + panel.width() + 2,
            panel.top() + panel.height() + 2, FRAME);
        OptionalInt hovered = panel.entryAt(mouseX, mouseY);
        for (int index = 0; index < entries.size(); index++) {
            if (panel.shown(index)) {
                drawEntry(graphics, font, panel, index, hovered.isPresent() && hovered.getAsInt() == index);
            }
        }
    }

    // An entry's picture and name in its cell, outlined where it is under the mouse or asked about.
    private void drawEntry(GuiGraphics graphics, Font font, LibraryPicker panel, int index, boolean hovered) {
        Entry entry = entries.get(index);
        int x = panel.cellLeft(index);
        int y = panel.cellTop(index);
        int cell = panel.cell();
        icons.draw(graphics, x + 1, y + 1, cell - 2, cell - 2, LibraryIcons.u(index), LibraryIcons.v(index),
            LibraryIcons.SIDE, LibraryIcons.SIDE);
        String name = clipped(font, entry.name(), cell - 2);
        graphics.drawString(font, name, x + (cell - font.width(name)) / 2, y + cell + 1,
            entry.example() ? EXAMPLE : NAME, false);
        boolean asked = entry.name().equals(asking) && !entry.example();
        if (hovered || asked) {
            DesignerScreen.outline(graphics, x, y, x + cell, y + cell, asked ? ASKED : PICKED);
        }
    }

    /**
     * What the hint says of a design, by what is said ({@code saved}, {@code deleted}, and so on) and its name, cut
     * short with an ellipsis where it is wider than the room a name has, and anything else said of it.
     */
    static Component said(String what, String name, Object... more) {
        Object[] args = new Object[more.length + 1];
        args[0] = clipped(name);
        System.arraycopy(more, 0, args, 1, more.length);
        return Component.translatable(KEY + what, args);
    }

    // A name as wide as the room a name has in the hint at most, cut short with an ellipsis where it is wider.
    private static String clipped(String name) {
        return clipped(Minecraft.getInstance().font, name, NAME_ROOM);
    }

    // A name so wide at most, cut short with an ellipsis where it is wider.
    private static String clipped(Font font, String name, int room) {
        if (font.width(name) <= room) {
            return name;
        }
        return font.plainSubstrByWidth(name, room - font.width("…")) + "…";
    }

    /** The pictures' texture let go, as the designer closes. */
    void release() {
        icons.release();
        painted = false;
    }

    // The entries read afresh: the examples, then the library's designs; the pictures painted again on the next frame.
    private void read() {
        List<Entry> read = new ArrayList<>(examples);
        if (library != null) {
            library.designs().forEach(saved -> read.add(new Entry(saved.name(), saved.design(), false)));
        }
        entries = List.copyOf(read);
        painted = false;
    }
}
