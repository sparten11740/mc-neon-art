package dev.neonart.designer.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.neonart.NeonArt;
import dev.neonart.design.DesignClips;
import dev.neonart.design.DesignLibrary;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.rules.Chrome;
import dev.neonart.designer.rules.ButtonFace;
import dev.neonart.designer.rules.ChromeIcons;
import dev.neonart.designer.rules.ChromeIcons.Icon;
import dev.neonart.designer.rules.DesignerLayout;
import dev.neonart.designer.rules.DesignerLayout.Box;
import dev.neonart.designer.rules.DiscardAsk;
import dev.neonart.designer.rules.Editor;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Gestures;
import dev.neonart.designer.rules.Gestures.Clip;
import dev.neonart.designer.rules.Gestures.Clipping;
import dev.neonart.designer.rules.Gestures.Floating;
import dev.neonart.designer.rules.Gestures.Key;
import dev.neonart.designer.rules.Gestures.TypingKey;
import dev.neonart.designer.rules.HollowTubes;
import dev.neonart.designer.rules.Grid;
import dev.neonart.designer.rules.Hits;
import dev.neonart.designer.rules.LibraryPicker;
import dev.neonart.designer.rules.Menu;
import dev.neonart.designer.rules.Palette;
import dev.neonart.designer.rules.Palette.Swatch;
import dev.neonart.designer.rules.Raster;
import dev.neonart.designer.rules.ShapeIcons;
import dev.neonart.designer.rules.ShapePicker;
import dev.neonart.designer.rules.SizePicker;
import dev.neonart.designer.rules.TimingWords;
import dev.neonart.designer.rules.Typing;
import dev.neonart.designer.rules.Words;
import dev.neonart.effects.rules.Effects;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Line;
import dev.neonart.net.DesignPackets.EditHeldSign;
import dev.neonart.net.DesignPackets.EditPlacedSign;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.templates.rules.Templates;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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
/*import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
*///?}

/**
 * The designer (docs/backlog/05-designer.md), opened by a Neon Sign used in the air, or on a block while blank: the
 * design's grid in the middle, painted as it looks lit ({@link Raster}, uploaded by {@link DesignerTexture}), its
 * blocks and snapping lines over it, each tube as bright as its effect has it by the game's clock, painted again at
 * each tick it looks otherwise; the size picker and undo, redo and clear along the top, and between them the title, or
 * in survival what Done would take ({@link BillRow}); the tools, thicknesses, backing, effect and how the sign answers
 * redstone down the left; the palette, the shapes, the text tool's letters, and a name with Save and Open down the
 * right, text typed on the board itself, the shapes panel opening over the grid ({@link ShapePicker}, its pictures
 * painted by {@link ShapeIcons}), and the library of saved designs too ({@link LibraryPanel}); Done and Cancel at the
 * bottom, with a hint of what the tool does. The mouse and keys go through {@link Gestures}, the same on every version;
 * only the screen's own calls differ, in {@code //? if} blocks. Nothing reaches the server before Done, which sends the
 * design for the sign in that hand ({@link EditHeldSign}) where it changed.
 */
public final class DesignerScreen extends Screen {
    private static final String KEY = NeonArt.MOD_ID + ".designer.";
    // Whether the game runs on a Mac, where Cmd is the shortcut modifier and a Ctrl+click a right click.
    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");
    // The shortcut modifier's name, as the hints say it and the keyboard labels it: Cmd on a Mac; elsewhere Ctrl, Strg
    // in German.
    private static final Component SHORTCUT = label(MAC ? "shortcut.mac" : "shortcut.other");
    // The keys a menu's options take, by Gestures.keyOf's names, while one is open.
    private static final Set<String> MENU_KEYS = Set.of("up", "down", "left", "right", "enter", "tab");
    // The Delete key's name as the keyboard labels it: a Mac's is the one left of its Backspace.
    private static final Component DELETE_KEY = label(MAC ? "key.delete.mac" : "key.delete.other");
    // The Menu key's code: SDL's scancode for it from 26.3, GLFW's key before.
    //? if >=26.3 {
    /*private static final int KEY_MENU = 101;
    *///?} else {
    private static final int KEY_MENU = GLFW.GLFW_KEY_MENU;
    //?}
    // The top of the bill's icons, in the top row of buttons, in the screen's units.
    private static final int BILL_TOP = DesignerLayout.PAD + 2;
    // The size picker's cells, and how near a point a click finds it, in the screen's units.
    private static final int PICKER_CELL = 12;
    // How far the size picker's cells stand in from its frame's outer edge.
    private static final int PICKER_INSET = 2;
    // The largest side of a cell of the shapes panel, in the screen's units.
    private static final int SHAPE_CELL = 24;
    private static final double REACH = 6;
    // How long the caret shows steady after typing, and then how long it shows and hides in turn, in milliseconds.
    private static final long CARET_STEADY = 500;
    private static final long CARET_BLINK = 500;
    // How long typing pauses before the narrator reads the line, in milliseconds.
    private static final long NARRATION_PAUSE = 400;
    // How far the canvas keeps within the stage, its bezel between, in the screen's units.
    private static final int STAGE = 4;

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
    private final LibraryPanel library = new LibraryPanel(kept, Templates.NAMED.stream()
        .map(template -> new LibraryPanel.Entry(label("template." + template.id()).getString(), template.design(),
            true)).toList());
    // The name to save the design under, typed.
    private NeonField nameBox;
    // What was last said of the library, and until when it shows in the hint; null while nothing is.
    @Nullable
    private Component notice;
    private long noticeUntil;
    // Whether a click would lay nothing for the tube being drawn, its glass pressing into a tube's, as last drawn.
    private boolean drawRefused;
    // The line in hand's fit last asked, and the editor and point it was asked for.
    private Fit fit = Fit.SET;
    @Nullable
    private Editor fitEditor;
    @Nullable
    private Point fitPoint;
    // Which way the text typed doesn't fit the grid, as last asked, and the editor it was asked for.
    private Editor.OffGrid offGrid = Editor.OffGrid.SIDE;
    @Nullable
    private Editor offGridEditor;
    // Where a click would put a caret, as last worked out, and the editor, mouse's place and text's place it was
    // worked out for: text that doesn't set is laid out whole to place it.
    @Nullable
    private Point mark;
    @Nullable
    private Editor markEditor;
    @Nullable
    private Point markFrom;
    private Optional<Point> markTyped = Optional.empty();
    // Whether what was last said refuses something, as Done waiting on the bill does.
    private boolean noticeRefusing;
    // Whether Enter is held since it saved from the name field: its repeats save nothing, so holding it never confirms
    // a Save's ask to replace.
    private boolean enterHeld;
    // The hint's words as last drawn, for the play tests.
    private String hintSaid = "";
    // Where the controls lie, by the screen's size, as last laid out.
    private DesignerLayout layout;
    // The chrome's icons, uploaded as the screen first lays out.
    private final DesignerTexture chromeIcons = new DesignerTexture("chrome");
    private boolean iconsUploaded;
    // What every effect's label begins with, which the effect button leaves out beside its icon.
    private String effectPrefix = "";
    // What every font's label begins with, which the font button leaves out beside its sample letter.
    private String fontPrefix = "";
    // The library's Save, shown with the name field while the library panel is open.
    private Button saveButton;
    // The library's tabs, along the top of its panel while it is open.
    private Button templatesTab;
    private Button savedTab;
    // The widgets the size picker hid, to show again once it is off them, and only them.
    private final Set<AbstractWidget> covered = new HashSet<>();
    // The design the picture shows, uploaded; null until the first frame uploads it.
    private Design shown;
    private SizePicker picker;
    // The menu of a setting open from its button, its options among the widgets while it is, what they offer, and
    // whether one was picked, to shut it before the next frame, the click that picked it still being handled.
    @Nullable
    private Menu menu;
    @Nullable
    private Button menuButton;
    private List<NeonButton> menuOptions = List.of();
    private List<Option> menuOffers = List.of();
    private boolean menuPicked;
    private Button sizeButton;
    private Button undoButton;
    private Button redoButton;
    private Button boardButton;
    private Button effectButton;
    private NeonButton delayButton;
    private NeonButton speedButton;
    private Button fontButton;
    private Button switchingButton;
    // Whether Escape closes now, or asks first, as something changed.
    private final DiscardAsk discard = new DiscardAsk();
    // Whether Done saves without text typed on the board that won't set: only when pressed again soon after it asked.
    private final DiscardAsk doneAsk = new DiscardAsk();
    // The buttons stepping the letters' height down and up.
    private Button smaller;
    private Button larger;
    // Where text typed on the board stands and whether it sets there (x,y,fit), or else where a click would put a
    // caret (x,y,caret), as last drawn, for the play tests.
    private String letteringSaid = "";
    // How text typed on the board shows, for the editor and the place it was worked out for, as finding where its
    // glass would press takes a while on a full design.
    private TypingLook typingLook;
    // The system's clipboard, which tubes are copied to and pasted from; how the tubes floating to be pasted showed as
    // last drawn.
    private final GameClipboard clipboard = new GameClipboard();
    private FloatLook floatLook;
    // When the text typed on the board or its caret last changed, for the caret to show steady while typing and blink
    // after, and for the narrator to read the line once typing pauses; whether it has read it since.
    private long typingChangedAt;
    private boolean typingNarrated = true;
    // The tube a click would select with Edit in hand, under the mouse as last drawn; none else.
    private int hoveredTube = Editor.NONE;
    // How the tube selected showed as last drawn: dragged, handles, brackets, or empty for none.
    private String marked = "";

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
        gestures = new Gestures(opened.tubes().isEmpty() ? editor : editor.using(Tool.EDIT), clipboard);
        raster = Raster.canvas(opened);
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
     * A setting a menu offers, or something it does: its label, the words its button shows, beside its icon where it
     * has one, what it does, said under the mouse, what picking it does, whether it holds, and whether it would do
     * anything, greyed where it wouldn't.
     */
    private record Option(Component label, String words, @Nullable Icon icon, Component about, Runnable pick,
        BooleanSupplier holds, boolean live) {
        /** A setting, which always takes a pick. */
        Option(Component label, String words, @Nullable Icon icon, Component about, Runnable pick,
            BooleanSupplier holds) {
            this(label, words, icon, about, pick, holds, true);
        }
    }

