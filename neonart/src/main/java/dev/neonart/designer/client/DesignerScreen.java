package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.neonart.NeonArt;
import dev.neonart.design.DesignLibrary;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.DiscardAsk;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.designer.rules.Grid;
import dev.neonart.designer.rules.LibraryPicker;
import dev.neonart.designer.rules.Palette;
import dev.neonart.designer.rules.Palette.Swatch;
import dev.neonart.designer.rules.Raster;
import dev.neonart.designer.rules.ShapeIcons;
import dev.neonart.designer.rules.ShapePicker;
import dev.neonart.designer.rules.SizePicker;
import dev.neonart.examples.rules.ExampleDesigns;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.TubeFont;
import dev.neonart.net.DesignPackets.EditHeldSign;
import dev.neonart.net.DesignPackets.EditPlacedSign;
import dev.neonart.shapes.rules.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
//? if <26.3
import org.lwjgl.glfw.GLFW;
//? if >=1.21.11 {
/*import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?}

/**
 * The designer (docs/backlog/05-designer.md), opened by a Neon Sign used in the air, or on a block while blank: the
 * design's grid in the middle, painted as it looks lit ({@link Raster}, uploaded by {@link DesignerTexture}), its
 * blocks and snapping lines over it, each tube as bright as its effect has it by the game's clock, painted again at
 * each tick it looks otherwise; the size picker and undo, redo and clear along the top, and between them the title, or
 * in survival what Done would take ({@link BillRow}); the tools, thicknesses, backing, effect and how the sign answers
 * redstone down the left; the palette, a hex color, the shapes, the text tool's line, and a name with Save and Open
 * down the right, the shapes panel opening over the grid ({@link ShapePicker}, its pictures painted by {@link
 * ShapeIcons}), and the library of saved designs too ({@link LibraryPanel}); Done and Cancel at the bottom, with a hint
 * of what the tool does. The mouse and keys go through {@link Gestures}, the same on every version; only the screen's
 * own calls differ, in {@code //? if} blocks. Nothing reaches the server before Done, which sends the design for the
 * sign in that hand ({@link EditHeldSign}) where it changed.
 */
public final class DesignerScreen extends Screen {
    private static final String KEY = NeonArt.MOD_ID + ".designer.";
    // The screen's spacing, a button's height, and the left column's width, in the screen's units.
    private static final int PAD = 6;
    // The top of the bill's icons, in the top row of buttons.
    private static final int BILL_TOP = PAD + 2;
    private static final int BUTTON_HEIGHT = 20;
    private static final int GAP = 2;
    private static final int SIDE = 64;
    // The room a button's label needs beside it, in GUI pixels: a button scrolls a label wider than itself less 4.
    private static final int LABEL_ROOM = 8;
    // The palette's swatches, four to a row, and the room its column takes.
    private static final int SWATCH = 16;
    private static final int SWATCHES_ACROSS = 4;
    private static final int PALETTE = SWATCHES_ACROSS * (SWATCH + GAP) - GAP;
    // The size picker's cells, the hint's line, and how near a point a click finds it, in the screen's units.
    private static final int PICKER_CELL = 12;
    // The largest side of a cell of the shapes panel, in the screen's units.
    private static final int SHAPE_CELL = 24;
    private static final int HINT = 12;
    private static final double REACH = 6;
    // The most characters a line typed for the text tool holds.
    private static final int LINE_LENGTH = 32;
    // How far a tray reaches round the controls standing in it, and the stage round the canvas's bezel, in the
    // screen's units.
    private static final int TRAY = 3;
    private static final int STAGE = 4;
    // A field's height, and the side of the chip showing the color beside the hex field.
    private static final int FIELD = 16;
    private static final int CHIP = 16;

    // The designer open now, for the play tests' report; null while none is.
    private static DesignerScreen showing;
    // The player's library of saved designs, set as the client starts; null before.
    @Nullable
    private static DesignLibrary kept;

    private final Design opened;
    // Which sign the designer is open on, a hand's or a placed one by its level and anchor, as RefusedDrawing knows it.
    private final String sign;
    // Whether the designer opened on a drawing the server turned down, brought back.
    private final boolean broughtBack;
    // Whether the player closed the designer, by Done, Cancel or Escape, rather than the game.
    private boolean closedByPlayer;
    // Whether the design's size is fixed, as a placed sign's is: the size picker shut.
    private final boolean sizeFixed;
    // What the server is sent as the screen closes, if anything, given the design Done saved, or none.
    private final Function<Optional<Design>, Optional<CustomPacketPayload>> closing;
    private final Consumer<CustomPacketPayload> server;
    // The design Done saved, changed from the one opened; none until then.
    @Nullable
    private Design saved;
    private final Gestures gestures;
    private final Raster raster;
    private final DesignerTexture texture = new DesignerTexture("designer");
    private final DesignerTexture icons = new DesignerTexture("shapes");
    // The look the shapes panel's pictures were painted in, uploaded; null until the panel first shows.
    @Nullable
    private Look iconsLook;
    // Whether the shapes panel is open.
    private boolean shapesOpen;
    // The bill, in survival, where the title is drawn otherwise.
    private final BillRow bill;
    // The library panel, over the grid while it is open.
    private final LibraryPanel library = new LibraryPanel(kept, ExampleDesigns.NAMED.stream()
        .map(example -> new LibraryPanel.Entry(label("example." + example.id()).getString(), example.design(), true))
        .toList());
    // The name to save the design under, typed.
    private NeonField nameBox;
    // What was last said of the library, and until when it shows in the hint; null while nothing is.
    @Nullable
    private Component notice;
    private long noticeUntil;
    // Whether Enter is held since it saved from the name field: its repeats save nothing, so holding it never confirms
    // a Save's ask to replace.
    private boolean enterHeld;
    // The hint's words as last drawn, for the play tests.
    private String hintSaid = "";
    // The trays the controls stand in, each as left, top, right, bottom.
    private final List<int[]> trays = new ArrayList<>();
    // The widgets the size picker hid, to show again once it is off them, and only them.
    private final Set<AbstractWidget> covered = new HashSet<>();
    // The design the picture shows, uploaded; null until the first frame uploads it.
    private Design shown;
    private SizePicker picker;
    private Button sizeButton;
    private Button undoButton;
    private Button redoButton;
    private Button boardButton;
    private Button effectButton;
    private Button switchingButton;
    // Whether Escape closes now, or asks first, as something changed.
    private final DiscardAsk discard = new DiscardAsk();
    // The left column's width: SIDE, or as wide as its widest label needs (sideWidth).
    private int side = SIDE;
    private NeonField hex;
    // The line typed for the text tool, and the buttons stepping its letters' height down and up.
    private NeonField lineBox;
    private Button smaller;
    private Button larger;
    // Where a click would set the line in hand and whether it fits there (x,y,fit), as last drawn, for the play tests.
    private String letteringSaid = "";
    // The most rows a tool's hint takes at the screen's width, which the grid leaves room for.
    private int hintRows = 1;

    /**
     * The designer on a sign's design, or a blank one (a new design of two blocks across), its size fixed or not,
     * sending the server, through what is given, the packet closing makes of the design Done saved or of none, as it
     * closes. A drawing the server turned down for the same sign, still holding that design, is brought back as a
     * change Undo takes back, and the hint says so.
     */
    private DesignerScreen(String sign, @Nullable Design design, boolean sizeFixed,
        Function<Optional<Design>, Optional<CustomPacketPayload>> closing, Consumer<CustomPacketPayload> server) {
        super(Component.translatable(KEY + "title"));
        this.sign = sign;
        this.opened = design == null ? Design.blank(2, 1) : design;
        this.bill = new BillRow(design, this.opened);
        this.sizeFixed = sizeFixed;
        this.closing = closing;
        this.server = server;
        Editor editor = Editor.of(opened);
        gestures = new Gestures(opened.tubes().isEmpty() ? editor : editor.using(Tool.EDIT));
        raster = Raster.of(opened);
        Optional<Design> back = RefusedDrawing.back(sign, opened, sizeFixed);
        broughtBack = back.isPresent();
        if (broughtBack) {
            gestures.set(gestures.editor().replaced(back.get()));
            tell(label("brought_back"));
        }
    }

