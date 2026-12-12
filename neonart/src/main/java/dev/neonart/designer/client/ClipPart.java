package dev.neonart.designer.client;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.ButtonFace;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures.Clip;
import dev.neonart.designer.rules.Gestures.Clipping;
import dev.neonart.designer.rules.Gestures.Floating;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.designer.rules.Grid;
import dev.neonart.designer.rules.Hits;
import dev.neonart.designer.rules.HollowTubes;
import dev.neonart.designer.rules.Menu;
import dev.neonart.lettering.rules.Lettering.Fit;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Copying, cutting, pasting and duplicating tubes in the designer (docs/backlog/25-copy-paste-duplicate.md), as the
 * screen shows them: the edit menu a right click or the Menu key opens, the tubes floating to be pasted drawn over the
 * board, and what a clipboard key came to said. The keys themselves and the float are {@link
 * dev.neonart.designer.rules.Gestures}'.
 */
final class ClipPart {
    private final DesignerHost host;
    private final MenuPart menus;
    // The system's clipboard, which the edit menu asks whether it holds tubes to paste.
    private final GameClipboard clipboard;
    // How the tubes floating to be pasted showed as last drawn.
    private FloatLook floatLook;

    /** Copying and pasting on a screen, its edit menu among the screen's menus, through the system's clipboard. */
    ClipPart(DesignerHost host, MenuPart menus, GameClipboard clipboard) {
        this.host = host;
        this.menus = menus;
        this.clipboard = clipboard;
    }

    /** Every hint copying and pasting may say, for the room the status line keeps: the longest of each kind. */
    static Stream<Component> hints() {
        return Stream.of(Labels.of("hint.paste"), Labels.of("hint.paste.clashes"), Labels.of("clip.not_written"),
            Labels.of("clip.none"), Labels.of("clip.too_large"), Labels.of("clip.not_pasted"),
            pasteRefusal(Fit.PAST_LIMITS), clipWords(new Clipping(Clip.FLOATING, Limits.MAX_TUBES, Fit.SET)));
    }

    /** The design shown while tubes float to be pasted: with them pasted, steady, where they paste. */
    Design shown(Editor editor, Floating floating) {
        return floatLook(editor, floating).shown();
    }

    /**
     * The tubes floating to be pasted, how far across and up from where they were copied, whether they paste there and
     * how many (across,up,fit,tubes), for the play tests; empty while none float.
     */
    String report() {
        return host.gestures().floating().map(floating -> floating.across() + "," + floating.up() + ","
            + floating.fit().name().toLowerCase(Locale.ROOT) + "," + floating.tubes().tubes().size()).orElse("");
    }

    // The edit menu at a place on the screen, from its frame's top left, held within the stage, the size picker and
    // the panels shut: cut, copy, paste, duplicate and delete, each naming its key, greyed where it would do nothing.
    // The narrator reads it alike however it opened; opened by a key, the keyboard's focus is on its first live option.
    private void editMenu(int x, int y, boolean byKey) {
        host.allShut();
        Editor editor = host.gestures().editor();
        boolean chosen = editor.tool() == Tool.EDIT && editor.selected() != Editor.NONE;
        String shortcut = Labels.SHORTCUT.getString() + "+";
        List<MenuPart.Option> offers = List.of(
            menuDoing(Labels.of("menu.cut"), Labels.of("menu.cut.about"), shortcut + "X", Key.CUT, chosen),
            menuDoing(Labels.of("menu.copy"), Labels.of("menu.copy.about"), shortcut + "C", Key.COPY, chosen),
            menuDoing(Labels.of("menu.paste"), Labels.of("menu.paste.about"), shortcut + "V", Key.PASTE,
                clipboard.tubes().isPresent()),
            menuDoing(Labels.of("menu.duplicate"), Labels.of("menu.duplicate.about"), shortcut + "D", Key.DUPLICATE,
                chosen),
            menuDoing(Labels.of("menu.delete"), Labels.of("menu.delete.about"), Labels.DELETE_KEY.getString(),
                Key.DELETE, chosen));
        int across = ButtonFace.width(false, offers.stream().mapToInt(offer -> host.font().width(offer.words())).max()
            .orElse(0));
        menus.open(Menu.at(x, y, across, offers.size(), host.controls().room()), null, offers);
        if (byKey) {
            menus.focus(MenuPart.Option::live);
        }
        host.say(Labels.said("menu.narration", offers.stream().map(offer -> offer.live() ? offer.words()
            : Labels.said("menu.greyed", offer.words()).getString())
            .collect(Collectors.joining(", "))));
    }

    // Something the edit menu does, as its key does: its label and its key's name, what it does, and whether it would
    // do anything.
    private MenuPart.Option menuDoing(Component name, Component about, String key, Key gesture, boolean live) {
        return new MenuPart.Option(name, name.getString() + "  " + key, null, about, () -> menuDid(gesture),
            () -> false, live);
    }

    // Something picked from the edit menu, done as its key does it, the menu shut before the next frame is drawn.
    private void menuDid(Key gesture) {
        host.keyGesture(gesture);
        menus.shutAfterPick();
    }