    /**
     * What a play test reads of the designer open now, the screen's units GUI-scaled: the screen's size, the grid's top
     * left corner and the units a pixel takes, the design's size in pixels, the first swatch's top left and the step to
     * the next, the tool, the design's tubes and points, the points of the tube being drawn, the tube selected and its
     * points (x,y each, ~ after a smooth one), the color, the thickness, backing and switching, the size picker's top
     * left and cell (x,y,cell) while it is open, the hint's rows, widest line and top (rows,widest,top), the title's
     * span and the room for it between the buttons (left,right,from,to; the span 0,0 where it is left out), whether the
     * size is fixed, as a placed sign's is, the shape in hand, the shapes panel's top left and cell (x,y,cell) while it
     * is open, the hint's words as last drawn, the widgets hidden, as the size picker hides those it lies over, by
     * their labels, the widgets shown, by theirs, the text typed on the board for the text tool, its letters' height
     * and their font, where it stands and whether it sets there (x,y,fit), typed or waiting for the text tool under
     * another, or else where a click would put a caret (x,y,caret) while the mouse is over the grid with the tool,
     * where the text typed stands and its caret's line and column (x,y,row,column) while it is typed, the next tube's
     * effect, each tube's effect in order, the next tube's timing and each tube's in order ({@link
     * TimingWords#reported}), the library panel's designs by name (a template's marked *) and its top left, a card's
     * width, rows scrolled and shown, cards to a row and the steps from card to card across and down
     * (x,y,card,scroll,rows,across,stepX,stepY) and its tab while it is open, the bill in survival ({@link
     * BillRow#report}) and where its icons lie, the tick of the game's clock the picture was painted at, and how many
     * points the picture shows, the tube being drawn reaching where a click would lay its next, and the tube a click
     * would select with Edit in hand under the mouse, -1 for none, how the tube selected shows: by the dragged point's
     * handle alone (dragged), carried, by its handles, by brackets, or empty for none; every tube selected, in order,
     * as 0,2; each button shown's face ({@link NeonButton#face}), split by |; and the tubes floating to be pasted, how
     * far across and up from where they were copied, whether they paste there and how many (across,up,fit,tubes), or
     * empty while none float.
     */
    public record Report(int screenWidth, int screenHeight, int gridLeft, int gridTop, int scale, int pixelsAcross,
        int pixelsUp, int paletteLeft, int paletteTop, int swatchStep, String tool, int tubes, int points, int drawing,
        int selected, String selectedPoints, String color, String thickness, String backing,
        String switching, String picker, String hint, String title, String room, boolean sizeFixed, String holding,
        String shapes, String said, String hidden, String widgets, String crowded, String menu, String line,
        int letters, String font, String lettering, String typing,
        String effect, String effects, String timing, String timings, String library, String libraryPanel,
        String libraryTab, String bill, String billAt,
        long painted, int shownPoints, int hoveredTube, String marked, String chosen, String faces, String floating) {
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
            grid.pixelsAcross(), grid.pixelsUp(), swatch[0], swatch[1], showing.layout.swatch() + DesignerLayout.GAP,
            editor.tool().name().toLowerCase(Locale.ROOT), editor.design().tubes().size(), editor.design().pointCount(),
            editor.drawing().size(), editor.selected(), points, Palette.hex(editor.color()),
            editor.thickness().name().toLowerCase(Locale.ROOT),
            editor.design().backing().name().toLowerCase(Locale.ROOT),
            editor.design().switching().name().toLowerCase(Locale.ROOT), picker == null ? ""
                : picker.left() + "," + picker.top() + "," + picker.cell(), showing.hintReport(),
            showing.titleReport(), showing.roomReport(), showing.sizeFixed,
            editor.shape().name().toLowerCase(Locale.ROOT),
            showing.shapesShown().map(panel -> panel.left() + "," + panel.top() + "," + panel.cell()).orElse(""),
            showing.hintSaid, showing.hiddenReport(), showing.widgetsReport(), showing.crowdedReport(),
            showing.menuReport(), editor.line().text(),
            editor.line().height(), editor.line().style().name().toLowerCase(Locale.ROOT),
            showing.letteringSaid, showing.gestures.typingAt().map(at -> at.x() + "," + at.y() + ","
                + showing.gestures.typing().row() + "," + showing.gestures.typing().column()).orElse(""),
            editor.effect().name().toLowerCase(Locale.ROOT), editor.design().tubes().stream()
                .map(tube -> tube.effect().name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(" ")),
            TimingWords.reported(editor.timing()), editor.design().tubes().stream()
                .map(tube -> TimingWords.reported(tube.timing())).collect(Collectors.joining(" ")),
            showing.library.entries().stream().map(entry -> entry.name() + (entry.template() ? "*" : ""))
                .collect(Collectors.joining("|")),
            showing.libraryShown().map(panel -> panel.left() + "," + panel.top() + "," + panel.card() + ","
                + panel.scroll() + "," + panel.rowsShown() + "," + panel.across() + "," + (panel.card()
                + LibraryPicker.GAP) + "," + (panel.cardHeight() + LibraryPicker.GAP)).orElse(""),
            showing.library.isOpen() ? showing.library.tab().name().toLowerCase(Locale.ROOT) : "",
            BillRow.report(showing.billed()),
            BillRow.at(showing.billed(), showing.billSpan()[0], showing.billSpan()[1], BILL_TOP),
            (long) showing.raster.moment(), showing.shown == null ? 0 : showing.shown.pointCount(),
            showing.hoveredTube, showing.marked,
            editor.chosen().stream().map(String::valueOf).collect(Collectors.joining(",")), showing.facesReport(),
            showing.gestures.floating().map(floating -> floating.across() + "," + floating.up() + ","
                + floating.fit().name().toLowerCase(Locale.ROOT) + "," + floating.tubes().tubes().size()).orElse("")));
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
        covered.clear();
        menu = null;
        menuButton = null;
        menuOptions = List.of();
        menuOffers = List.of();
        menuPicked = false;
        if (!iconsUploaded) {
            chromeIcons.upload(ChromeIcons.of());
            iconsUploaded = true;
        }
        effectPrefix = prefix(Arrays.stream(Effect.values()).map(effect -> label("effect." + effect.name())));
        fontPrefix = prefix(Arrays.stream(Lettering.Style.values()).map(style -> label("font." + style.name())));
        layout = laidOut();
        DesignerLayout at = layout;
        sizeButton = addRenderableWidget(button(sizeLabel(), this::togglePicker, at.size()));
        sizeButton.active = !sizeFixed;
        boardButton = addRenderableWidget(worded(button(boardLabel(), this::toggleBoard, at.board())
            .icon(Icon.BOARD, chromeIcons).onWhile(() -> gestures.editor().design().backing() == Backing.BOARD),
            at.board(), () -> label("board").getString()));
        switchingButton = addRenderableWidget(worded(button(switchingLabel(), this::switchingMenu, at.redstone())
            .icon(() -> ChromeIcons.of(gestures.editor().design().switching()), chromeIcons)
            .onWhile(() -> gestures.editor().design().switching() != Switching.ALWAYS_ON), at.redstone(),
            () -> switchingLabel().getString()));
        undoButton = addRenderableWidget(button(label("undo"), () -> keyGesture(Key.UNDO), at.undo())
            .icon(Icon.UNDO, chromeIcons));
        redoButton = addRenderableWidget(button(label("redo"), () -> keyGesture(Key.REDO), at.redo())
            .icon(Icon.REDO, chromeIcons));
        addRenderableWidget(button(label("open"), this::toggleLibrary, at.library()).icon(Icon.LIBRARY, chromeIcons)
            .onWhile(library::isOpen));
        addRenderableWidget(railButton(label(Tool.DRAW.name()), () -> take(Tool.DRAW), at.tools().get(0), Icon.DRAW)
            .chosenWhile(() -> !shapesOpen && gestures.editor().tool() == Tool.DRAW));
        addRenderableWidget(railButton(label(Tool.EDIT.name()), () -> take(Tool.EDIT), at.tools().get(1), Icon.EDIT)
            .chosenWhile(() -> !shapesOpen && gestures.editor().tool() == Tool.EDIT));
        addRenderableWidget(railButton(label("shapes"), this::toggleShapes, at.tools().get(2), Icon.SHAPES)
            .chosenWhile(() -> shapesOpen || gestures.editor().tool() == Tool.SHAPE));
        addRenderableWidget(railButton(label("text"), () -> take(Tool.TEXT), at.tools().get(3), Icon.TEXT)
            .chosenWhile(() -> !shapesOpen && gestures.editor().tool() == Tool.TEXT));
        addRenderableWidget(railButton(label("clear"), () -> edit(gestures.editor().cleared()), at.clear(),
            Icon.CLEAR));
        List<Icon> strokes = List.of(Icon.THIN, Icon.REGULAR, Icon.BOLD);
        for (Thickness thickness : Thickness.values()) {
            addRenderableWidget(button(label(thickness.name()), () -> edit(gestures.editor().thickened(thickness)),
                at.strokes().get(thickness.ordinal())).icon(strokes.get(thickness.ordinal()), chromeIcons)
                .chosenWhile(() -> gestures.editor().thickness() == thickness));
        }
        NeonButton effect = button(effectLabel(), this::effectMenu, at.effect())
            .icon(() -> ChromeIcons.of(gestures.editor().effect()), chromeIcons);
        // The effect named beside its icon where the column gives it its width, its icon alone beside its delay and
        // speed elsewhere, named in the status line under the mouse as they are.
        effectButton = addRenderableWidget(at.effectNamed() ? effect.showing(() -> effectWords(
            gestures.editor().effect())) : effect);
        delayButton = addRenderableWidget(button(delayLabel(), this::stepDelay, at.timing().get(0))
            .icon(() -> ChromeIcons.delay(gestures.editor().timing().delay()), chromeIcons));
        speedButton = addRenderableWidget(button(speedLabel(), this::stepSpeed, at.timing().get(1))
            .icon(() -> ChromeIcons.of(gestures.editor().timing().speed()), chromeIcons));
        fontButton = addRenderableWidget(button(fontLabel(), this::fontMenu, at.font())
            .icon(() -> ChromeIcons.of(gestures.editor().line().style()), chromeIcons)
            .showing(() -> fontWords(gestures.editor().line().style())));
        smaller = addRenderableWidget(button(label("letters.smaller"), () -> stepLetters(-1), at.smaller())
            .icon(Icon.SMALLER, chromeIcons));
        larger = addRenderableWidget(button(label("letters.larger"), () -> stepLetters(1), at.larger())
            .icon(Icon.LARGER, chromeIcons));
        // The library's tabs along the top of its panel, and on Saved its name and Save, shown while it is open.
        templatesTab = addRenderableWidget(tabButton(label("library.tab.templates"),
            LibraryPanel.Tab.TEMPLATES, at.templates()));
        savedTab = addRenderableWidget(tabButton(label("library.tab.saved"), LibraryPanel.Tab.SAVED,
            at.saved()));
        nameBox = addRenderableWidget(field(at.name(), label("name")));
        nameBox.setMaxLength(DesignLibrary.LONGEST_NAME);
        nameBox.hinted(label("name.hint"));
        saveButton = addRenderableWidget(button(label("save"), this::saveDesign, at.save()));
        shelved();
        addRenderableWidget(button(label("done"), this::done, at.done()).primary());
        addRenderableWidget(button(label("cancel"), this::onClose, at.cancel()));
    }

    private static NeonButton button(Component label, Runnable pressed, Box box) {
        return new NeonButton(label, pressed, box.x(), box.y(), box.width(), box.height());
    }

    // A tab of the library: picking it, chosen while the panel shows it.
    private NeonButton tabButton(Component label, LibraryPanel.Tab tab, Box box) {
        return button(label, () -> showTab(tab), box).chosenWhile(() -> library.tab() == tab);
    }

    // A button of the rail: its icon, and its name beside it where the layout gave the rail room for names.
    private NeonButton railButton(Component label, Runnable pressed, Box box, Icon icon) {
        return worded(button(label, pressed, box).icon(icon, chromeIcons), box, label::getString);
    }

    // A button with an icon showing words beside it where the layout gave it their room, the icon alone elsewhere.
    private static NeonButton worded(NeonButton button, Box box, Supplier<String> words) {
        return box.width() > DesignerLayout.BUTTON ? button.showing(words) : button;
    }

    private NeonField field(Box box, Component label) {
        return new NeonField(font, box.x(), box.y(), box.width(), box.height(), label);
    }

    // Where the controls lie on the screen as it is, for the labels in the player's language, the status line as many
    // rows as its longest hint wraps to.
    private DesignerLayout laidOut() {
        int sizeWidth = font.width(Component.translatable(KEY + "size", Limits.MAX_WIDTH, Limits.MAX_HEIGHT));
        int named = Stream.of(label(Tool.DRAW.name()), label(Tool.EDIT.name()), label("shapes"), label("text"),
            label("clear")).mapToInt(font::width).max().orElse(0);
        int tab = Math.max(font.width(label("library.tab.templates")), font.width(label("library.tab.saved")));
        int effect = Arrays.stream(Effect.values()).mapToInt(each -> font.width(effectWords(each))).max().orElse(0);
        int fonts = Arrays.stream(Lettering.Style.values()).mapToInt(style -> font.width(fontWords(style))).max()
            .orElse(0);
        int mode = Arrays.stream(Switching.values())
            .mapToInt(switching -> font.width(label("switching." + switching.name()))).max().orElse(0);
        DesignerLayout.Widths widths = new DesignerLayout.Widths(sizeWidth, font.width(label("done")),
            font.width(label("cancel")), font.width(label("save")), named, tab, effect, fonts,
            font.width(label("board")), mode);
        List<Component> hints = hints();
        return DesignerLayout.fit(width, height, widths,
            across -> hints.stream().mapToInt(hint -> font.split(hint, across).size()).max().orElse(1));
    }

    // The library's tabs shown while its panel is open, its name field and Save while it shows Saved, and the keyboard
    // taken from those as they hide.
    private void shelved() {
        boolean open = library.isOpen();
        templatesTab.visible = open;
        savedTab.visible = open;
        open = open && library.tab() == LibraryPanel.Tab.SAVED;
        nameBox.visible = open;
        saveButton.visible = open;
        if (!open && (getFocused() == nameBox || getFocused() == saveButton)) {
            setFocused(null);
        }
    }

    // The words every label of a set begins with ("Effect: " for the effects in English), which a button showing one
    // of them leaves out beside its icon ({@link Words#shared}).
    private static String prefix(Stream<Component> set) {
        return Words.shared(set.map(Component::getString).toList());
    }

    // A tool's hint, said under the grid: Edit's naming the shortcut modifier.
    private static Component toolHint(Tool tool) {
        return tool == Tool.EDIT ? Component.translatable(KEY + "hint.edit", SHORTCUT) : label("hint." + tool.name());
    }

    // The hint of the tool in hand: Edit's, once a tube is selected, of what can be done to it, or to the several
    // selected, not how to select one; or, where the tube selected keeps a color off the palette, that a swatch picked
    // changes it for good.
    private static Component toolHint(Editor editor) {
        boolean selected = editor.tool() == Tool.EDIT && editor.selected() != Editor.NONE;
        if (selected && !Palette.has(editor.color())) {
            return label("hint.edit.older");
        }
        return !selected ? toolHint(editor.tool())
            : label(editor.chosen().size() > 1 ? "hint.edit.several" : "hint.edit.selected");
    }

    // Every hint said under the grid but a shape's or a swatch's name, which the grid leaves room for: each tool's,
    // Edit's with a tube selected, why text typed isn't set, each way, typed or waiting, Escape's and Done's asking,
    // and each font's raising the letters.
    private static List<Component> hints() {
        return Stream.concat(Stream.concat(Arrays.stream(Tool.values()).map(DesignerScreen::toolHint),
            Stream.concat(Arrays.stream(Fit.values()).filter(fit -> fit != Fit.SET).map(fit -> refusal(fit, Line.NONE,
                Editor.OffGrid.SIDE)),
                Arrays.stream(Fit.values()).map(DesignerScreen::waitingHint))),
            Stream.concat(Stream.concat(Stream.of(label("hint.discard"), label("hint.done.unplaced"),
                label("hint.done.floating"), label("hint.paste"), label("hint.paste.clashes"), label("clip.typing"),
                label("clip.first_line"), Component.translatable(KEY + "clip.line_full", Typing.LINE_LENGTH),
                label("clip.not_written"), label("clip.none"), label("clip.too_large"),
                label("clip.not_pasted"), pasteRefusal(Fit.PAST_LIMITS),
                clipWords(new Clipping(Clip.FLOATING, Limits.MAX_TUBES, Fit.SET)),
                label("brought_back"),
                label("hint.edit.selected"), label("hint.edit.several"), label("hint.edit.older"),
                label("hint.draw.clashes"), Component.translatable(KEY + "size.at_most", Limits.MAX_AREA),
                label("hint.text.off_grid.smallest"), label("hint.text.off_grid.lines"),
                label("hint.text.off_grid.lines.smallest"), label("hint.text.off_grid.letters"),
                label("hint.text.off_grid.letters.smallest")), Stream.concat(raisings(), libraryHints())),
                BillRow.hints())).toList();
    }

    // What picking each font says where it raises the letters to its smallest, for the room it may take.
    private static Stream<Component> raisings() {
        String shared = prefix(Arrays.stream(Lettering.Style.values()).map(style -> label("font." + style.name())));
        return Arrays.stream(Lettering.Style.values()).map(style -> Component.translatable(KEY + "font.raised",
            label("font." + style.name()).getString().substring(shared.length()), style.smallest()));
    }

    // Everything said of the library in the hint, of the widest name it shows, for the room it may take.
    private static Stream<Component> libraryHints() {
        String name = "W".repeat(DesignLibrary.LONGEST_NAME);
        return Stream.of("saved", "replace", "replaced", "not_saved", "no_name", "no_library", "deleted", "not_deleted",
            "template_kept", "hint.template", "hint.saved", "hint.asking", "hint.tab.templates", "hint.tab.saved",
            "opened", "wrong_size")
            .map(said -> LibraryPanel.said(said, name, 8, 6, 8, 6));
    }

    // Why the text typed on the board isn't set, said under the grid: off the grid, whether a line alone is too tall
    // for it, the lines together, or a line too wide, and where that is in a font already at its smallest, above the
    // lettering's, saying so, and to pick another font.
    private static Component refusal(Fit fit, Line line, Editor.OffGrid way) {
        boolean smallest = line.height() == line.style().smallest()
            && line.style().smallest() > Lettering.HEIGHTS.get(0);
        if (fit == Fit.OFF_GRID && way == Editor.OffGrid.LETTERS) {
            return label(smallest ? "hint.text.off_grid.letters.smallest" : "hint.text.off_grid.letters");
        }
        if (fit == Fit.OFF_GRID && way == Editor.OffGrid.LINES) {
            return label(smallest ? "hint.text.off_grid.lines.smallest" : "hint.text.off_grid.lines");
        }
        if (fit == Fit.OFF_GRID && smallest) {
            return label("hint.text.off_grid.smallest");
        }
        return fit == Fit.PAST_LIMITS ? Component.translatable(KEY + "hint.text.past_limits", Limits.MAX_TUBES,
            Limits.MAX_POINTS) : label("hint.text." + fit.name());
    }

    // Why the text typed on the board waiting for the text tool wasn't placed, or that it would be now, said under the
    // grid.
    private static Component waitingHint(Fit fit) {
        return fit == Fit.PAST_LIMITS ? Component.translatable(KEY + "hint.text.waiting.past_limits",
            Limits.MAX_TUBES, Limits.MAX_POINTS) : label("hint.text.waiting." + fit.name());
    }

    // A hint's lines, wrapped to the status line's width, so it never runs under Done.
    private List<FormattedCharSequence> hintLines(Component hint) {
        return font.split(hint, layout.status().width());
    }

    // Where a hint's lines are drawn, each as left, top, right, bottom: from the status line's left, the last on its
    // last row, beside Done.
    private List<int[]> hintBoxes(List<FormattedCharSequence> lines) {
        Box status = layout.status();
        List<int[]> boxes = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            int top = hintTop(lines.size()) + i * DesignerLayout.HINT;
            boxes.add(new int[] {status.x(), top, status.x() + font.width(lines.get(i)), top + font.lineHeight});
        }
        return boxes;
    }

    // The top of a hint's first line, of so many: centered on Done, as the layout places it.
    private int hintTop(int lines) {
        return layout.hintTop(lines);
    }

    // The bill of the design as Done would save it, for the player as they are now: nothing in creative, nor while
    // Done would save nothing.
    private List<BillRow.Shown> billed() {
        return bill.shown(gestures.editor().finished().design(), minecraft == null ? null : minecraft.player);
    }

    // The span the bill is drawn along, as left and right: between the sign's tray and the history's, where the title
    // is.
    private int[] billSpan() {
        return new int[] {layout.titleFrom(), layout.titleTo()};
    }

    // The title's left and right, centered between the sign's tray and the history's, or 0, 0 where it does not fit
    // there: it is left out, the screen's narration saying it still.
    private int[] titleSpan() {
        int from = layout.titleFrom();
        int to = layout.titleTo();
        int across = font.width(title);
        return across > to - from ? new int[] {0, 0} : new int[] {(from + to - across) / 2, (from + to + across) / 2};
    }

    // The hint's rows, widest line and top, as the tool's hint is drawn now, for the play tests.
    private String hintReport() {
        List<FormattedCharSequence> lines = hintLines(toolHint(gestures.editor().tool()));
        int widest = lines.stream().mapToInt(font::width).max().orElse(0);
        return lines.size() + "," + widest + "," + hintTop(lines.size());
    }

    // The labels of the widgets the size picker or a menu hides now, for the play tests.
    private String hiddenReport() {
        return children().stream().filter(covered::contains)
            .map(child -> ((AbstractWidget) child).getMessage().getString()).collect(Collectors.joining(","));
    }

    // The labels of the widgets shown, in order, for the play tests to see which hide.
    // Each button shown's face, for the play tests to measure, split by |.
    private String facesReport() {
        return children().stream().filter(child -> child instanceof NeonButton button && button.visible)
            .map(child -> ((NeonButton) child).face()).collect(Collectors.joining("|"));
    }

    private String widgetsReport() {
        return children().stream().filter(child -> child instanceof AbstractWidget widget && widget.visible)
            .map(child -> ((AbstractWidget) child).getMessage().getString()).collect(Collectors.joining("|"));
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
        return span[0] + "," + span[1] + "," + layout.titleFrom() + "," + layout.titleTo();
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

    // The font the text tool sets its lines in, which the font button shows.
    private Component fontLabel() {
        return label("font." + gestures.editor().line().style().name());
    }

    // A font's name alone, its label's words after what every font's label begins with.
    private String fontWords(Lettering.Style style) {
        return label("font." + style.name()).getString().substring(fontPrefix.length());
    }

    // The effect of the next tube, and of the selected one while editing, which the effect button shows.
    private Component effectLabel() {
        return label("effect." + gestures.editor().effect().name());
    }

    // The next tube's delay, and the selected tube's while editing, which the delay button's dial shows: in words, for
    // the status line under the mouse and narration.
    private Component delayLabel() {
        int delay = gestures.editor().timing().delay();
        return delay == 0 ? label("delay.none") : Component.translatable(KEY + "delay", TimingWords.share(delay));
    }

    // The next tube's speed, as the delay button its delay.
    private Component speedLabel() {
        Speed speed = gestures.editor().timing().speed();
        return label("speed." + speed.name());
    }

    // The delay button pressed: the next twelfth of the cycle, or the one before with Shift, round from the last to
    // none, for the next tube and every selected one, as the game's cycle buttons step.
    private void stepDelay() {
        int step = hasShift() ? Timing.STEPS - 1 : 1;
        edit(gestures.editor().delayed((gestures.editor().timing().delay() + step) % Timing.STEPS));
    }

    // The speed button pressed: the next speed, or the one before with Shift, as the delay button steps.
    private void stepSpeed() {
        Speed[] speeds = Speed.values();
        int step = hasShift() ? speeds.length - 1 : 1;
        edit(gestures.editor().sped(speeds[(gestures.editor().timing().speed().ordinal() + step) % speeds.length]));
    }

    // How the design answers redstone, which the switching button shows.
    private Component switchingLabel() {
        return label("switching." + gestures.editor().design().switching().name());
    }

    /** Where the design's grid lies now: on the stage between the columns, as large as fits within its bezel. */
    private Grid grid() {
        int[] room = room();
        return Grid.fit(gestures.editor().design(), room[0] + STAGE, room[1] + STAGE, room[2] - room[0] - 2 * STAGE,
            room[3] - room[1] - 2 * STAGE);
    }

    // The stage between the rail and the inspector, as left, top, right, bottom: the grid's, and the panels' over it.
    private int[] room() {
        return corners(layout.room());
    }

    // A box as left, top, right, bottom.
    private static int[] corners(Box box) {
        return new int[] {box.x(), box.y(), box.right(), box.bottom()};
    }

    // The shapes panel while it is open: on the stage against the inspector, within its bezel, as large as fits.
    private Optional<ShapePicker> shapesShown() {
        int[] room = room();
        return shapesOpen ? Optional.of(ShapePicker.fit(room[0] + STAGE, room[1] + STAGE, room[2] - STAGE,
            room[3] - STAGE, SHAPE_CELL)) : Optional.empty();
    }

    // A change made by a button, a swatch or the size picker, rather than on the grid.
    private void edit(Editor changed) {
        gestures.set(changed);
    }

    // A tool taken up from the rail, to work on the grid: the panels shut off it. Taking up another than the text tool
    // sets what was typed on the board.
    private void take(Tool tool) {
        panelsShut();
        edit(gestures.editor().using(tool));
    }

    // The letters a step smaller or larger, through Lettering's heights, taking up the text tool; text typed on the
    // board takes the new height at once.
    private void stepLetters(int steps) {
        panelsShut();
        Line line = gestures.editor().line();
        edit(gestures.editor().lettersHigh(Lettering.stepped(line.style(), line.height(), steps)));
    }

    private void toggleShapes() {
        shapesOpen = !shapesOpen;
        library.close();
        picker = null;
        shutMenu();
    }

    // The library panel opened, read afresh, or shut; the shapes panel, the size picker and the menu shut, and what was
    // said of the library let go, for the hint to name the design under the mouse.
    private void toggleLibrary() {
        shapesOpen = false;
        picker = null;
        shutMenu();
        notice = null;
        library.toggle();
    }

    // The shapes panel, the library panel and the menu shut.
    private void panelsShut() {
        shapesOpen = false;
        library.close();
        shutMenu();
    }

    // A tab of the library picked, and what was said of the library let go, for the hint to name the design under the
    // mouse.
    private void showTab(LibraryPanel.Tab tab) {
        notice = null;
        library.show(tab);
        shelved();
    }

    // The design saved in the library under the name typed, what came of it said in the hint.
    private void saveDesign() {
        tell(library.save(nameBox.getValue(), gestures.editor().finished().design(), now()));
    }

    // Something said of the library or of the letters, shown in the hint a while.
    private void tell(Component said) {
        notice = said;
        noticeRefusing = false;
        noticeUntil = now() + LibraryPanel.SAID_MILLIS;
    }

    // A size picked: the design made that size, and where tubes didn't fit it and were dropped, the hint says so a
    // while, and that Undo brings them back.
    private void sized(SizePicker.Size size) {
        Optional<Component> dropped = drops(size, "size.dropped", false);
        edit(gestures.editor().resized(size.width(), size.height()));
        dropped.ifPresent(this::tell);
    }

    // What making the design a size drops, said under a key: the tubes that don't lie wholly on its grid, one or how
    // many, with the size where asked; none where every tube fits.
    private Optional<Component> drops(SizePicker.Size size, String key, boolean naming) {
        Design design = gestures.editor().design();
        int dropped = design.tubes().size() - design.resized(size.width(), size.height()).tubes().size();
        if (dropped == 0) {
            return Optional.empty();
        }
        Object[] args = naming ? new Object[] {size.width(), size.height(), dropped} : new Object[] {dropped};
        return Optional.of(Component.translatable(KEY + key + (dropped == 1 ? ".one" : ".many"), args));
    }

    // Something refused, shown in the hint a while in the refusal's off-white.
    private void refuse(Component said) {
        tell(said);
        noticeRefusing = true;
    }

    // What was said of the library, while it still shows.
    private Optional<Component> noticeNow() {
        return notice != null && now() < noticeUntil ? Optional.of(notice) : Optional.empty();
    }

    // The library panel while it is open, on the stage under its tabs, and on Saved under its name and Save.
    private Optional<LibraryPicker> libraryShown() {
        int[] shelf = corners(library.tab() == LibraryPanel.Tab.SAVED ? layout.shelf() : layout.templateShelf());
        return library.shown(new int[] {shelf[0] + DesignerLayout.TRAY, shelf[1], shelf[2] - DesignerLayout.TRAY,
            shelf[3] - DesignerLayout.TRAY});
    }

    private void togglePicker() {
        panelsShut();
        picker = picker != null || sizeFixed ? null
            : new SizePicker(DesignerLayout.PAD - DesignerLayout.TRAY + PICKER_INSET, sizeButton.getY()
                + sizeButton.getHeight() + DesignerLayout.TRAY - 1 + PICKER_INSET, PICKER_CELL);
    }

    // The effects in a menu to the effect button's left, the next tube's selected: a pick sets the next tube's, and the
    // selected tube's while editing.
    private void effectMenu() {
        toggleMenu(effectButton, Arrays.stream(Effect.values()).map(effect -> new Option(
            label("effect." + effect.name()), effectWords(effect), ChromeIcons.of(effect),
            label("effect." + effect.name() + ".about"),
            () -> picked(gestures.editor().animated(effect)), () -> gestures.editor().effect() == effect)).toList(),
            false);
    }

    // The fonts in a menu to the font button's left, the text tool's selected: a pick takes up the text tool in it,
    // text typed on the board taking it at once; where that raises the letters to the font's smallest height, the hint
    // says so a while.
    private void fontMenu() {
        toggleMenu(fontButton, Arrays.stream(Lettering.Style.values()).map(style -> new Option(
            label("font." + style.name()), fontWords(style), ChromeIcons.of(style), Component.translatable(KEY
            + "font." + style.name().toLowerCase(Locale.ROOT) + ".about", style.smallest()), () -> pickFont(style),
            () -> gestures.editor().line().style() == style)).toList(), false);
    }

    // A font picked from the font menu, as fontMenu tells.
    private void pickFont(Lettering.Style style) {
        Editor changed = gestures.editor().inStyle(style);
        picked(changed);
        Line line = changed.line();
        if (line.height() > line.asked()) {
            tell(Component.translatable(KEY + "font.raised", fontWords(style), line.height()));
        }
    }

    // The ways of answering redstone in a menu under the redstone button, the design's selected: a pick sets it.
    private void switchingMenu() {
        toggleMenu(switchingButton, Arrays.stream(Switching.values()).map(switching -> new Option(
            label("switching." + switching.name()), label("switching." + switching.name()).getString(),
            ChromeIcons.of(switching),
            label("switching." + switching.name() + ".about"), () -> picked(gestures.editor().switched(switching)),
            () -> gestures.editor().design().switching() == switching)).toList(), true);
    }

    // An effect's name alone, its label's words after what every effect's label begins with.
    private String effectWords(Effect effect) {
        return label("effect." + effect.name()).getString().substring(effectPrefix.length());
    }

    // A menu opened from its button, or shut where it is the one open: its options as wide as the widest's words and
    // any icons need, under the button or to its left, within the stage, the size picker and the panels shut; the
    // keyboard's focus on the option holding now while the keyboard was used last.
    private void toggleMenu(Button button, List<Option> offers, boolean below) {
        boolean again = menuButton == button;
        picker = null;
        panelsShut();
        if (again) {
            return;
        }
        boolean icons = offers.stream().anyMatch(offer -> offer.icon() != null);
        int across = Math.max(button.getWidth(), ButtonFace.width(icons, offers.stream()
            .mapToInt(offer -> font.width(offer.words())).max().orElse(0)));
        Box at = new Box(button.getX(), button.getY(), button.getWidth(), button.getHeight());
        openMenu(below ? Menu.below(at, across, offers.size(), layout.room())
            : Menu.beside(at, across, offers.size(), layout.room()), button, offers);
        if (keyboardLast()) {
            IntStream.range(0, offers.size()).filter(i -> offers.get(i).holds().getAsBoolean()).findFirst()
                .ifPresent(i -> setFocused(menuOptions.get(i)));
        }
    }

    // A menu opened where it lies, from its button or none: its options among the widgets, greyed where they would do
    // nothing.
    private void openMenu(Menu opened, @Nullable Button from, List<Option> offers) {
        menu = opened;
        menuButton = from;
        menuOffers = offers;
        List<NeonButton> options = new ArrayList<>();
        for (int i = 0; i < offers.size(); i++) {
            Option offer = offers.get(i);
            NeonButton option = button(offer.label(), offer.pick(), menu.options().get(i)).chosenWhile(offer.holds())
                .showing(offer::words);
            option.active = offer.live();
            options.add(addRenderableWidget(offer.icon() == null ? option : option.icon(offer.icon(), chromeIcons)));
        }
        menuOptions = List.copyOf(options);
    }

    // The edit menu at a place on the screen, from its frame's top left, held within the stage, the size picker and
    // the panels shut: cut, copy, paste, duplicate and delete, each naming its key, greyed where it would do nothing.
    // The narrator reads it alike however it opened; opened by a key, the keyboard's focus is on its first live option.
    private void editMenu(int x, int y, boolean byKey) {
        picker = null;
        panelsShut();
        Editor editor = gestures.editor();
        boolean chosen = editor.tool() == Tool.EDIT && editor.selected() != Editor.NONE;
        String shortcut = SHORTCUT.getString() + "+";
        List<Option> offers = List.of(
            menuDoing(label("menu.cut"), label("menu.cut.about"), shortcut + "X", Key.CUT, chosen),
            menuDoing(label("menu.copy"), label("menu.copy.about"), shortcut + "C", Key.COPY, chosen),
            menuDoing(label("menu.paste"), label("menu.paste.about"), shortcut + "V", Key.PASTE,
                clipboard.tubes().isPresent()),
            menuDoing(label("menu.duplicate"), label("menu.duplicate.about"), shortcut + "D", Key.DUPLICATE, chosen),
            menuDoing(label("menu.delete"), label("menu.delete.about"), DELETE_KEY.getString(), Key.DELETE, chosen));
        int across = ButtonFace.width(false, offers.stream().mapToInt(offer -> font.width(offer.words())).max()
            .orElse(0));
        openMenu(Menu.at(x, y, across, offers.size(), layout.room()), null, offers);
        if (byKey) {
            IntStream.range(0, offers.size()).filter(i -> offers.get(i).live()).findFirst()
                .ifPresent(i -> setFocused(menuOptions.get(i)));
        }
        say(Component.translatable(KEY + "menu.narration", offers.stream().map(offer -> offer.live() ? offer.words()
            : Component.translatable(KEY + "menu.greyed", offer.words()).getString())
            .collect(Collectors.joining(", "))));
    }

    // A key while a menu is open: Up and Down, and Tab and Shift+Tab, step the keyboard's focus among its live options,
    // round the ends; Enter presses the one with the focus, the screen taking it, and nothing else; Left and Right do
    // nothing. The focus never leaves the menu for a button behind it, which Enter would press.
    private boolean menuKeyed(String name, boolean shift) {
        GuiEventListener focused = getFocused();
        int at = focused == null ? -1 : menuOptions.indexOf(focused);
        if (name.equals("enter")) {
            return at < 0;
        }
        boolean back = name.equals("up") || name.equals("tab") && shift;
        int next = name.equals("left") || name.equals("right") ? -1
            : Menu.stepped(menuOptions.stream().map(option -> option.active).toList(), at, back);
        if (next >= 0) {
            setFocused(menuOptions.get(next));
        }
        return true;
    }

    // Something the edit menu does, as its key does: its label and its key's name, what it does, and whether it would
    // do anything.
    private Option menuDoing(Component name, Component about, String key, Key gesture, boolean live) {
        return new Option(name, name.getString() + "  " + key, null, about, () -> menuDid(gesture), () -> false, live);
    }

    // Something picked from the edit menu, done as its key does it, the menu shut before the next frame is drawn.
    private void menuDid(Key gesture) {
        keyGesture(gesture);
        menuPicked = true;
    }

    // The edit menu opened by the Menu key or Shift+F10, with Edit in hand: at the tubes selected, the middle of the
    // box their points reach, or the grid's middle where none are.
    private boolean editMenuKeyed() {
        Editor editor = gestures.editor();
        if (editor.tool() != Tool.EDIT) {
            return false;
        }
        Grid grid = grid();
        List<Point> points = editor.chosen().stream().flatMap(tube -> editor.design().tubes().get(tube).points()
            .stream()).toList();
        IntSummaryStatistics xs = points.stream().mapToInt(Point::x).summaryStatistics();
        IntSummaryStatistics ys = points.stream().mapToInt(Point::y).summaryStatistics();
        double middleX = points.isEmpty() ? grid.pixelsAcross() / 2.0 : (xs.getMin() + xs.getMax()) / 2.0;
        double middleY = points.isEmpty() ? grid.pixelsUp() / 2.0 : (ys.getMin() + ys.getMax()) / 2.0;
        editMenu(grid.screenX(middleX), grid.screenY(middleY), true);
        return true;
    }

    // A right click on the board with Edit in hand: the tube under it selected first, unless it is among those
    // selected, and the edit menu opened there.
    private void rightClicked(Grid grid, double x, double y) {
        Editor editor = gestures.editor();
        int under = Hits.selected(editor.design(), grid.pixelX(x), grid.pixelY(y), REACH / grid.scale());
        if (under != Editor.NONE && !editor.chosen().contains(under)) {
            edit(editor.focusing(under));
        }
        editMenu((int) x, (int) y, false);
    }

    // A setting picked from the menu: the design changed, and the menu shut before the next frame is drawn, as the
    // click that picked it is still being handled among the widgets.
    private void picked(Editor changed) {
        edit(changed);
        menuPicked = true;
    }

    // The menu shut, its options taken off the screen, the keyboard's focus back on its button where it was on one.
    private void shutMenu() {
        // List.of's lists refuse to look for null, which the focus is while nothing has it.
        boolean focused = getFocused() != null && menuOptions.contains(getFocused());
        menuOptions.forEach(this::removeWidget);
        if (focused) {
            setFocused(keyboardLast() ? menuButton : null);
        }
        menu = null;
        menuButton = null;
        menuOptions = List.of();
        menuOffers = List.of();
        menuPicked = false;
    }

    // Whether a click at a place goes to the widgets: not while the size picker is open, and only on the menu while
    // one is, a click off it shutting it.
    private boolean widgetsTake(double x, double y) {
        return picker == null && (menu == null || menu.contains(x, y));
    }

    // The open menu's options by their words, the one holding marked *, split by |, for the play tests.
    private String menuReport() {
        return menuOffers.stream().map(offer -> offer.words() + (offer.holds().getAsBoolean() ? "*" : "")
            + (offer.live() ? "" : "~")).collect(Collectors.joining("|"));
    }

    private void toggleBoard() {
        Backing now = gestures.editor().design().backing();
        edit(gestures.editor().backed(now == Backing.BOARD ? Backing.NONE : Backing.BOARD));
    }

    private void color(int rgb) {
        edit(gestures.editor().colored(rgb));
    }

    // Done: text typed on the board set, as a click elsewhere would, tubes floating pasted, as a click would, a tube
    // being drawn finished, as Enter would, and the design sent for the sign where it changed. Text typed that won't
    // set, or tubes that won't paste, make Done ask first, and a second Done soon after throws them away.
    private void done() {
        if (!gestures.placeTyping() && !doneAsk.closes(true, typed(), now())) {
            return;
        }
        gestures.dropTyping();
        if (!gestures.placeFloating() && !doneAsk.closes(true, typed(), now())) {
            return;
        }
        gestures.dropFloating();
        if (BillRow.waiting(billed())) {
            refuse(BillRow.waited());
            return;
        }
        Design design = gestures.editor().finished().design();
        saved = design.equals(opened) ? null : design;
        onClose();
    }

    // What is typed on the board and where, and the tubes floating to be pasted, for Done's asking: another Done asks
    // again once either changed.
    private Object typed() {
        return List.of(gestures.typedAt(), gestures.typing(), gestures.floating());
    }

    // What Escape would throw away, for its asking: the design and what is typed on the board.
    private Object discarding() {
        return List.of(gestures.editor().design(), typed());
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
        chromeIcons.release();
        iconsUploaded = false;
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

    // The design the picture shows: the editor's, with the text typed on the board where it stands, or the tube being
    // drawn in it, reaching where a click would lay its next point, unless a click there would lay none.
    private Design shownNow(@Nullable Point drawingTo) {
        Editor editor = gestures.editor();
        Optional<Point> typingAt = gestures.typingAt();
        if (typingAt.isPresent()) {
            return typingShown(editor, typingAt.get());
        }
        Optional<Floating> floating = gestures.floating();
        if (floating.isPresent()) {
            return floatLook(editor, floating.get()).shown();
        }
        return drawingTo != null && !drawRefused ? editor.shownReaching(drawingTo) : editor.shown();
    }

    // The design shown while text is typed on the board at a place, the text set in it where it sets.
    private Design typingShown(Editor editor, Point at) {
        return typingLook(editor, at).shown();
    }

    // How text typed on the board at a place shows: worked out again only for another editor or place.
    private TypingLook typingLook(Editor editor, Point at) {
        if (typingLook == null || editor != typingLook.editor() || !at.equals(typingLook.at())) {
            typingLook = new TypingLook(editor, at, editor.typingShown(at), editor.typingTubes(at));
        }
        return typingLook;
    }

    // How tubes floating to be pasted show: worked out again only for another editor or grid, or once they move.
    private FloatLook floatLook(Editor editor, Floating floating) {
        Grid grid = grid();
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
     * How text typed on the board shows, for an editor and the place its first line's top left stands: the design
     * with it set where it sets, and its tubes, drawn unlit where it doesn't.
     */
    private record TypingLook(Editor editor, Point at, Design shown, List<Tube> tubes) {
    }

    // Where a click would lay the next point of the tube being drawn: the point snapped under the mouse, finely with
    // Shift, while a tube is being drawn and nothing lies over the grid; null otherwise.
    @Nullable
    private Point drawingTo(Grid grid, double mouseX, double mouseY) {
        Editor editor = gestures.editor();
        boolean over = editor.tool() == Tool.DRAW && editor.isDrawing() && picker == null && menu == null
            && !shapesOpen && !library.isOpen() && grid.contains(mouseX, mouseY, REACH);
        return over ? Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), hasShift()) : null;
    }

    // Paints and uploads the picture again where the design shown changed, or the game's clock moved on to a tick a
    // tube in it looks otherwise at; only then.
    private void refresh(@Nullable Point drawingTo) {
        Design now = shownNow(drawingTo);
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
        if (menuPicked) {
            shutMenu();
        }
        Grid grid = grid();
        double[] mouse = exact(mouseX, mouseY);
        boolean onBoard = grid.contains(mouse[0], mouse[1], REACH) && picker == null && menu == null && !shapesOpen
            && !library.isOpen();
        if (onBoard) {
            gestures.pointed(grid.pixelX(mouse[0]), grid.pixelY(mouse[1]), hasShift());
        } else {
            gestures.pointerLeft();
        }
        clipSaid();
        Point letteringAt = letteringAt(grid, mouse[0], mouse[1]);
        Point drawingTo = drawingTo(grid, mouse[0], mouse[1]);
        Editor editor = gestures.editor();
        drawRefused = drawingTo != null && editor.refusesReaching(drawingTo);
        refresh(drawingTo);
        shelved();
        hideCovered();
        undoButton.active = editor.history().canUndo();
        redoButton.active = editor.history().canRedo();
        smaller.active = editor.line().height() > editor.line().style().smallest();
        larger.active = editor.line().height() < Lettering.HEIGHTS.get(Lettering.HEIGHTS.size() - 1);
        sizeButton.setMessage(sizeLabel());
        boardButton.setMessage(boardLabel());
        effectButton.setMessage(effectLabel());
        delayButton.setMessage(delayLabel());
        delayButton.active = editor.shows(Effects::takesDelay);
        speedButton.setMessage(speedLabel());
        speedButton.active = editor.shows(Effects::takesSpeed);
        fontButton.setMessage(fontLabel());
        switchingButton.setMessage(switchingLabel());
        drawChrome(graphics, grid);
        texture.draw(graphics, grid.left(), grid.top(), grid.width(), grid.height());
        drawLines(graphics, grid);
        drawPoints(graphics, grid, editor, mouse[0], mouse[1]);
        drawLettering(graphics, grid, editor, letteringAt);
        drawFloating(graphics, grid, editor);
        narrateTyping();
        drawLetters(graphics, editor);
        Swatch hovered = drawPalette(graphics, editor.color(), mouseX, mouseY);
        Optional<ShapePicker> shapes = shapesShown();
        Shape hoveredShape = shapes.flatMap(panel -> panel.shapeAt(mouseX, mouseY)).orElse(null);
        Optional<LibraryPicker> shelf = libraryShown();
        List<BillRow.Shown> billed = billed();
        int[] billSpan = billSpan();
        boolean asking = discard.asking(discarding(), now());
        boolean doneAsking = doneAsk.asking(typed(), now());
        Optional<Component> dropping = picker == null ? Optional.empty()
            : picker.sizeAt(mouseX, mouseY).flatMap(size -> drops(size, "size.drops", true));
        Optional<Component> said = noticeNow().or(() -> dropping).or(() -> tooLarge(mouseX, mouseY))
            .or(() -> shelf.flatMap(panel -> library.hint(panel, mouseX, mouseY)))
            .or(() -> bill.hint(billed, billSpan[0], billSpan[1], BILL_TOP, mouseX, mouseY)).or(this::aboutUnderMouse)
            .or(this::namedUnderMouse);
        Component hint = asking ? label("hint.discard") : doneAsking ? label(gestures.typedAt().isEmpty()
            && gestures.floating().isPresent() ? "hint.done.floating" : "hint.done.unplaced")
            : said.orElseGet(() -> shelf.isPresent() ? library.resting() : hint(editor, hoveredShape, hovered));
        boolean refusing = asking || doneAsking || noticeRefusing && noticeNow().isPresent() || noticeNow().isEmpty()
            && dropping.isPresent()
            || said.isEmpty() && hoveredShape == null && hovered == null && refused(editor).isPresent();
        hintSaid = hint.getString();
        List<FormattedCharSequence> lines = hintLines(hint);
        List<int[]> boxes = hintBoxes(lines);
        for (int i = 0; i < lines.size(); i++) {
            Paint.text(graphics, font, lines.get(i), boxes.get(i)[0], boxes.get(i)[1],
                refusing ? Chrome.REFUSED : Chrome.MUTED);
        }
        int[] titleSpan = titleSpan();
        if (!billed.isEmpty()) {
            bill.draw(graphics, font, billed, billSpan[0], billSpan[1], BILL_TOP);
        } else if (titleSpan[1] > titleSpan[0]) {
            Paint.text(graphics, font, title.getString(), titleSpan[0], BILL_TOP + 4, Chrome.ACCENT);
        }
        if (picker != null) {
            drawPicker(graphics, mouseX, mouseY);
        }
        shapes.ifPresent(panel -> drawShapes(graphics, panel, editor, hoveredShape));
        if (shelf.isPresent()) {
            Paint.fill(graphics, Chrome.popup(room()[0], room()[1], room()[2], room()[3]));
            library.draw(graphics, font, shelf.get(), mouseX, mouseY);
        }
        if (menu != null) {
            Box frame = menu.frame();
            Paint.fill(graphics, Chrome.popup(frame.x(), frame.y(), frame.right(), frame.bottom()));
            menuOptions.forEach(option -> Paint.fill(graphics, option.glow()));
        }
    }

    // The panel over the world, the trays the controls stand in, every control's glow under all the controls, the
    // inspector's groups' labels muted where it has room for them, and the stage, the canvas's bezel on it.
    private void drawChrome(GuiGraphics graphics, Grid grid) {
        graphics.fill(0, 0, width, height, Chrome.BACKDROP);
        layout.trays().forEach(tray -> Paint.fill(graphics, Chrome.tray(tray.x(), tray.y(), tray.right(),
            tray.bottom())));
        children().stream().filter(Glowing.class::isInstance).map(Glowing.class::cast)
            .forEach(glowing -> Paint.fill(graphics, glowing.glow()));
        List<Component> groups = List.of(label("group.tube"), label("group.text"));
        for (int i = 0; i < layout.groups().size(); i++) {
            Box group = layout.groups().get(i);
            Paint.text(graphics, font, groups.get(i).getString(), group.x(), group.y(), Chrome.MUTED);
        }
        int[] room = room();
        Paint.fill(graphics, Chrome.tray(room[0], room[1], room[2], room[3]));
        Paint.fill(graphics, Chrome.rings(grid.left() - 1, grid.top() - 1, grid.left() + grid.width() + 1,
            grid.top() + grid.height() + 1, Chrome.INK, Chrome.RULE, Chrome.INK));
    }

    // What the menu's option under the mouse does, or the one with the keyboard's focus while the keyboard was used
    // last.
    private Optional<Component> aboutUnderMouse() {
        boolean keyboard = keyboardLast();
        for (int i = 0; i < menuOptions.size(); i++) {
            NeonButton option = menuOptions.get(i);
            if (option.isHovered() || keyboard && option.isFocused()) {
                return Optional.of(menuOffers.get(i).about());
            }
        }
        return Optional.empty();
    }

    // The name of the icon button under the mouse, or with the keyboard's focus while the keyboard was used last: it
    // shows no words of its own.
    private Optional<Component> namedUnderMouse() {
        boolean keyboard = keyboardLast();
        return children().stream().filter(child -> child instanceof NeonButton button && button.visible
            && button.iconOnly() && (button.isHovered() || keyboard && button.isFocused()))
            .map(child -> ((NeonButton) child).getMessage()).findFirst();
    }

    // The hint under the grid: the shape or the swatch under the mouse named, why the text typed on the board won't
    // set where it stands, or else the tool's.
    private Component hint(Editor editor, @Nullable Shape shape, @Nullable Swatch swatch) {
        if (shape != null) {
            return label("shape." + shape.name());
        }
        if (swatch != null) {
            return label("color." + swatch.name());
        }
        return refused(editor).orElseGet(() -> gestures.floating().isPresent() ? label("hint.paste")
            : toolHint(editor));
    }

    // Why a click on the grid would do nothing, or a drag stopped, said: the tube being drawn not reaching where it
    // would lay a point, or a point or shape dragged no further, for glass pressing into a tube's; or the text typed on
    // the board not set where it stands, or waiting for the text tool; none where a click would do its work.
    private Optional<Component> refused(Editor editor) {
        Optional<Floating> floating = gestures.floating();
        if (floating.isPresent()) {
            Fit fit = floating.get().fit();
            return fit == Fit.SET ? Optional.empty() : Optional.of(pasteRefusal(fit));
        }
        return drawRefused || gestures.pressing() ? Optional.of(label("hint.draw.clashes"))
            : refusedAt(editor).map(fit -> refusal(fit, editor.line(), offGridOf(editor))).or(() -> waiting(editor));
    }

    // Text typed on the board waiting for the text tool while another is in hand, said: why it wasn't placed, or that
    // it would be now.
    private Optional<Component> waiting(Editor editor) {
        return gestures.isTyping() ? Optional.empty()
            : gestures.typedAt().map(at -> waitingHint(fitAt(editor, at)));
    }

    // Why the text typed on the board won't set where it stands, if it won't: none while nothing but spaces is typed.
    private Optional<Fit> refusedAt(Editor editor) {
        Fit fit = gestures.typingAt().map(at -> fitAt(editor, at)).orElse(Fit.SET);
        boolean refused = fit != Fit.SET && !(fit == Fit.EMPTY && gestures.typing().isBlank());
        return refused ? Optional.of(fit) : Optional.empty();
    }

    // Which way the text typed doesn't fit the grid: asked again only for another editor, as it lays the text out.
    private Editor.OffGrid offGridOf(Editor editor) {
        if (editor != offGridEditor) {
            offGrid = editor.letteringOffGrid();
            offGridEditor = editor;
        }
        return offGrid;
    }

    // Whether the text typed sets with its top left at a point, or why not: asked again only for another editor or
    // point, as finding where its glass would press takes a while on a full design and a frame asks more than once.
    private Fit fitAt(Editor editor, Point at) {
        if (editor != fitEditor || !at.equals(fitPoint)) {
            fit = editor.letteringFit(at);
            fitEditor = editor;
            fitPoint = at;
        }
        return fit;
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

    // Where a click would put a caret on the board: the point snapped under the mouse, finely with Shift, placed as the
    // text typed that doesn't set would be, moved there, or as a new line would be, while the text tool is in hand and
    // nothing lies over the grid; null otherwise. Worked out again only for another editor, point or text's place.
    @Nullable
    private Point letteringAt(Grid grid, double mouseX, double mouseY) {
        Editor editor = gestures.editor();
        boolean over = editor.tool() == Tool.TEXT && picker == null && !shapesOpen && !library.isOpen()
            && grid.contains(mouseX, mouseY, REACH);
        if (!over) {
            return null;
        }
        Point at = Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), hasShift());
        Optional<Point> typed = gestures.typedAt();
        if (editor != markEditor || !at.equals(markFrom) || !typed.equals(markTyped)) {
            mark = refusedAt(editor).isPresent() ? editor.letteringPlace(at, gestures.typing().row())
                : editor.writing("").letteringPlace(at);
            markEditor = editor;
            markFrom = at;
            markTyped = typed;
        }
        return mark;
    }

    // Where a click would put a caret on the board, marked; and the text typed there, the box its key points reach
    // outlined, in spark where it sets and dashed where it doesn't, kept within the grid's room, off the columns beside
    // it, the text itself drawn unlit where it doesn't set, with its caret in the next tube's color, steady while
    // typing and blinking after. Text waiting for the text tool while another is in hand is drawn unlit, without one.
    private void drawLettering(GuiGraphics graphics, Grid grid, Editor editor, @Nullable Point hovered) {
        Optional<Point> typedAt = gestures.typedAt();
        letteringSaid = typedAt.map(at -> at.x() + "," + at.y() + ","
            + fitAt(editor, at).name().toLowerCase(Locale.ROOT))
            .orElse(hovered == null ? "" : hovered.x() + "," + hovered.y() + ",caret");
        if (hovered != null) {
            marker(graphics, grid.screenX(hovered.x()), grid.screenY(hovered.y()), true);
        }
        if (typedAt.isEmpty()) {
            return;
        }
        Point at = typedAt.get();
        boolean typing = gestures.isTyping();
        boolean sets = typing && fitAt(editor, at) == Fit.SET;
        int pad = grid.scale() + 1;
        editor.letteringBox(at).ifPresent(box -> outlineWithin(graphics, room(), new int[] {grid.screenX(box.left())
            - pad, grid.screenY(box.top()) - pad, grid.screenX(box.right()) + pad, grid.screenY(box.bottom()) + pad},
            sets));
        if (!sets) {
            int[] room = room();
            Paint.fill(graphics, HollowTubes.of(grid, typingLook(editor, at).tubes()).stream()
                .filter(fill -> fill.x0() >= room[0] && fill.y0() >= room[1] && fill.x1() <= room[2]
                    && fill.y1() <= room[3])
                .toList());
        }
        if (typing && (now() - typingChangedAt < CARET_STEADY || now() / CARET_BLINK % 2 == 0)) {
            drawCaret(graphics, grid, editor, at);
        }
    }

    // The caret of text typed on the board, its first line's top left at a place: a line the letters' height, where
    // Lettering puts it after the glyph before it ({@link Lettering#caret}), in the next tube's color.
    private void drawCaret(GuiGraphics graphics, Grid grid, Editor editor, Point at) {
        Typing typing = gestures.typing();
        Lettering.Style style = editor.line().style();
        int height = editor.line().height();
        int top = at.y() - typing.row() * Lettering.leading(style, height);
        double caret = Lettering.caret(style, typing.lines().get(typing.row()), typing.column(), height);
        int x = grid.screenX(at.x() + caret);
        Paint.fill(graphics, List.of(new Chrome.Fill(x, grid.screenY(top), x + 1, grid.screenY(top - height),
            0xFF000000 | editor.color())));
    }

    // Tubes floating to be pasted: the box their points reach outlined, in spark where they paste and dashed where they
    // don't, kept within the grid's room, the tubes drawn unlit where they don't, as typed text is.
    private void drawFloating(GuiGraphics graphics, Grid grid, Editor editor) {
        Optional<Floating> floating = gestures.floating();
        if (floating.isEmpty()) {
            return;
        }
        FloatLook look = floatLook(editor, floating.get());
        boolean lands = floating.get().fit() == Fit.SET;
        int pad = grid.scale() + 1;
        int[] reach = look.reach();
        outlineWithin(graphics, room(), new int[] {grid.screenX(reach[0]) - pad, grid.screenY(reach[3]) - pad,
            grid.screenX(reach[2]) + pad, grid.screenY(reach[1]) + pad}, lands);
        Paint.fill(graphics, look.unlit());
    }

    // What a clipboard key or a float last came to, said once: under the grid a while, in the refusing color where
    // nothing could be done, and by the narrator. Tubes starting to float are only narrated, as the hint tells them.
    private void clipSaid() {
        Optional<Clipping> clipped = gestures.clipped();
        if (clipped.isEmpty()) {
            return;
        }
        Clip clip = clipped.get().clip();
        Component said = clipWords(clipped.get());
        if (clip == Clip.NOT_WRITTEN || clip == Clip.NO_CLIP || clip == Clip.NO_ROOM) {
            refuse(said);
        } else if (clip != Clip.FLOATING) {
            tell(said);
        }
        say(said);
    }

    // The words for what a clipboard key or a float came to, counting its tubes.
    private static Component clipWords(Clipping clipping) {
        String counted = clipping.tubes() == 1 ? ".one" : ".many";
        return switch (clipping.clip()) {
            case COPIED, CUT, FLOATING, PASTED -> Component.translatable(KEY + "clip."
                + clipping.clip().name().toLowerCase(Locale.ROOT) + counted, clipping.tubes());
            case NOT_WRITTEN -> label("clip.not_written");
            case NO_CLIP -> label("clip.none");
            case NO_ROOM -> pasteRefusal(clipping.why());
            case NOT_PASTED -> label("clip.not_pasted");
        };
    }

    // Why tubes don't paste, or don't float at all: pressing into a tube there, larger than the grid, past the limits,
    // or none on the clipboard.
    private static Component pasteRefusal(Fit fit) {
        return switch (fit) {
            case CLASHES -> label("hint.paste.clashes");
            case OFF_GRID -> label("clip.too_large");
            case PAST_LIMITS -> Component.translatable(KEY + "clip.past_limits", Limits.MAX_TUBES, Limits.MAX_POINTS);
            case EMPTY, SET -> label("clip.none");
        };
    }

    // The line typed on the board read out once typing pauses, with how far into it the caret stands, as the game's
    // fields are read.
    private void narrateTyping() {
        if (typingNarrated || now() - typingChangedAt < NARRATION_PAUSE) {
            return;
        }
        typingNarrated = true;
        if (gestures.isTyping()) {
            Typing typing = gestures.typing();
            String line = typing.lines().get(typing.row());
            say(Component.translatable(KEY + "typing.narration", line, typing.column(), line.length()));
        }
    }

    // The text typed on the board or its caret changed: the caret shows steady a while, and the narrator reads anew.
    private void typingChanged() {
        typingChangedAt = now();
        typingNarrated = false;
    }

    // Where a click lays a point or sets a line, centered on a place: a spark ring in ink, or a dashed one where it is
    // refused.
    private static void marker(GuiGraphics graphics, int x, int y, boolean taken) {
        Paint.fill(graphics, taken ? Chrome.rings(x - 3, y - 3, x + 3, y + 3, Chrome.SPARK, Chrome.INK)
            : Chrome.refusedMark(x - 4, y - 4, x + 4, y + 4));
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
        Paint.text(graphics, font, letters.getString(), middle - font.width(letters) / 2,
            Chrome.textTop(smaller.getY(), smaller.getHeight(), font.lineHeight), Chrome.TEXT);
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

    // The blocks' edges, and every snapping line, over the picture: each a unit wide on the grid, the right and foot
    // edges' a unit in, as the left and top edges' are, so the bezel frames them alike on every side.
    private void drawLines(GuiGraphics graphics, Grid grid) {
        int bottom = grid.top() + grid.height();
        int right = grid.left() + grid.width();
        for (int x = 0; x <= grid.pixelsAcross(); x += Editor.SNAP) {
            int at = Math.min(grid.screenX(x), right - 1);
            graphics.fill(at, grid.top(), at + 1, bottom, line(x));
        }
        for (int y = 0; y <= grid.pixelsUp(); y += Editor.SNAP) {
            int at = Math.min(grid.screenY(y), bottom - 1);
            graphics.fill(grid.left(), at, right, at + 1, line(y));
        }
    }

    // The line at a pixel's edge: a block's, or a snapping line.
    private static int line(int pixel) {
        return pixel % Limits.PIXELS == 0 ? Chrome.BLOCK_LINE : Chrome.SNAP_LINE;
    }

    // The selected tube marked while editing, and muted, the points of the tube a click would select under the mouse;
    // the drawn tube's while drawing and, there, where a click would lay one: where it would lay none, as the tube
    // would press into one, a dashed line reaching there in place of the tube, under the points laid.
    private void drawPoints(GuiGraphics graphics, Grid grid, Editor editor, double mouseX, double mouseY) {
        hoveredTube = editTubeAt(grid, editor, mouseX, mouseY);
        if (hoveredTube != Editor.NONE && hoveredTube != editor.selected()) {
            drawPoints(graphics, grid, editor.design().tubes().get(hoveredTube).points(), Chrome.MUTED);
        }
        marked = drawSelection(graphics, grid, editor, mouseX, mouseY);
        if (editor.tool() != Tool.DRAW) {
            return;
        }
        boolean over = grid.contains(mouseX, mouseY, REACH);
        Point next = Editor.snapped(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), hasShift());
        Point last = editor.drawing().isEmpty() ? next : editor.drawing().get(editor.drawing().size() - 1);
        Paint.fill(graphics, !over || !drawRefused ? List.of() : Chrome.dashedLine(grid.screenX(last.x()),
            grid.screenY(last.y()), grid.screenX(next.x()), grid.screenY(next.y()), Chrome.REFUSED));
        drawPoints(graphics, grid, editor.drawing(), Chrome.LIGHT);
        if (over) {
            marker(graphics, grid.screenX(next.x()), grid.screenY(next.y()), !drawRefused);
        }
    }

    // The tubes selected in Edit marked, and a box being dragged round tubes drawn. The others selected with the one
    // selected show brackets. The one selected: while a point of it is dragged, by that point's handle alone, the rest
    // of the tube showing as it is shaped; while it is carried whole, by brackets that move with it; by its handles
    // while the mouse is on the stage with nothing over it, so they are there to grab; elsewhere, as at the inspector,
    // by brackets that leave the whole tube showing. How it is marked: dragged, carried, handles, brackets, or empty
    // for none.
    private String drawSelection(GuiGraphics graphics, Grid grid, Editor editor, double mouseX, double mouseY) {
        if (editor.tool() != Tool.EDIT) {
            return "";
        }
        gestures.boxingTubes().ifPresent(box -> drawBoxing(graphics, grid, box));
        if (editor.selected() == Editor.NONE) {
            return "";
        }
        for (int other : editor.also()) {
            Paint.fill(graphics, brackets(grid, editor.design().tubes().get(other)));
        }
        Optional<Point> dragged = gestures.draggedPoint()
            .map(hit -> editor.design().tubes().get(hit.tube()).points().get(hit.point()));
        if (dragged.isPresent()) {
            drawPoints(graphics, grid, List.of(dragged.get()), Chrome.SPARK);
            return "dragged";
        }
        Tube tube = editor.design().tubes().get(editor.selected());
        if (gestures.isCarrying()) {
            Paint.fill(graphics, brackets(grid, tube));
            return "carried";
        }
        if (nothingOverStage() && inside(room(), mouseX, mouseY)) {
            drawPoints(graphics, grid, tube.points(), Chrome.SPARK);
            return "handles";
        }
        Paint.fill(graphics, brackets(grid, tube));
        return "brackets";
    }

    // The box being dragged round tubes, from the corner pressed to the mouse: a ring in the accent over a faint wash.
    private static void drawBoxing(GuiGraphics graphics, Grid grid, double[] box) {
        int x0 = grid.screenX(Math.min(box[0], box[2]));
        int x1 = grid.screenX(Math.max(box[0], box[2]));
        int y0 = grid.screenY(Math.max(box[1], box[3]));
        int y1 = grid.screenY(Math.min(box[1], box[3]));
        graphics.fill(x0, y0, x1, y1, Chrome.BLOCK_LINE);
        Paint.fill(graphics, Chrome.ring(x0, y0, x1, y1, Chrome.ACCENT, false));
    }

    // Brackets round a tube's box and its reach beyond its points, on the screen, held as far inside the grid as they
    // stand outside their box, so a tube along the grid's edge keeps its brackets on the canvas.
    private static List<Chrome.Fill> brackets(Grid grid, Tube tube) {
        int reach = tube.thickness().reach();
        int out = Chrome.BRACKET_OUT;
        IntSummaryStatistics across = tube.points().stream().mapToInt(Point::x).summaryStatistics();
        IntSummaryStatistics down = tube.points().stream().mapToInt(Point::y).summaryStatistics();
        return Chrome.brackets(grid.heldAcross(grid.screenX(across.getMin() - reach), out),
            grid.heldDown(grid.screenY(down.getMin() - reach), out),
            grid.heldAcross(grid.screenX(across.getMax() + reach), out),
            grid.heldDown(grid.screenY(down.getMax() + reach), out));
    }

    // Over a cell of the size picker too large for a sign, the most blocks a sign may have; nothing elsewhere.
    private Optional<Component> tooLarge(double x, double y) {
        return picker != null && picker.contains(x, y) && picker.sizeAt(x, y).isEmpty()
            ? Optional.of(Component.translatable(KEY + "size.at_most", Limits.MAX_AREA)) : Optional.empty();
    }

    // Whether no picker, menu or panel lies over the stage.
    private boolean nothingOverStage() {
        return picker == null && menu == null && !shapesOpen && !library.isOpen();
    }

    // The tube a click would select with Edit in hand, under the mouse while nothing lies over the grid and nothing
    // is dragged; none else.
    private int editTubeAt(Grid grid, Editor editor, double mouseX, double mouseY) {
        boolean over = editor.tool() == Tool.EDIT && nothingOverStage() && !gestures.isDragging()
            && grid.contains(mouseX, mouseY, REACH);
        return over ? Hits.selected(editor.design(), grid.pixelX(mouseX), grid.pixelY(mouseY), REACH / grid.scale())
            : Editor.NONE;
    }

    // Points as handles of a color, a corner's a solid square, a smooth point's a rounded window onto the tube.
    private static void drawPoints(GuiGraphics graphics, Grid grid, List<Point> points, int argb) {
        for (Point point : points) {
            Paint.fill(graphics, Chrome.handle(grid.screenX(point.x()), grid.screenY(point.y()), argb, point.sharp()));
        }
    }

    // The palette's swatches in ink, the color chosen ringed in ink, spark and ink, the one under the mouse muted
    // round; the swatch under the mouse, if any.
    private Swatch drawPalette(GuiGraphics graphics, int color, int mouseX, int mouseY) {
        Swatch hovered = null;
        for (int i = 0; i < Palette.SWATCHES.size(); i++) {
            Swatch swatch = Palette.SWATCHES.get(i);
            int[] box = swatchBox(i);
            boolean over = inside(box, mouseX, mouseY);
            Paint.fill(graphics, swatch(box, swatch.rgb(), swatch.rgb() == color, over));
            hovered = over ? swatch : hovered;
        }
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
        return corners(layout.swatchBox(index));
    }

    private static boolean inside(int[] box, double x, double y) {
        return x >= box[0] && x < box[2] && y >= box[1] && y < box[3];
    }

    // The size picker's frame, round its cells and the size it names under them, as x0, y0, x1, y1: its left and top
    // borders on the lines of the trays it opens over, the rail's left and the top tray's foot, as a menu's frame
    // shares the stage's.
    private int[] pickerFrame() {
        return new int[] {picker.left() - PICKER_INSET, picker.top() - PICKER_INSET, picker.left() + picker.width()
            + PICKER_INSET, picker.top() + picker.height() + 14};
    }

    // The widgets the size picker or a menu lies over hidden while it is open, as a menu hides what it is over: the
    // screen draws its widgets after the popup, which would otherwise show through it. Clicks reach none of them
    // meanwhile. Only those it hid are shown again: a widget hidden for any other reason stays hidden.
    private void hideCovered() {
        int[] frame = picker != null ? pickerFrame() : menu != null ? corners(menu.frame()) : null;
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget && !menuOptions.contains(widget)) {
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

    // The size picker over the grid, a popup: the design's current size lit, its cells in the pool on ink and one
    // light rim round them; the size under the mouse, which a click would pick, in the hovered button's tones with a
    // muted outline, as a hovered card, a mark of what a click does taking no light; the current size over it where
    // both cover a cell; the rest a raised face lit along its top, those too large only outlined, so they read apart
    // by their shape. Under the cells, the size under the mouse, or else the current one, in blocks.
    private void drawPicker(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<SizePicker.Size> hovered = picker.sizeAt(mouseX, mouseY);
        Design design = gestures.editor().design();
        SizePicker.Size current = new SizePicker.Size(design.width(), design.height());
        int[] frame = pickerFrame();
        Paint.fill(graphics, Chrome.popup(frame[0], frame[1], frame[2], frame[3]));
        hovered.ifPresent(size -> Paint.fill(graphics, Chrome.ring(picker.left(), picker.top(), pickerRight(size),
            pickerBottom(size), Chrome.MUTED, false)));
        graphics.fill(picker.left(), picker.top(), pickerRight(current), pickerBottom(current), Chrome.INK);
        Paint.fill(graphics, Chrome.ring(picker.left(), picker.top(), pickerRight(current), pickerBottom(current),
            Chrome.LIGHT, false));
        for (int row = 0; row < Limits.MAX_HEIGHT; row++) {
            for (int col = 0; col < Limits.MAX_WIDTH; col++) {
                int x = picker.left() + col * PICKER_CELL;
                int y = picker.top() + row * PICKER_CELL;
                Paint.fill(graphics, sizeCell(x + 1, y + 1, x + PICKER_CELL - 1, y + PICKER_CELL - 1,
                    SizePicker.look(col, row, current, hovered)));
            }
        }
        SizePicker.Size named = hovered.orElse(current);
        Paint.text(graphics, font, Component.translatable(KEY + "size.blocks", named.width(), named.height())
            .getString(), picker.left() + 1, picker.top() + picker.height() + 3, Chrome.TEXT);
    }

    // The right and bottom edges of the size picker's cells up to a size, on the screen.
    private int pickerRight(SizePicker.Size size) {
        return picker.left() + size.width() * PICKER_CELL;
    }

    private int pickerBottom(SizePicker.Size size) {
        return picker.top() + size.height() * PICKER_CELL;
    }

    // A size picker's cell, from its top left up to its bottom right, as it looks: the current size's in the pool, the
    // hovered size's in the hovered button's tones, an open one raised, one too large an outline in the rule's color.
    private static List<Chrome.Fill> sizeCell(int x0, int y0, int x1, int y1, SizePicker.Look look) {
        return switch (look) {
            case CURRENT -> List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.POOL));
            case HOVERED -> List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.HOVER),
                new Chrome.Fill(x0, y0, x1, y0 + 1, Chrome.RULE_LIT));
            case OPEN -> List.of(new Chrome.Fill(x0, y0, x1, y1, Chrome.RAISED),
                new Chrome.Fill(x0, y0, x1, y0 + 1, Chrome.RULE));
            case TOO_LARGE -> Chrome.ring(x0, y0, x1, y1, Chrome.RULE, false);
        };
    }

    // A mouse button let go: the left one ends a drag or places a shape clicked; the others, which start none, leave
    // the left one's under way.
    private void mouseLetGo(int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            gestures.release();
        }
    }

    // A press the buttons and fields did not take: the size picker's while it is open, closing it; a swatch's,
    // leaving the shapes panel open to show the shapes in the color; the shapes panel's while it is open, closing it;
    // or the grid's, with Shift, and the shortcut modifier, held or not.
    private boolean pressed(double x, double y, int pressedButton, boolean shift, boolean pressedShortcut,
        boolean control) {
        // On a Mac a Ctrl+click is a right click, and Cmd the shortcut modifier.
        boolean macRight = MAC && control && pressedButton == InputConstants.MOUSE_BUTTON_LEFT;
        int button = macRight ? InputConstants.MOUSE_BUTTON_RIGHT : pressedButton;
        boolean shortcut = pressedShortcut && !macRight;
        notice = null;
        library.dropAsk();
        if (menu != null) {
            shutMenu();
            return true;
        }
        if (picker != null) {
            picker.sizeAt(x, y).ifPresent(this::sized);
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
        boolean menuClick = button == InputConstants.MOUSE_BUTTON_RIGHT && gestures.editor().tool() == Tool.EDIT
            && gestures.floating().isEmpty() && !gestures.isDragging();
        if (menuClick) {
            rightClicked(grid, x, y);
            return true;
        }
        Optional<Point> typed = gestures.typedAt();
        gestures.press(grid.pixelX(x), grid.pixelY(y), button == InputConstants.MOUSE_BUTTON_LEFT ? Gestures.Button.LEFT
            : Gestures.Button.RIGHT, shift, shortcut, REACH / grid.scale(), System.nanoTime() / 1_000_000);
        if (gestures.isTyping() && !gestures.typing().isBlank() && !gestures.typedAt().equals(typed)) {
            typingChanged(); // text that doesn't set, moved by the click: its caret steady, and read anew
        }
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
     * A key, unless the line's field or the name's has the keyboard, by its code, the letter the keyboard's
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
        if (nameBox.isFocused()) {
            return escape && leftField();
        }
        if (escape && (picker != null || shapesOpen || library.isOpen() || menu != null)) {
            picker = null;
            panelsShut();
            return true;
        }
        if (gestures.isTyping()) {
            return typingKeyed(key, typed, shortcut, shift);
        }
        Optional<Key> gesture = Gestures.keyOf(named(key), typed, shortcut, shift);
        if (menu != null && MENU_KEYS.contains(named(key))) {
            return menuKeyed(named(key), shift);
        }
        if (menu != null && gesture.isPresent()) {
            shutMenu(); // a key's gesture leaves no menu open greyed as it was before
        }
        if (gesture.isPresent() && gestures.floating().isPresent()) {
            return keyGesture(gesture.get(), shift);
        }
        boolean menuKey = named(key).equals("menu") || named(key).equals("f10") && shift;
        if (menuKey && gestures.floating().isEmpty() && !gestures.isDragging()) {
            return editMenuKeyed();
        }
        if (escape && gestures.isDragging()) {
            return keyGesture(Key.ESCAPE);
        }
        if (escape && !gestures.editor().isDrawing()) {
            // Nothing is thrown away while Done waits on the bill: closing keeps the drawing, so Escape asks nothing.
            // Text typed on the board waiting for the text tool would be, so Escape asks for it too.
            boolean changed = !gestures.editor().design().equals(opened) || gestures.typedAt().isPresent();
            return !discard.closes(changed && !waitingOnBill(), discarding(), now());
        }
        if (named(key).equals("enter") && buttonInFocus()) {
            return false;
        }
        return gesture.isPresent() && keyGesture(gesture.get(), shift);
    }

    // A key while text is typed on the board: a typing key edits it or moves its caret, and Escape sets it and undo
    // throws it away, as Gestures has them. Every other key but Tab is taken too, doing nothing, so a button in focus
    // takes no Space or Enter; a key doing nothing, as Shift alone, leaves the caret's blink and the narrator be.
    private boolean typingKeyed(int key, @Nullable String typed, boolean shortcut, boolean shift) {
        Optional<TypingKey> typing = shortcut ? Optional.empty() : Gestures.typingKeyOf(named(key));
        Optional<Key> gesture = Gestures.keyOf(named(key), typed, shortcut, shift);
        if (gesture.equals(Optional.of(Key.PASTE))) {
            typedFromClipboard();
            return true;
        }
        boolean took = typing.isPresent() ? gestures.typingKey(typing.get())
            : gesture.isPresent() && gestures.key(gesture.get(), shift);
        if (took) {
            typingChanged();
        }
        return key != InputConstants.KEY_TAB;
    }

    // Ctrl+V while text is typed on the board: as much of the clipboard's first line as the line has room for typed
    // at the caret, the hint saying where some of it, or the lines after it, were left out; tubes copied type nothing,
    // the hint saying to paste them with Edit.
    private void typedFromClipboard() {
        String text = clipboard.text();
        if (DesignClips.unclip(text).isPresent()) {
            refuse(label("clip.typing"));
            return;
        }
        String[] lines = text.split("\\R", -1);
        Typing before = gestures.typing();
        int left = gestures.typePasted(lines[0]);
        if (!gestures.typing().equals(before)) {
            typingChanged();
        }
        if (left > 0) {
            tell(Component.translatable(KEY + "clip.line_full", Typing.LINE_LENGTH));
        } else if (Arrays.stream(lines).skip(1).anyMatch(line -> !line.isBlank())) {
            tell(label("clip.first_line"));
        }
    }

    // Characters typed: on the board while text is typed there, unless the name's field has the keyboard.
    private boolean typedOnBoard(String characters) {
        if (nameBox.isFocused() || !gestures.type(characters)) {
            return false;
        }
        typingChanged();
        return true;
    }

    // Whether a shown, active button has the keyboard's focus while the keyboard was used last, as after Tab: Enter
    // presses it, as the game's buttons take Enter, rather than finishing a tube. A click leaves a button the focus
    // too, with no ring, and Enter then finishes the tube still.
    private boolean buttonInFocus() {
        return keyboardLast() && getFocused() instanceof NeonButton button && button.visible && button.active;
    }

    // Whether the keyboard was used last, as Tab moves the focus, rather than the mouse.
    private boolean keyboardLast() {
        return minecraft != null && minecraft.getLastInputType().isKeyboard();
    }

    // A key's gesture, by a key or a button: whether the designer took it. Undo and Redo move the design off the one
    // last saved or opened, so a Save under its name asks again; not while text is typed on the board, which undo
    // throws away, nor while tubes float, which they only drop.
    private boolean keyGesture(Key gesture) {
        return keyGesture(gesture, false);
    }

    // As above, with Shift held or not, which makes an arrow's step a pixel.
    private boolean keyGesture(Key gesture, boolean shift) {
        if ((gesture == Key.UNDO || gesture == Key.REDO) && !gestures.isTyping() && gestures.floating().isEmpty()) {
            library.disowned();
        }
        return gestures.key(gesture, shift);
    }

    // A key let go: Enter, once let go, saves again from the name field.
    private void released(int key) {
        if (named(key).equals("enter")) {
            enterHeld = false;
        }
    }

    // Escape in the name's field: the keyboard back from it. Taken, so the designer stays open.
    private boolean leftField() {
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
            case InputConstants.KEY_A -> "a";
            case InputConstants.KEY_C -> "c";
            case InputConstants.KEY_X -> "x";
            case InputConstants.KEY_V -> "v";
            case InputConstants.KEY_D -> "d";
            case InputConstants.KEY_F10 -> "f10";
            case KEY_MENU -> "menu";
            case InputConstants.KEY_LEFT -> "left";
            case InputConstants.KEY_RIGHT -> "right";
            case InputConstants.KEY_UP -> "up";
            case InputConstants.KEY_HOME -> "home";
            case InputConstants.KEY_END -> "end";
            case InputConstants.KEY_DOWN -> "down";
            case InputConstants.KEY_TAB -> "tab";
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
        if (widgetsTake(event.x(), event.y()) && super.mouseClicked(event, doubleClick)) {
            return true;
        }
        return pressed(event.x(), event.y(), event.button(), event.hasShiftDown(), event.hasControlDownWithQuirk(),
            event.hasControlDown());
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
        mouseLetGo(event.button());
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

    @Override
    public boolean charTyped(CharacterEvent event) {
        return typedOnBoard(event.codepointAsString()) || super.charTyped(event);
    }

    private void say(Component said) {
        if (minecraft != null) {
            minecraft.getNarrator().saySystemNow(said);
        }
    }
    *///?} else {
    private boolean hasShift() {
        return hasShiftDown();
    }

    // Whether Ctrl itself is held, as a Mac's Ctrl+click is a right click, where the game's Ctrl means Cmd.
    private boolean controlHeld() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
            || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (widgetsTake(mouseX, mouseY) && super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return pressed(mouseX, mouseY, button, hasShiftDown(), hasControlDown(), controlHeld());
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
        mouseLetGo(button);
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

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return typedOnBoard(String.valueOf(codePoint)) || super.charTyped(codePoint, modifiers);
    }

    private void say(Component said) {
        if (minecraft != null) {
            minecraft.getNarrator().sayNow(said);
        }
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