    /** A look the next tube is drawn in, as the shapes panel's pictures show it. */
    private record Look(int color, Thickness thickness) {
    }

    /**
     * What a play test reads of the designer open now, the screen's units GUI-scaled: the screen's size, the grid's top
     * left corner and the units a pixel takes, the design's size in pixels, the first swatch's top left and the step to
     * the next, the tool, the design's tubes and points, the points of the tube being drawn, the tube selected and its
     * points (x,y each, ~ after a smooth one), the color, the hex field's text, the thickness, backing and switching,
     * the size picker's top left and cell (x,y,cell) while it is open, the hint's rows, widest line and top
     * (rows,widest,top), the title's span and the room for it between the buttons (left,right,from,to; the span 0,0
     * where it is left out), whether the size is fixed, as a placed sign's is, the shape in hand, the shapes panel's
     * top left and cell (x,y,cell) while it is open, the hint's words as last drawn, the widgets hidden, as the size
     * picker hides those it lies over, by their labels, the line typed for the text tool and its letters' height, where
     * a click would set it and whether it fits there (x,y,fit) while the mouse is over the grid with the tool, the next
     * tube's effect, each tube's effect in order, the library panel's designs by name (an example's marked *) and its
     * top left, cell, rows scrolled and rows shown (x,y,cell,scroll,rows) while it is open, the bill in survival
     * ({@link BillRow#report}) and where its icons lie, and the tick of the game's clock the picture was painted at.
     */
    public record Report(int screenWidth, int screenHeight, int gridLeft, int gridTop, int scale, int pixelsAcross,
        int pixelsUp, int paletteLeft, int paletteTop, int swatchStep, String tool, int tubes, int points, int drawing,
        int selected, String selectedPoints, String color, String hex, String thickness, String backing,
        String switching, String picker, String hint, String title, String room, boolean sizeFixed, String holding,
        String shapes, String said, String hidden, String crowded, String line, int letters, String lettering,
        String effect, String effects, String library, String libraryPanel, String bill, String billAt,
        long painted) {
    }

    /** The player's library of saved designs, which the designer saves into and opens from, as the client starts. */
    public static void keptIn(DesignLibrary library) {
        kept = library;
    }

    /** How many of the designer's textures are made and not yet let go: none once every designer has closed. */
    public static int liveTextures() {
        return DesignerTexture.live();
    }

    /** What a play test reads of the designer open now; nothing while none is. */
    public static Optional<Report> report() {
        if (showing == null) {
            return Optional.empty();
        }
        Editor editor = showing.gestures.editor();
        Grid grid = showing.grid();
        int[] swatch = showing.swatchBox(0);
        SizePicker picker = showing.picker;
        String points = editor.selected() == Editor.NONE ? "" : editor.design().tubes().get(editor.selected()).points()
            .stream().map(point -> point.x() + "," + point.y() + (point.sharp() ? "" : "~"))
            .collect(Collectors.joining(" "));
        return Optional.of(new Report(showing.width, showing.height, grid.left(), grid.top(), grid.scale(),
            grid.pixelsAcross(), grid.pixelsUp(), swatch[0], swatch[1], SWATCH + GAP,
            editor.tool().name().toLowerCase(Locale.ROOT), editor.design().tubes().size(), editor.design().pointCount(),
            editor.drawing().size(), editor.selected(), points, Palette.hex(editor.color()), showing.hex.getValue(),
            editor.thickness().name().toLowerCase(Locale.ROOT),
            editor.design().backing().name().toLowerCase(Locale.ROOT),
            editor.design().switching().name().toLowerCase(Locale.ROOT), picker == null ? ""
                : picker.left() + "," + picker.top() + "," + picker.cell(), showing.hintReport(),
            showing.titleReport(), showing.roomReport(), showing.sizeFixed,
            editor.shape().name().toLowerCase(Locale.ROOT),
            showing.shapesShown().map(panel -> panel.left() + "," + panel.top() + "," + panel.cell()).orElse(""),
            showing.hintSaid, showing.hiddenReport(), showing.crowdedReport(), editor.line().text(),
            editor.line().height(),
            showing.letteringSaid, editor.effect().name().toLowerCase(Locale.ROOT), editor.design().tubes().stream()
                .map(tube -> tube.effect().name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(" ")),
            showing.library.entries().stream().map(entry -> entry.name() + (entry.example() ? "*" : ""))
                .collect(Collectors.joining("|")),
            showing.libraryShown().map(panel -> panel.left() + "," + panel.top() + "," + panel.cell() + ","
                + panel.scroll() + "," + panel.rowsShown()).orElse(""), BillRow.report(showing.billed()),
            BillRow.at(showing.billed(), showing.billSpan()[0], showing.billSpan()[1], BILL_TOP),
            (long) showing.raster.moment()));
    }

    /** The shapes panel of the designer open now, for a play test to find a shape's cell; none while it is shut. */
    public static Optional<ShapePicker> shapesPanel() {
        return showing == null ? Optional.empty() : showing.shapesShown();
    }

    /** Opens the designer for the sign in a hand, carrying a design or blank, sending Done's design through that. */
    public static void open(InteractionHand hand, @Nullable Design design, Consumer<CustomPacketPayload> server) {
        boolean offHand = hand == InteractionHand.OFF_HAND;
        show(new DesignerScreen(offHand ? "off_hand" : "main_hand", design, false,
            saved -> saved.map(changed -> new EditHeldSign(offHand, changed)), server));
    }

    /** What the server says of the design Done last sent: turned down, so the drawing is kept for the player. */
    public static void refused() {
        RefusedDrawing.refused();
    }

    /**
     * Each client tick: out of any world, as between one server and the next, no drawing is kept, and signs are not
     * free until the next server says so.
     */
    public static void clientTick() {
        if (Minecraft.getInstance().level == null) {
            RefusedDrawing.forgotten();
            BillRow.toldFree(false);
        }
    }

    /** What the server says, as the player joins and as it changes: whether signs are free where they stand. */
    public static void toldFree(boolean free) {
        BillRow.toldFree(free);
    }

    /**
     * Opens the designer on a placed sign's design, the sign by its anchor, as the server asked, its size fixed:
     * closing, it sends the design Done saved, or none, which closes the server's editing session either way.
     */
    public static void openPlaced(BlockPos anchor, Design design, Consumer<CustomPacketPayload> server) {
        ClientLevel level = Minecraft.getInstance().level;
        String sign = "sign " + (level == null ? "" : level.dimension()) + " " + anchor.toShortString();
        show(new DesignerScreen(sign, design, true, saved -> Optional.of(new EditPlacedSign(saved)), server));
    }

    private static void show(DesignerScreen screen) {
        //? if >=26.2 {
        /*Minecraft.getInstance().gui.setScreen(screen);
        *///?} else {
        Minecraft.getInstance().setScreen(screen);
        //?}
    }