    /**
     * The edit menu opened by the Menu key or Shift+F10, with Edit in hand: at the tubes selected, the middle of the
     * box their points reach, or the grid's middle where none are.
     */
    boolean menuKeyed() {
        Editor editor = host.gestures().editor();
        if (editor.tool() != Tool.EDIT) {
            return false;
        }
        Grid grid = host.grid();
        List<Point> points = editor.chosen().stream().flatMap(tube -> editor.design().tubes().get(tube).points()
            .stream()).toList();
        IntSummaryStatistics xs = points.stream().mapToInt(Point::x).summaryStatistics();
        IntSummaryStatistics ys = points.stream().mapToInt(Point::y).summaryStatistics();
        double middleX = points.isEmpty() ? grid.pixelsAcross() / 2.0 : (xs.getMin() + xs.getMax()) / 2.0;
        double middleY = points.isEmpty() ? grid.pixelsUp() / 2.0 : (ys.getMin() + ys.getMax()) / 2.0;
        editMenu(grid.screenX(middleX), grid.screenY(middleY), true);
        return true;
    }

    /**
     * A right click on the board with Edit in hand: the tube under it selected first, unless it is among those
     * selected, and the edit menu opened there.
     */
    void rightClicked(Grid grid, double x, double y) {
        Editor editor = host.gestures().editor();
        int under = Hits.selected(editor.design(), grid.pixelX(x), grid.pixelY(y), DesignerHost.REACH / grid.scale());
        if (under != Editor.NONE && !editor.chosen().contains(under)) {
            host.edit(editor.focusing(under));
        }
        editMenu((int) x, (int) y, false);
    }

    // How tubes floating to be pasted show: worked out again only for another editor or grid, or once they move.
    private FloatLook floatLook(Editor editor, Floating floating) {
        Grid grid = host.grid();
        if (floatLook == null || editor != floatLook.editor() || !floating.equals(floatLook.floating())
            || !grid.equals(floatLook.grid())) {
            List<Tube> tubes = Editor.moved(floating.tubes(), floating.across(), floating.up());
            IntSummaryStatistics xs = tubes.stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::x)
                .summaryStatistics();
            IntSummaryStatistics ys = tubes.stream().flatMap(tube -> tube.points().stream()).mapToInt(Point::y)
                .summaryStatistics();
            boolean lands = floating.fit() == Fit.SET;
            Design shown = lands ? editor.floatShown(floating.tubes(), floating.across(), floating.up())
                : editor.shown();
            floatLook = new FloatLook(editor, floating, grid, shown, lands ? List.of() : HollowTubes.of(grid, tubes),
                new int[] {xs.getMin(), ys.getMin(), xs.getMax(), ys.getMax()});
        }
        return floatLook;
    }

    /**
     * How tubes floating to be pasted show, for an editor, where they stand and the grid as drawn: the design with
     * them pasted, steady, where they paste; their tubes drawn unlit where they don't, as fills on the screen; and the
     * box their points reach, in the design's pixels (left, bottom, right, top).
     */
    private record FloatLook(Editor editor, Floating floating, Grid grid, Design shown, List<Chrome.Fill> unlit,
        int[] reach) {
    }

    /**
     * Tubes floating to be pasted: the box their points reach outlined, in spark where they paste and dashed where they
     * don't, kept within the grid's room, the tubes drawn unlit where they don't, as typed text is.
     */
    void draw(GuiGraphics graphics, Grid grid, Editor editor) {
        Optional<Floating> floating = host.gestures().floating();
        if (floating.isEmpty()) {
            return;
        }
        FloatLook look = floatLook(editor, floating.get());
        boolean lands = floating.get().fit() == Fit.SET;
        int pad = grid.scale() + 1;
        int[] reach = look.reach();
        BoardMarks.outlineWithin(graphics, host.controls().room().corners(), new int[] {grid.screenX(reach[0]) - pad,
            grid.screenY(reach[3]) - pad, grid.screenX(reach[2]) + pad, grid.screenY(reach[1]) + pad}, lands);
        Paint.fill(graphics, look.unlit());
    }

    /**
     * What a clipboard key or a float last came to, said once: under the grid a while, in the refusing color where
     * nothing could be done, and by the narrator. Tubes starting to float are only narrated, as the hint tells them.
     */
    void said() {
        Optional<Clipping> clipped = host.gestures().clipped();
        if (clipped.isEmpty()) {
            return;
        }
        Clip clip = clipped.get().clip();
        Component said = clipWords(clipped.get());
        if (clip == Clip.NOT_WRITTEN || clip == Clip.NO_CLIP || clip == Clip.NO_ROOM) {
            host.refuse(said);
        } else if (clip != Clip.FLOATING) {
            host.tell(said);
        }
        host.say(said);
    }

    // The words for what a clipboard key or a float came to, counting its tubes.
    private static Component clipWords(Clipping clipping) {
        String counted = clipping.tubes() == 1 ? ".one" : ".many";
        return switch (clipping.clip()) {
            case COPIED, CUT, FLOATING, PASTED -> Labels.said("clip."
                + clipping.clip().name().toLowerCase(Locale.ROOT) + counted, clipping.tubes());
            case NOT_WRITTEN -> Labels.of("clip.not_written");
            case NO_CLIP -> Labels.of("clip.none");
            case NO_ROOM -> pasteRefusal(clipping.why());
            case NOT_PASTED -> Labels.of("clip.not_pasted");
        };
    }

    /**
     * Why tubes don't paste, or don't float at all: pressing into a tube there, larger than the grid, past the limits,
     * or none on the clipboard.
     */
    static Component pasteRefusal(Fit fit) {
        return switch (fit) {
            case CLASHES -> Labels.of("hint.paste.clashes");
            case OFF_GRID -> Labels.of("clip.too_large");
            case PAST_LIMITS -> Labels.said("clip.past_limits", Limits.MAX_TUBES, Limits.MAX_POINTS);
            case EMPTY, SET -> Labels.of("clip.none");
        };
    }
}
