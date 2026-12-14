package dev.neonart.designer.client;

import dev.neonart.NeonArt;
import dev.neonart.design.DesignLibrary;
import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.LibraryIcons;
import dev.neonart.designer.rules.LibraryPicker;
import dev.neonart.designer.rules.Words;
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
 * The designer's library (docs/backlog/12-saved-designs.md): the templates that come with the mod and the designs kept
 * in the player's library, each under a tab of its own, shown over the grid as a panel of their pictures
 * ({@link LibraryPicker}, painted by {@link LibraryIcons}), each named under its picture. It opens on the tab last
 * picked while the game runs; before one is picked, on Saved where something is saved, and on Templates where nothing
 * is. A click opens a copy of one in the designer; a right click on a saved one
 * asks, over the hint, and a second on the same one deletes it. Saving keeps the design open under a typed name; under
 * another saved design's name, the first Save asks and a second while the ask shows replaces it, and the design last
 * saved or opened is replaced unasked. The library is read afresh as the panel opens and after each save or delete.
 * Without a library, as before the client has set one, it lists only the templates and saves nothing.
 */
final class LibraryPanel {
    /** How long something said of the library shows in the hint, and a Save's ask to replace stays, in milliseconds. */
    static final long SAID_MILLIS = 3000;
    private static final String KEY = NeonArt.MOD_ID + ".designer.library.";
    // The most lines the empty shelf's words wrap to, on the narrowest screen.
    private static final int EMPTY_LINES = 3;
    // The largest side of a picture's square, in the screen's units.
    private static final int PICTURE = 48;
    // The most room a name takes in the hint, in the screen's units, so a long one doesn't wrap the hint onto more
    // lines than the grid leaves room for.
    private static final int NAME_ROOM = 80;

    /** A design the panel lists: its name, the design, and whether it came with the mod, which can't be deleted. */
    record Entry(String name, Design design, boolean template) {
    }

    /** The panel's tabs: the templates that come with the mod, and the designs the player saved. */
    enum Tab {
        TEMPLATES,
        SAVED
    }

    // The tab last picked while the game runs, which the panel opens on; null until one is picked.
    @Nullable
    private static Tab picked;

    @Nullable
    private final DesignLibrary library;
    private final List<Entry> templates;
    private final DesignerTexture icons = new DesignerTexture("library");
    private List<Entry> saved = List.of();
    private Tab tab = Tab.TEMPLATES;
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

    LibraryPanel(@Nullable DesignLibrary library, List<Entry> templates) {
        this.library = library;
        this.templates = List.copyOf(templates);
    }

    boolean isOpen() {
        return open;
    }

    /**
     * Opened, read afresh, on the tab last picked, or as its contents choose before one is, scrolled as it was left
     * where that tab is the one it showed; or shut.
     */
    void toggle() {
        open = !open;
        asking = null;
        replacing = null;
        turning = 0;
        if (open) {
            read();
            turnTo(picked != null ? picked : saved.isEmpty() ? Tab.TEMPLATES : Tab.SAVED);
        }
    }

    /** The tab shown. */
    Tab tab() {
        return tab;
    }

    /** A tab picked: shown from its top, and opened on again while the game runs; a Save's ask to replace dropped. */
    void show(Tab picking) {
        picked = picking;
        replacing = null;
        turnTo(picking);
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
        own = entry.template() ? null : entry.name();
    }

    /** The entries the tab shown lists, in the panel's order. */
    List<Entry> entries() {
        return tab == Tab.TEMPLATES ? templates : saved;
    }

    /** The panel while it is open, in a room on the screen as left, top, right and bottom. */
    Optional<LibraryPicker> shown(int[] room) {
        return open ? Optional.of(LibraryPicker.fit(room[0], room[1], room[2], room[3], PICTURE, entries().size(),
            scroll)) : Optional.empty();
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
        return index.isPresent() ? Optional.of(entries().get(index.getAsInt())) : Optional.empty();
    }