    @Override
    protected void init() {
        showing = this;
        side = sideWidth();
        hintRows = hints().stream().mapToInt(hint -> hintLines(hint).size()).max().orElse(1);
        trays.clear();
        covered.clear();
        int top = PAD + BUTTON_HEIGHT + PAD;
        sizeButton = addRenderableWidget(button(sizeLabel(), this::togglePicker, PAD, PAD, side));
        sizeButton.active = !sizeFixed;
        int edge = width - PAD - 3 * 44 + GAP;
        undoButton = addRenderableWidget(button(label("undo"), () -> keyGesture(Key.UNDO), edge, PAD, 42));
        redoButton = addRenderableWidget(button(label("redo"), () -> keyGesture(Key.REDO), edge + 44, PAD, 42));
        addRenderableWidget(button(label("clear"), () -> edit(gestures.editor().cleared()), edge + 88, PAD, 42));
        int y = top;
        for (Tool tool : List.of(Tool.DRAW, Tool.EDIT)) {
            addRenderableWidget(button(label(tool.name()), () -> take(tool), PAD, y, side)
                .chosenWhile(() -> gestures.editor().tool() == tool));
            y += BUTTON_HEIGHT + GAP;
        }
        y += PAD;
        for (Thickness thickness : Thickness.values()) {
            addRenderableWidget(button(label(thickness.name()), () -> edit(gestures.editor().thickened(thickness)),
                PAD, y, side).chosenWhile(() -> gestures.editor().thickness() == thickness));
            y += BUTTON_HEIGHT + GAP;
        }
        boardButton = addRenderableWidget(button(boardLabel(), this::toggleBoard, PAD, y + PAD, side)
            .chosenWhile(() -> gestures.editor().design().backing() == Backing.BOARD));
        effectButton = addRenderableWidget(button(effectLabel(), this::nextEffect, PAD, y + PAD + BUTTON_HEIGHT + GAP,
            side));
        switchingButton = addRenderableWidget(button(switchingLabel(), this::nextSwitching, PAD,
            y + PAD + 2 * (BUTTON_HEIGHT + GAP), side));
        int paletteLeft = width - PAD - PALETTE;
        int hexTop = top + paletteRows() * (SWATCH + GAP) + PAD;
        hex = addRenderableWidget(new NeonField(font, paletteLeft + CHIP + GAP, hexTop, PALETTE - CHIP - GAP, FIELD,
            label("hex")));
        hex.setMaxLength(7);
        hex.setValue(Palette.hex(gestures.editor().color()));
        hex.setResponder(this::typedHex);
        int shapesTop = hexTop + FIELD + PAD;
        addRenderableWidget(button(label("shapes"), this::toggleShapes, paletteLeft, shapesTop, PALETTE)
            .chosenWhile(() -> gestures.editor().tool() == Tool.SHAPE));
        int lineTop = shapesTop + BUTTON_HEIGHT + GAP;
        lineBox = addRenderableWidget(new NeonField(font, paletteLeft, lineTop, PALETTE, FIELD, label("text"))
            .litWhile(() -> gestures.editor().tool() == Tool.TEXT));
        lineBox.setMaxLength(LINE_LENGTH);
        lineBox.hinted(label("text.hint"));
        lineBox.setValue(gestures.editor().line().text());
        lineBox.setResponder(this::typedLine);
        int lettersTop = lineTop + FIELD + GAP;
        smaller = addRenderableWidget(button(label("letters.smaller"), () -> stepLetters(-1), paletteLeft, lettersTop,
            BUTTON_HEIGHT));
        larger = addRenderableWidget(button(label("letters.larger"), () -> stepLetters(1),
            paletteLeft + PALETTE - BUTTON_HEIGHT, lettersTop, BUTTON_HEIGHT));
        // The library's name, Save and Open at the column's foot, Save and Open beside Done and Cancel.
        int libraryTop = height - PAD - BUTTON_HEIGHT;
        nameBox = addRenderableWidget(new NeonField(font, paletteLeft, libraryTop - GAP - FIELD, PALETTE, FIELD,
            label("name")));
        nameBox.setMaxLength(DesignLibrary.LONGEST_NAME);
        nameBox.hinted(label("name.hint"));
        int half = (PALETTE - GAP) / 2;
        addRenderableWidget(button(label("save"), this::saveDesign, paletteLeft, libraryTop, half));
        addRenderableWidget(button(label("open"), this::toggleLibrary, paletteLeft + PALETTE - half, libraryTop,
            half));
        int bottom = height - PAD - BUTTON_HEIGHT;
        addRenderableWidget(button(label("done"), this::done, width / 2 - 72, bottom, 70));
        addRenderableWidget(button(label("cancel"), this::onClose, width / 2 + 2, bottom, 70));
        trays.add(around(sizeButton.getX(), PAD, side, BUTTON_HEIGHT));
        trays.add(around(edge, PAD, width - PAD - edge, BUTTON_HEIGHT));
        trays.add(around(PAD, top, side, switchingButton.getY() + BUTTON_HEIGHT - top));
        trays.add(around(paletteLeft, top, PALETTE, libraryTop + BUTTON_HEIGHT - top));
        trays.add(around(width / 2 - 72, bottom, 144, BUTTON_HEIGHT));
    }

    private static NeonButton button(Component label, Runnable pressed, int x, int y, int width) {
        return new NeonButton(label, pressed, x, y, width, BUTTON_HEIGHT);
    }

    // A tray round controls taking a box, as left, top, right, bottom.
    private static int[] around(int x, int y, int across, int up) {
        return new int[] {x - TRAY, y - TRAY, x + across + TRAY, y + up + TRAY};
    }

    // A tool's hint, said under the grid.
    private static Component toolHint(Tool tool) {
        return label("hint." + tool.name());
    }

    // Every hint said under the grid but a shape's or a swatch's name, which the grid leaves room for: each tool's,
    // why a line isn't set, each way, and Escape's asking.
    private static List<Component> hints() {
        return Stream.concat(Stream.concat(Arrays.stream(Tool.values()).map(DesignerScreen::toolHint),
            Arrays.stream(Fit.values()).filter(fit -> fit != Fit.SET).map(DesignerScreen::refusal)),
            Stream.concat(Stream.concat(Stream.of(label("hint.discard"), label("brought_back")), libraryHints()),
                BillRow.hints())).toList();
    }

    // Everything said of the library in the hint, of the widest name it shows, for the room it may take.
    private static Stream<Component> libraryHints() {
        String name = "W".repeat(DesignLibrary.LONGEST_NAME);
        return Stream.of("saved", "replace", "replaced", "not_saved", "no_name", "no_library", "deleted", "not_deleted",
            "example_kept", "empty", "hint.example", "hint.saved", "hint.asking", "opened", "wrong_size")
            .map(said -> LibraryPanel.said(said, name, 8, 6, 8, 6));
    }

    // Why a line isn't set, said under the grid.
    private static Component refusal(Fit fit) {
        return fit == Fit.PAST_LIMITS ? Component.translatable(KEY + "hint.text.past_limits", Limits.MAX_TUBES,
            Limits.MAX_POINTS) : label("hint.text." + fit.name());
    }

    // A hint's lines, wrapped to the room between the columns, so it never runs under their buttons.
    private List<FormattedCharSequence> hintLines(Component hint) {
        int[] between = between();
        return font.split(hint, between[1] - between[0]);
    }