    /**
     * A right click on an entry: on a saved design asked about already, deleting it; on another, asking. What to say
     * of it, if anything: a template can't be deleted.
     */
    Optional<Component> rightClicked(Entry entry) {
        if (entry.template() || library == null) {
            asking = null;
            return Optional.of(said("template_kept", entry.name()));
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

    /** What the hint says over the panel: of the entry under the mouse; none elsewhere. */
    Optional<Component> hint(LibraryPicker panel, double x, double y) {
        Optional<Entry> hovered = entryAt(panel, x, y);
        if (hovered.isEmpty()) {
            return Optional.empty();
        }
        Entry entry = hovered.get();
        String about = entry.template() ? templateHint(entry.design()) : entry.name().equals(asking) ? "asking"
            : "saved";
        return Optional.of(said("hint." + about, entry.name()));
    }

    // What the hint says of a template: one switched by redstone also says how its pair hangs.
    private static String templateHint(Design design) {
        return switch (design.switching()) {
            case ALWAYS_ON -> "template";
            case ON_WHILE_POWERED -> "template.on_while_powered";
            case OFF_WHILE_POWERED -> "template.off_while_powered";
        };
    }

    /**
     * What the hint says while the panel is open and nothing else has anything to say: how its tab is used, and that
     * the folder takes the player back to the sign.
     */
    Component resting() {
        return tab == Tab.TEMPLATES ? Component.translatable(KEY + "hint.tab.templates")
            : Component.translatable(KEY + "hint.tab.saved");
    }

    /**
     * The panel drawn over the stage's popup: each entry's card, its picture in a border as the canvas's over its name,
     * content in the text's color, a template's as a saved one's; the one under the mouse ringed muted, the one a right
     * click asks about dashed, as what is refused; while it scrolls, its track in the rule's color and its thumb muted,
     * the text's color under the mouse: neither pink, which tells a state. Saved with nothing saved says so in its
     * middle, muted, where designs will stand.
     */
    void draw(GuiGraphics graphics, Font font, LibraryPicker panel, int mouseX, int mouseY) {
        if (tab == Tab.SAVED && saved.isEmpty()) {
            drawEmpty(graphics, font, panel);
        }
        List<Entry> entries = entries();
        if (!painted) {
            icons.upload(LibraryIcons.of(entries.stream().map(Entry::design).toList()));
            painted = true;
        }
        OptionalInt hovered = panel.entryAt(mouseX, mouseY);
        for (int index = 0; index < entries.size(); index++) {
            if (panel.shown(index)) {
                drawEntry(graphics, font, panel, index, hovered.isPresent() && hovered.getAsInt() == index);
            }
        }
        panel.track().ifPresent(track -> Paint.fill(graphics, List.of(fill(track, Chrome.RULE))));
        panel.thumb().ifPresent(thumb -> Paint.fill(graphics, List.of(fill(thumb, under(thumb.grown(2), mouseX, mouseY)
            ? Chrome.TEXT : Chrome.MUTED))));
    }

    // How to save, centered on the empty shelf, wrapped to its width.
    private static void drawEmpty(GuiGraphics graphics, Font font, LibraryPicker panel) {
        List<String> lines = Words.wrapped(Component.translatable(KEY + "empty").getString(), panel.width(),
            EMPTY_LINES, font::width);
        int top = panel.top() + (panel.height() - lines.size() * LibraryPicker.NAME) / 2;
        for (int line = 0; line < lines.size(); line++) {
            String text = lines.get(line);
            Paint.text(graphics, font, text, panel.left() + (panel.width() - font.width(text)) / 2,
                top + line * LibraryPicker.NAME, Chrome.MUTED);
        }
    }

    // A box filled in a color.
    private static Chrome.Fill fill(DesignerLayout.Box box, int argb) {
        return new Chrome.Fill(box.x(), box.y(), box.right(), box.bottom(), argb);
    }

    // Whether a place on the screen lies in a box.
    private static boolean under(DesignerLayout.Box box, int x, int y) {
        return x >= box.x() && x < box.right() && y >= box.y() && y < box.bottom();
    }

    // An entry's card: its picture in a border as the canvas's, its name under it on up to two lines, centered; ringed
    // round both with a unit between where it is under the mouse, dashed there where it is asked about.
    private void drawEntry(GuiGraphics graphics, Font font, LibraryPicker panel, int index, boolean hovered) {
        Entry entry = entries().get(index);
        Design design = entry.design();
        DesignerLayout.Box picture = panel.picture(index, design.width(), design.height());
        DesignerLayout.Box texels = LibraryIcons.painted(index, design.width(), design.height());
        icons.draw(graphics, picture.x(), picture.y(), picture.width(), picture.height(), texels.x(), texels.y(),
            texels.width(), texels.height());
        DesignerLayout.Box framed = picture.grown(1);
        Paint.fill(graphics, Chrome.rings(framed.x(), framed.y(), framed.right(), framed.bottom(), Chrome.INK,
            Chrome.RULE, Chrome.INK));
        List<String> lines = Words.wrapped(entry.name(), panel.nameRoom(), LibraryPicker.LINES, font::width);
        int middle = panel.cardLeft(index) + panel.card() / 2;
        int widest = 0;
        for (int line = 0; line < lines.size(); line++) {
            String text = lines.get(line);
            widest = Math.max(widest, font.width(text));
            Paint.text(graphics, font, text, middle - font.width(text) / 2,
                panel.nameTop(index) + line * LibraryPicker.NAME, Chrome.TEXT);
        }
        int left = Math.min(picture.x() - LibraryPicker.BORDER, middle - widest / 2) - 2;
        int right = Math.max(picture.right() + LibraryPicker.BORDER, middle - widest / 2 + widest + 1) + 2;
        int top = picture.y() - LibraryPicker.BORDER - 2;
        int bottom = panel.nameTop(index) + (Math.max(1, lines.size()) - 1) * LibraryPicker.NAME + font.lineHeight + 2;
        boolean asked = entry.name().equals(asking) && !entry.template();
        if (asked || hovered) {
            Paint.fill(graphics, asked ? Chrome.dashed(left, top, right, bottom, Chrome.REFUSED)
                : Chrome.ring(left, top, right, bottom, Chrome.MUTED, false));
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
        return Paint.fitted(Minecraft.getInstance().font, name, NAME_ROOM);
    }

    /** The pictures' texture let go, as the designer closes. */
    void release() {
        icons.release();
        painted = false;
    }

    // A tab shown, from its top where it is another than the one shown.
    private void turnTo(Tab showing) {
        if (tab != showing) {
            tab = showing;
            scroll = 0;
            turning = 0;
            asking = null;
            painted = false;
        }
    }

    // The library's designs read afresh; the pictures painted again on the next frame.
    private void read() {
        List<Entry> read = new ArrayList<>();
        if (library != null) {
            library.designs().forEach(design -> read.add(new Entry(design.name(), design.design(), false)));
        }
        saved = List.copyOf(read);
        painted = false;
    }
}