    // Where a hint's lines are drawn, each as left, top, right, bottom: centered between the columns, the last just
    // over Done.
    private List<int[]> hintBoxes(List<FormattedCharSequence> lines) {
        int[] between = between();
        int middle = (between[0] + between[1]) / 2;
        List<int[]> boxes = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            int across = font.width(lines.get(i));
            int top = height - PAD - BUTTON_HEIGHT - HINT * (lines.size() - i);
            boxes.add(new int[] {middle - across / 2, top, middle - across / 2 + across, top + font.lineHeight});
        }
        return boxes;
    }

    // The bill of the design as Done would save it, for the player as they are now: nothing in creative, nor while
    // Done would save nothing.
    private List<BillRow.Shown> billed() {
        return bill.shown(gestures.editor().finished().design(), minecraft == null ? null : minecraft.player);
    }

    // The span the bill is drawn along, as left and right: between the size button and Undo, where the title is.
    private int[] billSpan() {
        return new int[] {sizeButton.getX() + sizeButton.getWidth() + GAP, undoButton.getX() - GAP};
    }

    // The title's left and right, centered between the size button and Undo, or 0, 0 where it does not fit there: it
    // is left out, the screen's narration saying it still.
    private int[] titleSpan() {
        int from = sizeButton.getX() + sizeButton.getWidth() + GAP;
        int to = undoButton.getX() - GAP;
        int across = font.width(title);
        return across > to - from ? new int[] {0, 0} : new int[] {(from + to - across) / 2, (from + to + across) / 2};
    }

    // The hint's rows, widest line and top, as the tool's hint is drawn now, for the play tests.
    private String hintReport() {
        List<FormattedCharSequence> lines = hintLines(toolHint(gestures.editor().tool()));
        int widest = lines.stream().mapToInt(font::width).max().orElse(0);
        return lines.size() + "," + widest + "," + (height - PAD - BUTTON_HEIGHT - HINT * lines.size());
    }

    // The labels of the widgets hidden now, for the play tests.
    private String hiddenReport() {
        return children().stream().filter(child -> child instanceof AbstractWidget widget && !widget.visible)
            .map(child -> ((AbstractWidget) child).getMessage().getString()).collect(Collectors.joining(","));
    }

    // The labels of the widgets shown that any hint's lines would be drawn over, for the play tests: none where every
    // hint keeps clear of the buttons and fields.
    private String crowdedReport() {
        Set<String> crowded = new TreeSet<>();
        for (Component hint : hints()) {
            for (int[] box : hintBoxes(hintLines(hint))) {
                crowded.addAll(widgetsUnder(box));
            }
        }
        return String.join(",", crowded);
    }

    // The labels of the widgets shown that a box, as left, top, right, bottom, lies over.
    private List<String> widgetsUnder(int[] box) {
        return children().stream().filter(child -> child instanceof AbstractWidget widget && widget.visible
            && widget.getX() < box[2] && box[0] < widget.getX() + widget.getWidth() && widget.getY() < box[3]
            && box[1] < widget.getY() + widget.getHeight())
            .map(child -> ((AbstractWidget) child).getMessage().getString()).toList();
    }

    // The grid's room, as left, top, right, bottom, for the play tests.
    private String roomReport() {
        return Arrays.stream(room()).mapToObj(String::valueOf).collect(Collectors.joining(","));
    }

    // The title's span and the room for it, for the play tests.
    private String titleReport() {
        int[] span = titleSpan();
        return span[0] + "," + span[1] + "," + (sizeButton.getX() + sizeButton.getWidth()) + "," + undoButton.getX();
    }

    private static Component label(String name) {
        return Component.translatable(KEY + name.toLowerCase(Locale.ROOT));
    }

    private Component sizeLabel() {
        Design design = gestures.editor().design();
        return Component.translatable(KEY + "size", design.width(), design.height());
    }

    private Component boardLabel() {
        return label(gestures.editor().design().backing() == Backing.BOARD ? "board.on" : "board.off");
    }

    // The left column's width: SIDE, or as wide as the widest label it may show needs, in this language, so no label
    // scrolls ("Effect: Write-on" is wider than SIDE).
    private int sideWidth() {
        List<Component> labels = new ArrayList<>(List.of(sizeLabel(), label("board.on"), label("board.off"),
            label(Tool.DRAW.name()), label(Tool.EDIT.name())));
        Arrays.stream(Thickness.values()).map(thickness -> label(thickness.name())).forEach(labels::add);
        Arrays.stream(Effect.values()).map(effect -> label("effect." + effect.name())).forEach(labels::add);
        Arrays.stream(Switching.values()).map(switching -> label("switching." + switching.name())).forEach(labels::add);
        return Math.max(SIDE, labels.stream().mapToInt(font::width).max().orElse(0) + LABEL_ROOM);
    }

    // The effect of the next tube, and of the selected one while editing, which the effect button shows.
    private Component effectLabel() {
        return label("effect." + gestures.editor().effect().name());
    }

    // How the design answers redstone, which the switching button shows.
    private Component switchingLabel() {
        return label("switching." + gestures.editor().design().switching().name());
    }

    private static int paletteRows() {
        return (Palette.SWATCHES.size() + SWATCHES_ACROSS - 1) / SWATCHES_ACROSS;
    }

    /** Where the design's grid lies now: on the stage between the columns, as large as fits within its bezel. */
    private Grid grid() {
        int[] room = room();
        return Grid.fit(gestures.editor().design(), room[0] + STAGE, room[1] + STAGE, room[2] - room[0] - 2 * STAGE,
            room[3] - room[1] - 2 * STAGE);
    }

    // The room between the columns, under the top row and over the hint, as left, top, right, bottom: the grid's, and
    // the shapes panel's over it.
    private int[] room() {
        int[] between = between();
        return new int[] {between[0], PAD + BUTTON_HEIGHT + PAD, between[1],
            height - PAD - BUTTON_HEIGHT - HINT * hintRows - PAD};
    }

    // The room across between the columns, as left and right: the grid's and the hint's.
    private int[] between() {
        return new int[] {PAD + side + PAD, width - PAD - PALETTE - PAD};
    }

    // The shapes panel while it is open: over the grid's room against the palette's column, as large as fits.
    private Optional<ShapePicker> shapesShown() {
        int[] room = room();
        return shapesOpen ? Optional.of(ShapePicker.fit(room[0], room[1], room[2], room[3], SHAPE_CELL))
            : Optional.empty();
    }

    // A change made by a button, the hex color or the size picker, rather than on the grid.
    private void edit(Editor changed) {
        gestures.set(changed);
    }

    // Draw or Edit taken up, to work on the grid: the panels shut off it.
    private void take(Tool tool) {
        panelsShut();
        edit(gestures.editor().using(tool));
    }

    // A line typed: the text tool taken up with it, the shapes panel shut off the grid for it. What the Tube style
    // hasn't is taken back out at once, the rest of a paste kept and the cursor where it was among what is left, as a
    // field's filter would keep it out on every version (fields have no filter from 26.1).
    private void typedLine(String typed) {
        String kept = TubeFont.typed(typed);
        if (!kept.equals(typed)) {
            int cursor = lineBox.getCursorPosition() - (typed.length() - kept.length());
            lineBox.setValue(kept);
            // setValue leaves the selection's other end at the line's end: both ends put back at the cursor, or the
            // next character typed would take the place of all that lies between.
            lineBox.setCursorPosition(Math.clamp(cursor, 0, kept.length()));
            lineBox.setHighlightPos(lineBox.getCursorPosition());
        }
        panelsShut();
        edit(gestures.editor().writing(kept));
    }

    // The line's letters a step smaller or larger, through Lettering's heights, taking up the text tool.
    private void stepLetters(int steps) {
        panelsShut();
        edit(gestures.editor().lettersHigh(Lettering.stepped(gestures.editor().line().height(), steps)));
    }

    // A click a widget took: the line's field, focused, takes up the text tool with the line as typed.
    private boolean widgetClicked() {
        if (getFocused() == lineBox && gestures.editor().tool() != Tool.TEXT) {
            typedLine(lineBox.getValue());
        }
        return true;
    }

    private void toggleShapes() {
        shapesOpen = !shapesOpen;
        library.close();
        picker = null;
    }

    // The library panel opened, read afresh, or shut; the shapes panel and the size picker shut, and what was said of
    // the library let go, for the hint to name the design under the mouse.
    private void toggleLibrary() {
        shapesOpen = false;
        picker = null;
        notice = null;
        library.toggle();
    }

    // The shapes panel and the library panel both shut.
    private void panelsShut() {
        shapesOpen = false;
        library.close();
    }

    // The design saved in the library under the name typed, what came of it said in the hint.
    private void saveDesign() {
        tell(library.save(nameBox.getValue(), gestures.editor().finished().design(), now()));
    }

    // Something said of the library, shown in the hint a while.
    private void tell(Component said) {
        notice = said;
        noticeUntil = now() + LibraryPanel.SAID_MILLIS;
    }

    // What was said of the library, while it still shows.
    private Optional<Component> noticeNow() {
        return notice != null && now() < noticeUntil ? Optional.of(notice) : Optional.empty();
    }

    // The library panel while it is open, over the grid's room as the shapes panel is.
    private Optional<LibraryPicker> libraryShown() {
        return library.shown(room());
    }

    private void togglePicker() {
        panelsShut();
        picker = picker != null || sizeFixed ? null
            : new SizePicker(sizeButton.getX(), sizeButton.getY() + BUTTON_HEIGHT + GAP, PICKER_CELL);
    }

    // The next effect in turn, after the last the first again.
    private void nextEffect() {
        Effect[] effects = Effect.values();
        edit(gestures.editor().animated(effects[(gestures.editor().effect().ordinal() + 1) % effects.length]));
    }

    // The next way of answering redstone in turn, after the last the first again.
    private void nextSwitching() {
        Switching[] all = Switching.values();
        edit(gestures.editor().switched(all[(gestures.editor().design().switching().ordinal() + 1) % all.length]));
    }

    private void toggleBoard() {
        Backing now = gestures.editor().design().backing();
        edit(gestures.editor().backed(now == Backing.BOARD ? Backing.NONE : Backing.BOARD));
    }

    private void color(int rgb) {
        edit(gestures.editor().colored(rgb));
        if (!Palette.hex(rgb).equalsIgnoreCase(hex.getValue())) {
            hex.setValue(Palette.hex(rgb));
        }
    }

    private void typedHex(String typed) {
        OptionalInt rgb = Palette.parseHex(typed);
        if (rgb.isPresent() && rgb.getAsInt() != gestures.editor().color()) {
            edit(gestures.editor().colored(rgb.getAsInt()));
        }
    }

    // Done: a tube being drawn finished, as Enter would, and the design sent for the sign where it changed.
    private void done() {
        if (BillRow.waiting(billed())) {
            tell(BillRow.waited());
            return;
        }
        Design design = gestures.editor().finished().design();
        saved = design.equals(opened) ? null : design;
        onClose();
    }

    /**
     * Closing, whether by Done, Cancel or anything else: the server sent what closing makes of the design Done saved,
     * while the client is still connected, and the picture's texture let go.
     */
    @Override
    public void removed() {
        if (minecraft != null && minecraft.getConnection() != null) {
            closing.apply(Optional.ofNullable(saved)).ifPresent(server);
            if (saved != null) {
                RefusedDrawing.sent(sign, opened, saved);
            }
        }
        // Closed by the game, as the player dies or another screen takes its place: a changed drawing kept.
        Design drawn = gestures.editor().finished().design();
        if (!closedByPlayer && saved == null && !drawn.equals(opened)) {
            RefusedDrawing.keep(sign, opened, drawn);
        }
        texture.release();
        icons.release();
        library.release();
        iconsLook = null;
        showing = showing == this ? null : showing;
        super.removed();
    }

    /**
     * Closed by the player, by Done, Cancel or Escape, rather than by the game: a drawing closed while Done waits on
     * its bill is kept for this sign, as the player goes to gather what it takes; one brought back and closed otherwise
     * without Done is discarded, so it is not brought back again.
     */
    @Override
    public void onClose() {
        closedByPlayer = true;
        if (saved == null && waitingOnBill()) {
            RefusedDrawing.keep(sign, opened, gestures.editor().finished().design());
        } else if (broughtBack && saved == null) {
            RefusedDrawing.discarded();
        }
        super.onClose();
    }

    // Whether Done would wait on the bill: the design changed, and the player lacks some of what its bill takes.
    private boolean waitingOnBill() {
        return !gestures.editor().finished().design().equals(opened) && BillRow.waiting(billed());
    }

    /** The game goes on behind the designer, as it does behind a sign being written. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // The design the picture shows: the editor's, with the line in hand set where a click would set it, or the tube
    // being drawn in it once it has two points.
    private Design shownNow(@Nullable Point letteringAt) {
        Editor editor = gestures.editor();
        if (letteringAt != null) {
            return editor.lettered(letteringAt).design();
        }
        if (editor.drawing().size() < Limits.MIN_TUBE_POINTS) {
            return editor.design();
        }
        Tube drawn = Tube.open(editor.color(), editor.drawing()).withThickness(editor.thickness())
            .withEffect(editor.effect());
        return editor.design().hasRoomFor(drawn) ? editor.design().withTube(drawn) : editor.design();
    }

    // Paints and uploads the picture again where the design shown changed, or the game's clock moved on to a tick a
    // tube in it looks otherwise at; only then.
    private void refresh(@Nullable Point letteringAt) {
        Design now = shownNow(letteringAt);
        boolean changed = shown == null || !shown.equals(now);
        if (changed) {
            raster.paint(now);
            shown = now;
        }
        boolean moved = !raster.steady() && raster.at(gameTicks()) > 0;
        if (changed || moved) {
            texture.upload(raster);
        }
    }

    // The game's clock, in ticks, as the level the designer is opened in keeps it; 0 in none.
    private static long gameTicks() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }

    // The designer drawn with the background, under the buttons: drawn any earlier, the background's blur would smear
    // it.
    private void drawDesigner(GuiGraphics graphics, int mouseX, int mouseY) {
        Grid grid = grid();
        double[] mouse = exact(mouseX, mouseY);
        Point letteringAt = letteringAt(grid, mouse[0], mouse[1]);
        refresh(letteringAt);
        hideCovered();
        Editor editor = gestures.editor();
        undoButton.active = editor.history().canUndo();
        redoButton.active = editor.history().canRedo();
        smaller.active = editor.line().height() > Lettering.HEIGHTS.get(0);
        larger.active = editor.line().height() < Lettering.HEIGHTS.get(Lettering.HEIGHTS.size() - 1);
        sizeButton.setMessage(sizeLabel());
        boardButton.setMessage(boardLabel());
        effectButton.setMessage(effectLabel());
        switchingButton.setMessage(switchingLabel());
        if (!hex.isFocused() && !Palette.hex(editor.color()).equalsIgnoreCase(hex.getValue())) {
            hex.setValue(Palette.hex(editor.color()));
        }
        drawChrome(graphics, grid);
        texture.draw(graphics, grid.left(), grid.top(), grid.width(), grid.height());
        drawLines(graphics, grid);
        drawPoints(graphics, grid, editor, mouse[0], mouse[1]);
        drawLettering(graphics, grid, editor, letteringAt);
        drawLetters(graphics, editor);
        Swatch hovered = drawPalette(graphics, editor.color(), mouseX, mouseY);
        Optional<ShapePicker> shapes = shapesShown();
        Shape hoveredShape = shapes.flatMap(panel -> panel.shapeAt(mouseX, mouseY)).orElse(null);
        Optional<LibraryPicker> shelf = libraryShown();
        List<BillRow.Shown> billed = billed();
        int[] billSpan = billSpan();
        Component hint = discard.asking(editor.design(), now()) ? label("hint.discard")
            : noticeNow().or(() -> shelf.flatMap(panel -> library.hint(panel, mouseX, mouseY)))
                .or(() -> bill.hint(billed, billSpan[0], billSpan[1], BILL_TOP, mouseX, mouseY))
                .orElseGet(() -> hint(editor, hoveredShape, hovered, letteringAt));
        hintSaid = hint.getString();
        List<FormattedCharSequence> lines = hintLines(hint);
        List<int[]> boxes = hintBoxes(lines);
        for (int i = 0; i < lines.size(); i++) {
            Paint.text(graphics, font, lines.get(i), boxes.get(i)[0], boxes.get(i)[1], Chrome.MUTED);
        }
        int[] titleSpan = titleSpan();
        if (!billed.isEmpty()) {
            bill.draw(graphics, font, billed, billSpan[0], billSpan[1], BILL_TOP);
        } else if (titleSpan[1] > titleSpan[0]) {
            Paint.text(graphics, font, title.getString(), titleSpan[0], PAD + 6, Chrome.ACCENT);
        }
        if (picker != null) {
            drawPicker(graphics, mouseX, mouseY);
        }
        shapes.ifPresent(panel -> drawShapes(graphics, panel, editor, hoveredShape));
        shelf.ifPresent(panel -> library.draw(graphics, font, panel, mouseX, mouseY));
    }

    // The panel over the world, the trays the controls stand in, and the stage, the canvas's bezel on it.
    private void drawChrome(GuiGraphics graphics, Grid grid) {
        graphics.fill(0, 0, width, height, Chrome.BACKDROP);
        trays.forEach(tray -> Paint.fill(graphics, Chrome.tray(tray[0], tray[1], tray[2], tray[3])));
        int[] room = room();
        Paint.fill(graphics, Chrome.tray(room[0], room[1], room[2], room[3]));
        Paint.fill(graphics, Chrome.rings(grid.left() - 1, grid.top() - 1, grid.left() + grid.width() + 1,
            grid.top() + grid.height() + 1, Chrome.INK, Chrome.RULE, Chrome.INK));
    }

    // The hint under the grid: the shape or the swatch under the mouse named, why the line in hand isn't set where the
    // mouse is, or else the tool's.
    private static Component hint(Editor editor, @Nullable Shape shape, @Nullable Swatch swatch,
        @Nullable Point letteringAt) {
        if (shape != null) {
            return label("shape." + shape.name());
        }
        if (swatch != null) {
            return Component.translatable(KEY + "color." + swatch.name()).append(" " + Palette.hex(swatch.rgb()));
        }
        Fit fit = letteringAt == null ? Fit.SET : fitAt(editor, letteringAt);
        boolean refused = fit != Fit.SET && !(fit == Fit.EMPTY && editor.line().text().isBlank());
        return refused ? refusal(fit) : toolHint(editor.tool());
    }

    // Whether the line in hand sets with its top left at a point, or why not.
    private static Fit fitAt(Editor editor, Point at) {
        return Lettering.fit(editor.design(), editor.line().text(), editor.line().height(), at.x(), at.y());
    }

    // The mouse's place for a preview: unrounded, from the pointer as a click reads it, where that is the place the
    // frame was given rounded down, so a preview snaps where the click will; the frame's own otherwise. Read here, as
    // the game passes a screen the mouse's moves only while its window has focus.
    private double[] exact(int mouseX, int mouseY) {
        if (minecraft == null) {
            return new double[] {mouseX, mouseY};
        }
        Window window = minecraft.getWindow();
        double x = minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double y = minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        boolean same = (int) Math.floor(x) == mouseX && (int) Math.floor(y) == mouseY;
        return same ? new double[] {x, y} : new double[] {mouseX, mouseY};
    }

    // Where a click would set the line in hand: the point snapped under the mouse, finely with Shift, while the text
    // tool is in hand and nothing lies over the grid; null otherwise.
    @Nullable
    private Point letteringAt(Grid grid, double mouseX, double mouseY) {
        Editor editor = gestures.editor();
        boolean over = editor.tool() == Tool.TEXT && picker == null && !shapesOpen && !library.isOpen()
            && grid.contains(mouseX, mouseY, REACH);
        return over ? Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), hasShift()) : null;
    }

    // Where the line in hand would be set: its top left marked and the box its key points reach outlined, in spark
    // where it sets there and dashed where it is refused, the box kept within the grid's room, off the columns beside
    // it.
    private void drawLettering(GuiGraphics graphics, Grid grid, Editor editor, @Nullable Point at) {
        if (at == null) {
            letteringSaid = "";
            return;
        }
        Fit fit = fitAt(editor, at);
        letteringSaid = at.x() + "," + at.y() + "," + fit.name().toLowerCase(Locale.ROOT);
        boolean set = fit == Fit.SET;
        marker(graphics, grid.screenX(at.x()), grid.screenY(at.y()), set);
        int pad = grid.scale() + 1;
        int[] room = room();
        Lettering.bounds(editor.line().text(), editor.line().height(), at.x(), at.y())
            .ifPresent(box -> outlineWithin(graphics, room, new int[] {grid.screenX(box.left()) - pad,
            grid.screenY(box.top()) - pad, grid.screenX(box.right()) + pad, grid.screenY(box.bottom()) + pad}, set));
    }

    // Where a click lays a point or sets a line, centered on a place: a spark ring in ink, or a dashed one where it is
    // refused.
    private static void marker(GuiGraphics graphics, int x, int y, boolean taken) {
        Paint.fill(graphics, taken ? Chrome.rings(x - 3, y - 3, x + 3, y + 3, Chrome.SPARK, Chrome.INK)
            : Chrome.dashed(x - 4, y - 4, x + 4, y + 4, Chrome.REFUSED));
    }

    // An outline kept within a box, each as x0, y0, x1, y1, a side past it drawn along its edge: in spark, or dashed
    // where it is refused.
    private static void outlineWithin(GuiGraphics graphics, int[] box, int[] outline, boolean taken) {
        int x0 = Math.max(box[0], outline[0]);
        int y0 = Math.max(box[1], outline[1]);
        int x1 = Math.min(box[2], outline[2]);
        int y1 = Math.min(box[3], outline[3]);
        Paint.fill(graphics, taken ? Chrome.ring(x0, y0, x1, y1, Chrome.SPARK, false)
            : Chrome.dashed(x0, y0, x1, y1, Chrome.REFUSED));
    }

    // The line's letters' height, between the buttons stepping it, while they show.
    private void drawLetters(GuiGraphics graphics, Editor editor) {
        if (!smaller.visible) {
            return;
        }
        Component letters = Component.translatable(KEY + "letters", editor.line().height());
        int middle = (smaller.getX() + smaller.getWidth() + larger.getX()) / 2;
        Paint.text(graphics, font, letters.getString(), middle - font.width(letters) / 2, smaller.getY() + 6,
            Chrome.TEXT);
    }

    // The shapes panel over the grid: each shape's picture in the next tube's look, painted again where the look
    // changed; the shape in hand ringed as a chosen swatch is while the shape tool is, the one under the mouse muted.
    private void drawShapes(GuiGraphics graphics, ShapePicker panel, Editor editor, @Nullable Shape hovered) {
        Look look = new Look(editor.color(), editor.thickness());
        if (!look.equals(iconsLook)) {
            icons.upload(ShapeIcons.of(look.color(), look.thickness()));
            iconsLook = look;
        }
        Paint.fill(graphics, Chrome.popup(panel.left() - 3, panel.top() - 3, panel.left() + panel.width() + 3,
            panel.top() + panel.height() + 3));
        Shape held = editor.tool() == Tool.SHAPE ? editor.shape() : null;
        for (Shape shape : Shape.values()) {
            int x = panel.cellLeft(shape);
            int y = panel.cellTop(shape);
            icons.draw(graphics, x + 1, y + 1, panel.cell() - 2, panel.cell() - 2, ShapeIcons.u(shape),
                ShapeIcons.v(shape), ShapeIcons.SIDE, ShapeIcons.SIDE);
            Paint.fill(graphics, cellRings(x, y, panel.cell(), shape == held, shape == hovered));
        }
    }

    // The rings round a picture's cell of a side at its top left: a chosen one's ink, spark and ink, inside the cell;
    // muted round one under the mouse; none round the rest.
    static List<Chrome.Fill> cellRings(int x, int y, int cell, boolean chosen, boolean hovered) {
        if (chosen) {
            return Chrome.rings(x + 2, y + 2, x + cell - 2, y + cell - 2, Chrome.INK, Chrome.SPARK, Chrome.INK);
        }
        return hovered ? Chrome.ring(x, y, x + cell, y + cell, Chrome.MUTED, false) : List.of();
    }

    // The blocks' edges, and every snapping line, over the picture.
    private void drawLines(GuiGraphics graphics, Grid grid) {
        int bottom = grid.top() + grid.height();
        int right = grid.left() + grid.width();
        for (int x = 0; x <= grid.pixelsAcross(); x += Editor.SNAP) {
            int at = grid.screenX(x);
            graphics.fill(at, grid.top(), at + 1, bottom, line(x));
        }
        for (int y = 0; y <= grid.pixelsUp(); y += Editor.SNAP) {
            int at = grid.screenY(y);
            graphics.fill(grid.left(), at, right, at + 1, line(y));
        }
    }

    // The line at a pixel's edge: a block's, or a snapping line.
    private static int line(int pixel) {
        return pixel % Limits.PIXELS == 0 ? Chrome.BLOCK_LINE : Chrome.SNAP_LINE;
    }

    // The selected tube's points while editing, the drawn tube's while drawing and, there, where a click would lay one.
    private void drawPoints(GuiGraphics graphics, Grid grid, Editor editor, double mouseX, double mouseY) {
        if (editor.tool() == Tool.EDIT && editor.selected() != Editor.NONE) {
            drawPoints(graphics, grid, editor.design().tubes().get(editor.selected()).points(), Chrome.SPARK);
        }
        if (editor.tool() != Tool.DRAW) {
            return;
        }
        drawPoints(graphics, grid, editor.drawing(), Chrome.LIGHT);
        if (grid.contains(mouseX, mouseY, REACH)) {
            Point next = Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), hasShift());
            marker(graphics, grid.screenX(next.x()), grid.screenY(next.y()), true);
        }
    }

    // Points as small squares of a color in ink, a smooth one with an ink heart.
    private static void drawPoints(GuiGraphics graphics, Grid grid, List<Point> points, int argb) {
        for (Point point : points) {
            int x = grid.screenX(point.x());
            int y = grid.screenY(point.y());
            graphics.fill(x - 3, y - 3, x + 3, y + 3, Chrome.INK);
            graphics.fill(x - 2, y - 2, x + 2, y + 2, argb);
            if (!point.sharp()) {
                graphics.fill(x - 1, y - 1, x + 1, y + 1, Chrome.INK);
            }
        }
    }

    // The palette's swatches in ink, the color chosen ringed in ink, spark and ink, the one under the mouse muted
    // round, and the chip beside the hex field in the color, custom or not; the swatch under the mouse, if any.
    private Swatch drawPalette(GuiGraphics graphics, int color, int mouseX, int mouseY) {
        Swatch hovered = null;
        for (int i = 0; i < Palette.SWATCHES.size(); i++) {
            Swatch swatch = Palette.SWATCHES.get(i);
            int[] box = swatchBox(i);
            boolean over = inside(box, mouseX, mouseY);
            Paint.fill(graphics, swatch(box, swatch.rgb(), swatch.rgb() == color, over));
            hovered = over ? swatch : hovered;
        }
        int chip = hex.getX() - GAP - CHIP;
        Paint.fill(graphics, swatch(new int[] {chip, hex.getY(), chip + CHIP, hex.getY() + CHIP}, color, false, false));
        return hovered;
    }

    // A swatch's fills in its box, as x0, y0, x1, y1: its color in ink, ringed in ink, spark and ink where it is
    // chosen, muted round where it is under the mouse.
    private static List<Chrome.Fill> swatch(int[] box, int rgb, boolean chosen, boolean hovered) {
        List<Chrome.Fill> fills = new ArrayList<>();
        fills.add(new Chrome.Fill(box[0], box[1], box[2], box[3], 0xFF000000 | rgb));
        if (chosen) {
            fills.addAll(Chrome.rings(box[0] + 1, box[1] + 1, box[2] - 1, box[3] - 1, Chrome.INK, Chrome.SPARK,
                Chrome.INK));
        } else {
            fills.addAll(Chrome.ring(box[0], box[1], box[2], box[3], Chrome.INK, false));
        }
        if (hovered && !chosen) {
            fills.addAll(Chrome.ring(box[0] - 1, box[1] - 1, box[2] + 1, box[3] + 1, Chrome.MUTED, false));
        }
        return fills;
    }

    // A swatch's box, as x0, y0, x1, y1.
    private int[] swatchBox(int index) {
        int left = width - PAD - PALETTE + index % SWATCHES_ACROSS * (SWATCH + GAP);
        int top = PAD + BUTTON_HEIGHT + PAD + index / SWATCHES_ACROSS * (SWATCH + GAP);
        return new int[] {left, top, left + SWATCH, top + SWATCH};
    }

    private static boolean inside(int[] box, double x, double y) {
        return x >= box[0] && x < box[2] && y >= box[1] && y < box[3];
    }

    // The size picker's frame, round its cells and the size it names under them, as x0, y0, x1, y1.
    private int[] pickerFrame() {
        return new int[] {picker.left() - 2, picker.top() - 2, picker.left() + picker.width() + 2,
            picker.top() + picker.height() + 14};
    }

    // The widgets the size picker lies over hidden while it is open, as a menu hides what it is over: the screen draws
    // its widgets after the picker, which would otherwise show through it. Clicks reach none of them meanwhile. Only
    // those it hid are shown again: a widget hidden for any other reason stays hidden.
    private void hideCovered() {
        int[] frame = picker == null ? null : pickerFrame();
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget) {
                cover(widget, frame != null && overlaps(widget, frame));
            }
        }
    }

    // A widget hidden as the size picker comes over it, and shown again once the picker is off it, if it hid it.
    private void cover(AbstractWidget widget, boolean under) {
        if (under && widget.visible) {
            widget.visible = false;
            covered.add(widget);
        } else if (!under && covered.remove(widget)) {
            widget.visible = true;
        }
    }

    private static boolean overlaps(AbstractWidget widget, int[] box) {
        return widget.getX() < box[2] && widget.getX() + widget.getWidth() > box[0] && widget.getY() < box[3]
            && widget.getY() + widget.getHeight() > box[1];
    }

    // The size picker over the grid, a popup: each cell a size, those up to the one under the mouse lit in the pool
    // with a light rim, the rest a raised face lit along its top, those too large sunk in the ground.
    private void drawPicker(GuiGraphics graphics, int mouseX, int mouseY) {
        SizePicker.Size hovered = picker.sizeAt(mouseX, mouseY).orElse(null);
        int[] frame = pickerFrame();
        Paint.fill(graphics, Chrome.popup(frame[0], frame[1], frame[2], frame[3]));
        for (int row = 0; row < Limits.MAX_HEIGHT; row++) {
            for (int col = 0; col < Limits.MAX_WIDTH; col++) {
                boolean lit = hovered != null && col < hovered.width() && row < hovered.height();
                int x = picker.left() + col * PICKER_CELL;
                int y = picker.top() + row * PICKER_CELL;
                Paint.fill(graphics, sizeCell(x + 1, y + 1, x + PICKER_CELL - 1, y + PICKER_CELL - 1, lit,
                    Limits.sizeFits(col + 1, row + 1)));
            }
        }
        if (hovered != null) {
            Paint.text(graphics, font, Component.translatable(KEY + "size", hovered.width(), hovered.height())
                .getString(), picker.left(), picker.top() + picker.height() + 3, Chrome.TEXT);
        }
    }

    // A size picker's cell, from its top left up to its bottom right: lit, pickable or too large.
    private static List<Chrome.Fill> sizeCell(int x0, int y0, int x1, int y1, boolean lit, boolean fits) {
        if (lit) {
            return Chrome.box(x0, y0, x1, y1, Chrome.LIGHT, Chrome.POOL);
        }
        if (!fits) {
            return List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.GROUND));
        }
        return List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.RAISED),
            new Chrome.Fill(x0, y0, x1, y0 + 1, Chrome.RULE));
    }

    // A press the buttons and hex field did not take: the size picker's while it is open, closing it; a swatch's,
    // leaving the shapes panel open to show the shapes in the color; the shapes panel's while it is open, closing it;
    // or the grid's.
    private boolean pressed(double x, double y, int button, boolean shift) {
        notice = null;
        library.dropAsk();
        if (picker != null) {
            picker.sizeAt(x, y).ifPresent(size -> edit(gestures.editor().resized(size.width(), size.height())));
            picker = null;
            return true;
        }
        for (int i = 0; i < Palette.SWATCHES.size(); i++) {
            if (inside(swatchBox(i), x, y)) {
                setFocused(null);
                color(Palette.SWATCHES.get(i).rgb());
                return true;
            }
        }
        if (shapesOpen) {
            shapesShown().flatMap(panel -> panel.shapeAt(x, y))
                .ifPresent(shape -> edit(gestures.editor().holding(shape)));
            shapesOpen = false;
            return true;
        }
        Optional<LibraryPicker> shelf = libraryShown();
        if (shelf.isPresent()) {
            pressedLibrary(shelf.get(), x, y, button);
            return true;
        }
        Grid grid = grid();
        boolean known = button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!known || !grid.contains(x, y, REACH)) {
            return false;
        }
        setFocused(null);
        gestures.press(grid.pixelX(x), grid.pixelY(y), button == InputConstants.MOUSE_BUTTON_LEFT ? Gestures.Button.LEFT
            : Gestures.Button.RIGHT, shift, REACH / grid.scale(), System.nanoTime() / 1_000_000);
        return true;
    }

    // A click on the library panel: a design opened, in place of the one in the designer as one change, the panel
    // shut, unless the size is fixed and the design's another; a right click on one asking to delete it, or deleting
    // it; a click off them shutting the panel.
    private void pressedLibrary(LibraryPicker panel, double x, double y, int button) {
        Optional<LibraryPanel.Entry> entry = library.entryAt(panel, x, y);
        if (entry.isEmpty()) {
            library.close();
            return;
        }
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            library.rightClicked(entry.get()).ifPresent(this::tell);
            return;
        }
        Design design = entry.get().design();
        Design now = gestures.editor().design();
        if (sizeFixed && (design.width() != now.width() || design.height() != now.height())) {
            tell(LibraryPanel.said("wrong_size", entry.get().name(), design.width(), design.height(), now.width(),
                now.height()));
            return;
        }
        edit(gestures.editor().replaced(design));
        library.opened(entry.get());
        library.close();
        tell(LibraryPanel.said("opened", entry.get().name()));
    }

    private void dragged(double x, double y, boolean shift) {
        Grid grid = grid();
        gestures.drag(grid.pixelX(x), grid.pixelY(y), shift);
    }

    /**
     * A key, unless the hex field or the line's field has the keyboard, by its code, the letter the keyboard's
     * layout types on it, and the platform's shortcut modifier (Ctrl, a Mac's Cmd) and Shift ({@link Gestures#keyOf}):
     * whether the designer took it.
     */
    private boolean keyed(int key, @Nullable String typed, boolean shortcut, boolean shift) {
        boolean escape = key == InputConstants.KEY_ESCAPE;
        if (nameBox.isFocused() && named(key).equals("enter")) {
            if (!enterHeld) {
                enterHeld = true;
                saveDesign();
            }
            return true;
        }
        if (hex.isFocused() || lineBox.isFocused() || nameBox.isFocused()) {
            return escape && leftField();
        }
        if (escape && (picker != null || shapesOpen || library.isOpen())) {
            picker = null;
            panelsShut();
            return true;
        }
        if (escape && !gestures.editor().isDrawing()) {
            // Nothing is thrown away while Done waits on the bill: closing keeps the drawing, so Escape asks nothing.
            boolean losing = !gestures.editor().design().equals(opened) && !waitingOnBill();
            return !discard.closes(losing, gestures.editor().design(), now());
        }
        Optional<Key> gesture = Gestures.keyOf(named(key), typed, shortcut, shift);
        return gesture.isPresent() && keyGesture(gesture.get());
    }

    // A key's gesture, by a key or a button: whether the designer took it. Undo and Redo move the design off the one
    // last saved or opened, so a Save under its name asks again.
    private boolean keyGesture(Key gesture) {
        if (gesture == Key.UNDO || gesture == Key.REDO) {
            library.disowned();
        }
        return gestures.key(gesture);
    }

    // A key let go: Enter, once let go, saves again from the name field.
    private void released(int key) {
        if (named(key).equals("enter")) {
            enterHeld = false;
        }
    }

    // Escape in the hex or the line's field: the keyboard back from it, a half-typed line dropped, the hex showing the
    // color again. Taken, so the designer stays open.
    private boolean leftField() {
        if (lineBox.isFocused()) {
            lineBox.setValue("");
        }
        hex.setValue(Palette.hex(gestures.editor().color()));
        setFocused(null);
        return true;
    }

    // The moment, in milliseconds, for Escape's asking: a steady clock, not the wall's.
    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    // The name Gestures.keyOf takes for a key, by the version's own key codes (SDL's from 26.3, GLFW's before).
    private static String named(int key) {
        return switch (key) {
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> "enter";
            case InputConstants.KEY_ESCAPE -> "escape";
            case InputConstants.KEY_DELETE -> "delete";
            case InputConstants.KEY_BACKSPACE -> "backspace";
            case InputConstants.KEY_Z -> "z";
            case InputConstants.KEY_Y -> "y";
            default -> "";
        };
    }

    //? if >=26.3 {
    /*// The letter a key's layout types: from 26.3, SDL's keycode for it, the character it types unshifted.
    @Nullable
    private static String typed(KeyEvent event) {
        return Character.isValidCodePoint(event.keycode()) ? Character.toString(event.keycode()) : null;
    }
    *///?} else if >=1.21.11 {
    /*// The letter a key's layout types, as GLFW names it, as the game names keys.
    @Nullable
    private static String typed(KeyEvent event) {
        return GLFW.glfwGetKeyName(event.key(), -1);
    }
    *///?}

    //? if >=1.21.11 {
    /*private boolean hasShift() {
        return minecraft != null && minecraft.hasShiftDown();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (picker == null && super.mouseClicked(event, doubleClick)) {
            return widgetClicked();
        }
        return pressed(event.x(), event.y(), event.button(), event.hasShiftDown());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (gestures.isDragging()) {
            dragged(event.x(), event.y(), event.hasShiftDown());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        gestures.release();
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return keyed(event.key(), typed(event), event.hasControlDownWithQuirk(), event.hasShiftDown())
            || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        released(event.key());
        return super.keyReleased(event);
    }
    *///?} else {
    private boolean hasShift() {
        return hasShiftDown();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picker == null && super.mouseClicked(mouseX, mouseY, button)) {
            return widgetClicked();
        }
        return pressed(mouseX, mouseY, button, hasShiftDown());
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (gestures.isDragging()) {
            dragged(mouseX, mouseY, hasShiftDown());
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        gestures.release();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return keyed(keyCode, GLFW.glfwGetKeyName(keyCode, -1), hasControlDown(), hasShiftDown())
            || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        released(keyCode);
        return super.keyReleased(keyCode, scanCode, modifiers);
    }
    //?}

    /** The wheel over the library panel scrolls it a row. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Optional<LibraryPicker> shelf = libraryShown();
        if (shelf.isPresent() && shelf.get().contains(mouseX, mouseY)) {
            library.scrolled(shelf.get(), scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    //? if >=26.1 {
    /*@Override
    public void extractBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        drawDesigner(graphics, mouseX, mouseY);
    }
    *///?} else {
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        drawDesigner(graphics, mouseX, mouseY);
    }
    //?}
}
