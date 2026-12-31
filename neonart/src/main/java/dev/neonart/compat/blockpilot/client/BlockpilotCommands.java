package dev.neonart.compat.blockpilot.client;

import com.mojang.blaze3d.platform.Window;
import dev.blockpilot.api.Action;
import dev.blockpilot.api.ArgType;
import dev.blockpilot.api.BlockpilotApi;
import dev.blockpilot.api.CommandSpec;
import dev.blockpilot.api.Fields;
import dev.blockpilot.api.Position;
import dev.blockpilot.api.Result;
import dev.neonart.NeonArt;
import dev.neonart.client.ClientPlatform;
import dev.neonart.design.DesignClips;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Tube;
import dev.neonart.designer.client.DesignerReport;
import dev.neonart.designer.client.DesignerScreen;
import dev.neonart.designer.rules.Palette;
import dev.neonart.designer.rules.ShapePicker;
import dev.neonart.designer.rules.TimingWords;
import dev.neonart.effects.SignBuzz;
import dev.neonart.effects.rules.Animation;
import dev.neonart.effects.rules.Effects;
import dev.neonart.lettering.rules.Lettering;
import dev.neonart.light.SignLights;
import dev.neonart.light.client.SignHalos;
import dev.neonart.light.rules.SignDetail;
import dev.neonart.shapes.rules.Frames;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignDesigns;
import dev.neonart.sign.Signs;
import dev.neonart.sign.client.PixelPack;
import dev.neonart.sign.client.SignDrawing;
import dev.neonart.sign.client.SignMeshes;
import dev.neonart.sign.client.SignPreview;
import dev.neonart.templates.rules.Templates;
import dev.neonart.tube.rules.TubePath;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Neon Art's commands for Blockpilot, which plays the development client in the play tests: what the eye cannot tell
 * from a frame. {@code neonart:halos} says what the last frame wrote of the signs' halos over a light renderer's light,
 * so a play test can tell a halo fading with its light from one stuck whole. {@code neonart:designer} says where the
 * open designer's grid and palette lie and what its editor holds, so a play test can click a design's pixels, {@code
 * neonart:shape} where a shape's cell lies in the open shapes panel, so it can pick one, and {@code neonart:held} what
 * design the sign in hand carries, as the server saved it, and {@code neonart:placed} the design a hung sign holds, as
 * the server sent it, {@code neonart:template} a template's design and {@code neonart:lettered} a line set on the
 * smallest sign it fits, so a play test can hang either without the designer,
 * and {@code neonart:preview} where the sign in hand would go; {@code neonart:lights} lays a hung
 * sign's light another way, for the light renderer's billboard question ({@link LightTrials}), and {@code
 * neonart:language} switches the game's language, for a play of the words in German, {@code neonart:window} sizes the
 * game's window, for a play of the smallest screen a GUI scale gives, and {@code neonart:pixels} picks the resource
 * pack that draws signs in pixels. Run on the client thread, as the halos are written and the screen drawn. Entered by
 * {@link dev.neonart.compat.Compat}'s client table where Blockpilot is loaded.
 */
public final class BlockpilotCommands implements Consumer<ClientPlatform> {
    // The pixels action's argument and its words.
    private static final String SWITCH = "switch";
    private static final String ON = "on";
    private static final String OFF = "off";
    // The placed query's argument: a block of a hung sign.
    private static final String AT = "at";
    // The lights action's argument: a layout's name, or the sign's own.
    private static final String LAYOUT = "layout";
    // The lettered query's arguments: a height in pixels and a line of text; and the window action's, its size.
    private static final String HEIGHT = "height";
    private static final String WIDTH = "width";
    private static final String STRETCHES = "stretches";
    private static final String TEXT = "text";
    // The color the lettered query sets a line in: white, for a play test to color as it likes.
    private static final int WHITE = 0xFFFFFF;
    // The shape, template and frame queries' argument: a name.
    private static final String NAME = "name";
    // The frame query's arguments: a sign's size in blocks.
    private static final String ACROSS = "across";
    private static final String UP = "up";
    // The language action's argument, and the languages Neon Art speaks.
    private static final String CODE = "code";
    private static final List<String> LANGUAGES = List.of("en_us", "de_de");
    // The smallest window the window action sets, in the screen's points: the smallest screen the game lays out.
    private static final int LEAST_WIDTH = 320;
    private static final int LEAST_HEIGHT = 240;
    // How far ahead the glow query looks for a sign's next buzz, in ticks: four minutes.
    private static final int BUZZ_AHEAD = 4 * 60 * 20;

    @Override
    public void accept(ClientPlatform platform) {
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("halos", (context, args) -> halos())
            .help("what the last frame wrote of the signs' halos over a light renderer's light")
            .field("drawn", "signs drawn with their glow left out of the frame's pass, for their halo over the light")
            .field("whole", "the quads those halos take: one for each picture of their glow, on each side")
            .field("written", "the quads written, not of a tube dark then")
            .field("kept", "those of them at the strength a halo keeps once its lights show whole (KEEP)")
            .field("stepped", "those of them on a step's tile, of chasing or writing tubes")
            .field("crowded", "signs whose halos found no room, drawing their glow in the pass")
            .field("writingNanos", "the nanoseconds spent writing halos since the client started"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("meshes", (context, args) -> meshes())
            .help("what the signs' meshes have cost the frames so far")
            .field("quads", "the board and tube quads drawn in the frames' passes since the client started")
            .field("held", "the signs' meshes held now")
            .field("bytes", "the bytes those meshes take")
            .field("coarse", "how many of them are built coarser, for the cap on the meshes' bytes or far off")
            .field("plain", "how many of them are built plain, as their signs show small far off")
            .field("flat", "how many of them are built flat, the plainest, as their signs show smaller still")
            .field("landed", "how many of them have the mesh last asked for built, the rest still building one")
            .field("builds", "the meshes the client has started building since it started")
            .field("plainFrom", "how many blocks off a sign turns plain coming from nearer, by the field of view and "
                + "window a sign was last drawn with in perspective; 0 before")
            .field("flatFrom", "how many blocks off a sign turns flat coming from nearer, as plainFrom")
            .field("glass", "the bytes of their glass placed for its depth under halos drawn over a light renderer's"
                + " light, left out of the cap")
            .field("pixels", "whether signs are drawn in the game's own pixels, as a resource pack asks"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("designer", (context, args) -> designer())
            .help("where the open designer's grid and palette lie, GUI-scaled, and what its editor holds")
            .field("open", "whether the designer is open")
            .field("textures", "the designer's textures made and not yet let go: none once it has closed")
            .field("screen", "the screen's size, width,height")
            .field("grid", "the grid's top left corner, x,y")
            .field("scale", "the units a pixel of the design takes")
            .field("pixels", "the design's size in pixels, across,up; pixels count up from its bottom left")
            .field("palette", "the first swatch's top left, x,y, the next a step on, four to a row")
            .field("step", "the step from one swatch to the next")
            .field("tool", "draw, edit, shape or text")
            .field("tubes", "the design's tubes")
            .field("points", "the design's points")
            .field("drawing", "the points of the tube being drawn")
            .field("selected", "the tube selected, -1 for none")
            .field("shape", "the selected tube's points, x,y each, ~ after a smooth one")
            .field("color", "the color of the next tube, as hex")
            .field("thickness", "thin, regular or bold, of the next tube")
            .field("backing", "none, board or acrylic")
            .field("switching", "how the design answers redstone: always_on, on_while_powered or off_while_powered")
            .field("frame", "the frame round the whole sign the design has, by its style, as wavy, or none")
            .field("hours", "the hours of the day the design is lit, from-to on a 24-hour clock, 0-0 all day")
            .field("dial", "while the day's dial is open, the hours it shows, from-to, after a colon the end a drag "
                + "holds (from or to), slid for the arc slid whole, pressed for a press not yet dragged, preview "
                + "for a preset's hours shown without their ends, or focus-from or focus-to for the end with the "
                + "keyboard's focus; then @ and where it stands: left,top,middleX,middleY")
            .field("picker", "the size picker's top left and cell, x,y,cell, while it is open")
            .field("hint", "the tool's hint: rows,widest,top")
            .field("title", "the title's span and the room between the buttons: left,right,from,to, the span 0,0 "
                + "where it is left out")
            .field("room", "the grid's room between the columns, under the top row and over the hint: "
                + "left,top,right,bottom")
            .field("fixed", "whether the design's size is fixed, as a placed sign's is")
            .field("holding", "the shape in hand, as the shape tool places it")
            .field("shapes", "the shapes panel's top left and cell, x,y,cell, while it is open")
            .field("said", "the hint's words as last drawn: the tool's, a swatch's or a shape's under the mouse")
            .field("hidden", "the labels of the widgets hidden, as the size picker hides those it lies over")
            .field("widgets", "the labels of the widgets shown, in order, split by |")
            .field("crowded", "the labels of the widgets shown that any hint's lines would be drawn over")
            .field("menu", "the open menu's options by their words, the one holding marked *, split by |; nothing "
                + "while none is open")
            .field("line", "the text typed on the board for the text tool, lines split by a line break")
            .field("letters", "the letters' height, in pixels")
            .field("font", "the lettering's font: tube (Capitals) or script")
            .field("lettering", "where the text typed on the board stands, x,y, and whether it sets there: set, "
                + "empty, off_grid, past_limits or clashes, while it is typed or waits for the text tool under "
                + "another; else where a click would put a caret, x,y,caret, while the mouse is over the grid with "
                + "the text tool; else nothing")
            .field("typing", "where the text typed on the board stands and its caret's line and column, "
                + "x,y,row,column, while it is typed with the text tool; nothing else")
            .field("caret", "the caret of the text typed on the board, as last drawn, shown or blinked off, held "
                + "down within the board: x,top,bottom on the screen, a column a unit wide, bottom past its last "
                + "unit, ,stub for the stub at the board's top or bottom where it lies past it, and ,off where it was "
                + "blinked off, while it is typed with the text tool; nothing else")
            .field("effect", "steady, flicker, blink, pulse, chase or write_on, of the next tube")
            .field("effects", "each tube's effect, in order")
            .field("timing", "the next tube's delay in twelfths of its cycle and its speed, as 6:fast")
            .field("timings", "each tube's delay and speed, as timing gives them, in order")
            .field("library", "the designs the library panel lists, by name, in order, a template's marked *, "
                + "split by |; read as the panel opens")
            .field("libraryPanel", "the library panel's top left, a card's width, rows scrolled and rows shown, cards "
                + "to a row, and from one card to the next across and down, x,y,card,scroll,rows,across,stepX,stepY, "
                + "while it is open")
            .field("libraryTab", "templates or saved, the library panel's tab shown while it is open")
            .field("bill", "in survival, what Done would take, each item as name=count, /lacking where the player is "
                + "short, and =+count for what it gives back, split by spaces; nothing in creative")
            .field("billAt", "the bill's first icon's top left, the step to the next and how many "
                + "are drawn, the rest counted in a +N after them, as x,y,step,drawn, while it shows")
            .field("painted", "the tick of the game's clock the picture was painted at")
            .field("shownPoints", "how many points the picture shows, the tube being drawn reaching the mouse's")
            .field("hoveredTube", "the tube a click would select with Edit in hand under the mouse, -1 for none")
            .field("marked", "how the tube selected shows: the dragged point's handle alone (dragged), carried, "
                + "handles, brackets, or empty for none")
            .field("chosen", "every tube selected, in order, as 0,2")
            .field("floating", "the tubes floating to be pasted: how far across and up from where they were copied, "
                + "set or clashes, and how many, as across,up,fit,tubes; empty while none float")
            .field("narrations", "how many times the designer has given the narrator words since it opened")
            .field("narrated", "the words it gave the narrator last"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("clipboard", (context, args) -> clipboard())
            .help("the system's clipboard, as the designer copies tubes to it and pastes them from it")
            .field("text", "its text, in base64, to set again after a play test")
            .field("tubes", "how many tubes a clip in it holds; -1 where it holds none"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.action("clipboard_set",
            (context, args) -> done(clipboardSet(args.word(TEXT))))
            .arg(TEXT, ArgType.WORD)
            .help("writes text to the system's clipboard, given in base64, - for none, as a play test sets it and puts "
                + "back what it held")
            .field("tubes", "how many tubes a clip in it holds now; -1 where it holds none"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("shape", (context, args) -> shape(args.word(NAME)))
            .arg(NAME, ArgType.WORD)
            .help("where a shape's cell lies in the open designer's shapes panel, by its name, as heart or arc")
            .field("open", "whether the shapes panel is open")
            .field("at", "the middle of the shape's cell, x,y, GUI-scaled, while the panel is open"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("preview", (context, args) -> preview())
            .help("where the sign in hand would go, as its outline shows it in place of the block's")
            .field("shown", "whether a sign's outline shows, held and aimed at a block's face in reach")
            .field("anchor", "the block its anchor would take, x,y,z")
            .field("facing", "the way it would face")
            .field("plane", "the plane it would lie in: upright, floor or ceiling")
            .field("mount", "how it would be held: wall, bracket_left, bracket_right, hanging, post, base, glass, "
                + "on_pane or behind_pane")
            .field("refusing", "its cells that would not fit, dashed, each col,row, split by spaces")
            .field("drawn", "the frames that have drawn a preview since the client started"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("held", (context, args) -> held())
            .help("the design the Neon Sign in the main hand carries")
            .field("sign", "whether a Neon Sign is in the main hand")
            .field("size", "its design's size in blocks, width x height; blank for none")
            .field("tubes", "its design's tubes")
            .field("points", "its design's points")
            .field("colors", "its tubes' colors, as hex, in order")
            .field("timings", "its tubes' delays in twelfths of their cycles and speeds, as 6:fast, in order")
            .field("backing", "none, board or acrylic")
            .field("switching", "how it answers redstone: always_on, on_while_powered or off_while_powered")
            .field("hours", "the hours of the day it is lit, from-to on a 24-hour clock, 0-0 all day"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("template",
            (context, args) -> template(args.word(NAME))).arg(NAME, ArgType.WORD)
            .help("a template's design, by its id, as open or shop_frame, written as a give takes a Neon Sign's")
            .field("found", "whether a template has that id")
            .field("size", "its design's size in blocks, width x height; blank for none")
            .field("tubes", "its design's tubes")
            .field("points", "its design's points")
            .field("colors", "its tubes' colors, as hex, in order")
            .field("timings", "its tubes' delays in twelfths of their cycles and speeds, as 6:fast, in order")
            .field("backing", "none, board or acrylic")
            .field("switching", "how it answers redstone: always_on, on_while_powered or off_while_powered")
            .field("hours", "the hours of the day it is lit, from-to on a 24-hour clock, 0-0 all day")
            .field("design", "the design as the sign's design component takes it, for a give; blank for none"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("frame",
            (context, args) -> frame(args.word(NAME), args.integer(ACROSS, 0), args.integer(UP, 0)))
            .arg(NAME, ArgType.WORD).arg(ACROSS, ArgType.INT).arg(UP, ArgType.INT)
            .help("a blank sign so many blocks across and up with a style's frame round it, as wavy, in pink regular "
                + "steady tubes, as the designer lays one, written as a give takes a design")
            .field("fits", "whether a frame has that style and a sign that size")
            .field("size", "its design's size in blocks, width x height; blank for none")
            .field("tubes", "its design's tubes")
            .field("points", "its design's points")
            .field("colors", "its tubes' colors, as hex, in order")
            .field("timings", "its tubes' delays in twelfths of their cycles and speeds, as 6:fast, in order")
            .field("backing", "none, board or acrylic")
            .field("switching", "how it answers redstone: always_on, on_while_powered or off_while_powered")
            .field("hours", "the hours of the day it is lit, from-to on a 24-hour clock, 0-0 all day")
            .field("design", "the design as the sign's design component takes it, for a give; blank for none"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("lettered",
            (context, args) -> lettered(args.integer(HEIGHT, 0), args.text(TEXT)))
            .arg(HEIGHT, ArgType.INT).arg(TEXT, ArgType.TEXT)
            .help("a line of text set at a height, in pixels, in the middle of the smallest blank sign it fits held in "
                + "from the edges as the text tool holds it, in white regular tubes, written as a give takes a design")
            .field("fits", "whether the line fits any sign")
            .field("size", "its design's size in blocks, width x height; blank for none")
            .field("tubes", "its design's tubes")
            .field("points", "its design's points")
            .field("colors", "its tubes' colors, as hex, in order")
            .field("timings", "its tubes' delays in twelfths of their cycles and speeds, as 6:fast, in order")
            .field("backing", "none, board or acrylic")
            .field("switching", "how it answers redstone: always_on, on_while_powered or off_while_powered")
            .field("hours", "the hours of the day it is lit, from-to on a 24-hour clock, 0-0 all day")
            .field("design", "the design as the sign's design component takes it, for a give; blank for none"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("placed", (context, args) -> placed(args.position(AT)))
            .arg(AT, ArgType.POSITION)
            .help("the design of the Neon Sign hung at a block, by any of its cells")
            .field("sign", "whether a Neon Sign holding a design is hung there")
            .field("size", "its design's size in blocks, width x height; blank for none")
            .field("tubes", "its design's tubes")
            .field("points", "its design's points")
            .field("colors", "its tubes' colors, as hex, in order")
            .field("timings", "its tubes' delays in twelfths of their cycles and speeds, as 6:fast, in order")
            .field("backing", "none, board or acrylic")
            .field("switching", "how it answers redstone: always_on, on_while_powered or off_while_powered")
            .field("hours", "the hours of the day it is lit, from-to on a 24-hour clock, 0-0 all day"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("glow", (context, args) -> glow(args.position(AT)))
            .arg(AT, ArgType.POSITION)
            .help("how bright the tubes of the Neon Sign hung at a block, by any of its cells, are now, and its lights")
            .field("sign", "whether a Neon Sign holding a design is hung there")
            .field("on", "whether it is switched on, as this client has it from its cells")
            .field("tick", "the game's clock, in ticks, as this client keeps it")
            .field("effects", "its tubes' effects, in order")
            .field("timings", "its tubes' delays in twelfths of their cycles and speeds, as 6:fast, in order")
            .field("brightness", "each tube's brightness at its middle now, from 0 to 1, in order; 0 while it is "
                + "switched off")
            .field("lights", "each light as last cast, effect:intensity, in order; none without a light renderer")
            .field("litFor", "the tick the lights as last cast were set for; -1 for none")
            .field("detail", "how many stretches the sign's lights are fitted to: 8, 4, 2 or 1; 0 for none")
            .field("counts", "how many lights each light as last cast counts as, in order; none without a renderer")
            .field("standsFor", "the shares of the lights as last cast, each times its count, added up")
            .field("levels", "each detail's lights, stretches:counts:shares times counts, from 8 stretches to 1")
            .field("colors", "each detail's lights' colors as they cast them, as hex, stretches:colors, from 8 "
                + "stretches to 1")
            .field("capped", "how many of the lights as last cast the light renderer left out for its cap")
            .field("buzzes", "how many buzzes this client has played, of any sign")
            .field("outs", "how many signs this client has heard go out, of any")
            .field("buzzNext", "the next tick the frames draw a buzz of this sign at, within four minutes; -1 "
                + "for none, as while it is switched off"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.action("lights",
            (context, args) -> done(lights(args.position(AT), args.word(LAYOUT))))
            .arg(AT, ArgType.POSITION)
            .keyword(LAYOUT, LightTrials.Layout.names())
            .help("lays the light of the Neon Sign hung at a block, by any of its cells, another way for a play test, "
                + "or its own again: one light across the middle, one low, two at 0.6, four at 0.25, one through "
                + "each block row, one along the edge between each pair of rows, or one or two across standing in "
                + "for every cell, or one upright through the middle doing so; or its own finest lights (finest), "
                + "its far light (far), that stacked as many times as the finest lights' shares it stands for "
                + "(stacked), half as many (half_stacked), finest and stacked at half brightness (finest_dim, "
                + "stacked_dim), its two lights a level nearer, each stacked so (two_stacked), that at half "
                + "brightness (two_stacked_dim), or its four lights two levels nearer, each stacked so (four_stacked)")
            .field("layout", "the layout laid"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.action("detail",
            (context, args) -> done(detail(args.position(AT), args.integer(STRETCHES, 0))))
            .arg(AT, ArgType.POSITION).arg(STRETCHES, ArgType.INT)
            .help("holds the lights of the Neon Sign hung at a block, by any of its cells, at a detail of 8, 4, 2 or 1 "
                + "stretches for a play test, its own lights cast and its halo drawn over them as at any detail, left "
                + "out of the street's checks; 0 lets its detail follow the street again")
            .field("stretches", "the detail held, or 0 for none"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.action("language",
            (context, args) -> done(language(args.word(CODE))))
            .arg(CODE, ArgType.WORD)
            .help("switches the game's language as its language screen does, for a play test of the words in another: "
                + "en_us or de_de, the languages Neon Art speaks; the resources reload, so a screen opened once they "
                + "have speaks it")
            .field("language", "the language switched to"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.action("pixels",
            (context, args) -> done(pixels(args.word(SWITCH).equals(ON))))
            .keyword(SWITCH, ON, OFF)
            .help("picks the resource pack in the jar that draws signs in the game's own pixels, or drops it, as the "
                + "resource pack screen does, for a play test of both looks; the resources reload, and neonart:meshes "
                + "says once signs are drawn so")
            .field("pack", "the pack's id, as the loader names it"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.action("window",
            (context, args) -> done(window(args.integer(WIDTH, 0), args.integer(HEIGHT, 0))))
            .arg(WIDTH, ArgType.INT).arg(HEIGHT, ArgType.INT)
            .help("sets the game's window to a size in the screen's points, as leaving full screen does, for a play "
                + "test of the smallest screen a GUI scale gives: 640 by 480 makes it 320 by 240 at the largest scale "
                + "the game allows, on a display of one pixel a point or of two; the game lays its screen out again "
                + "a tick or so later. Refused in full screen")
            .field("window", "the size set, as width,height")
            .field("was", "the size it replaced, as width,height, to set again after"));
    }

    // The system's clipboard: its text in base64, and how many tubes a clip in it holds, or -1.
    private static Result clipboard() {
        String text = Minecraft.getInstance().keyboardHandler.getClipboard();
        String encoded = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        return Result.ok(new Fields().put("text", encoded).put("tubes", clipTubes()));
    }

    // Text given in base64 written to the system's clipboard, - for none; refused where it isn't base64.
    private static Result clipboardSet(String encoded) {
        try {
            byte[] text = encoded.equals("-") ? new byte[0] : Base64.getDecoder().decode(encoded);
            Minecraft.getInstance().keyboardHandler.setClipboard(new String(text, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return Result.error("not_base64");
        }
        return Result.ok(new Fields().put("tubes", clipTubes()));
    }

    // How many tubes a clip on the system's clipboard holds; -1 where it holds none.
    private static int clipTubes() {
        return DesignClips.unclip(Minecraft.getInstance().keyboardHandler.getClipboard())
            .map(tubes -> tubes.tubes().size()).orElse(-1);
    }

    // The game's language switched as its language screen switches it, the resources reloading; refused for one Neon
    // Art doesn't speak.
    private static Result language(String code) {
        if (!LANGUAGES.contains(code)) {
            return Result.error("unknown_language");
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getLanguageManager().setSelected(code);
        minecraft.options.languageCode = code;
        minecraft.reloadResourcePacks();
        return Result.ok(new Fields().put("language", code));
    }

    // The jar's resource pack for signs in pixels picked or dropped as the resource pack screen does it, the resources
    // reloading; refused where the loader offers no such pack.
    private static Result pixels(boolean on) {
        Minecraft minecraft = Minecraft.getInstance();
        PackRepository packs = minecraft.getResourcePackRepository();
        Optional<String> pack = packs.getAvailableIds().stream()
            .filter(id -> id.contains(NeonArt.MOD_ID) && id.endsWith(PixelPack.NAME)).findFirst();
        if (pack.isEmpty()) {
            return Result.error("no_pack");
        }
        if (on) {
            packs.addPack(pack.get());
        } else {
            packs.removePack(pack.get());
        }
        minecraft.options.updateResourcePacks(packs);
        return Result.ok(new Fields().put("pack", pack.get()));
    }

    // The game's window set to a size in the screen's points, as leaving full screen sets it, with the size it had;
    // refused below the smallest screen the game lays out, and in full screen, whose option would go out of step.
    private static Result window(int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (width < LEAST_WIDTH || height < LEAST_HEIGHT) {
            return Result.error("too_small");
        }
        if (minecraft.options.fullscreen().get()) {
            return Result.error("full_screen");
        }
        Window gameWindow = minecraft.getWindow();
        String was = gameWindow.getScreenWidth() + "," + gameWindow.getScreenHeight();
        gameWindow.setWindowed(width, height);
        return Result.ok(new Fields().put("window", width + "," + height).put("was", was));
    }

    // A hung sign's light laid out another way, or its own again; refused without a light renderer, as nothing casts.
    private static Result lights(Position at, String layout) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = blockAt(at);
        if (minecraft.level == null || pos == null) {
            return Result.error("no_world");
        }
        if (!SignLights.casts()) {
            return Result.error("no_light_renderer");
        }
        BlockState state = minecraft.level.getBlockState(pos);
        BlockPos anchor = state.getBlock() instanceof SignBlock ? SignBlock.anchorOf(state, pos) : pos;
        if (!(minecraft.level.getBlockEntity(anchor) instanceof SignBlockEntity sign)) {
            return Result.error("no_sign");
        }
        LightTrials.lay(sign, LightTrials.Layout.named(layout));
        return Result.ok(new Fields().put("layout", layout));
    }

    // Holds the lights of the sign hung at a place at a detail for a play test, or lets it follow the street for 0.
    private static Result detail(Position at, int stretches) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = blockAt(at);
        if (minecraft.level == null || pos == null) {
            return Result.error("no_world");
        }
        if (!SignLights.casts()) {
            return Result.error("no_light_renderer");
        }
        if (stretches != 0 && stretches != 1 && stretches != 2 && stretches != 4 && stretches != SignDetail.MOST) {
            return Result.error("no_such_detail");
        }
        BlockState state = minecraft.level.getBlockState(pos);
        BlockPos anchor = state.getBlock() instanceof SignBlock ? SignBlock.anchorOf(state, pos) : pos;
        if (!(minecraft.level.getBlockEntity(anchor) instanceof SignBlockEntity sign)) {
            return Result.error("no_sign");
        }
        SignLights.pin(sign, stretches);
        return Result.ok(new Fields().put("stretches", stretches));
    }

    // An action done as it starts, its result that given.
    private static Action done(Result result) {
        return () -> result;
    }

    private static Result designer() {
        Optional<DesignerReport> open = DesignerScreen.report();
        int textures = DesignerScreen.liveTextures();
        if (open.isEmpty()) {
            return Result.ok(new Fields().put("open", false).put("textures", textures));
        }
        DesignerReport report = open.get();
        DesignerScreen.Narrated narrated = DesignerScreen.narrated().orElse(new DesignerScreen.Narrated(0, ""));
        return Result.ok(new Fields().put("open", true).put("textures", textures)
            .put("narrations", narrated.times()).put("narrated", narrated.last())
            .put("screen", report.screenWidth() + "," + report.screenHeight())
            .put("grid", report.gridLeft() + "," + report.gridTop())
            .put("scale", report.scale()).put("pixels", report.pixelsAcross() + "," + report.pixelsUp())
            .put("palette", report.paletteLeft() + "," + report.paletteTop()).put("step", report.swatchStep())
            .put("tool", report.tool()).put("tubes", report.tubes()).put("points", report.points())
            .put("drawing", report.drawing()).put("selected", report.selected()).put("shape", report.selectedPoints())
            .put("color", report.color()).put("thickness", report.thickness())
            .put("backing", report.backing()).put("switching", report.switching()).put("frame", report.frame())
            .put("hours", report.hours())
            .put("dial", report.dial()).put("picker", report.picker())
            .put("hint", report.hint())
            .put("title", report.title()).put("room", report.room()).put("fixed", report.sizeFixed())
            .put("holding", report.holding())
            .put("shapes", report.shapes()).put("said", report.said()).put("hidden", report.hidden())
            .put("widgets", report.widgets()).put("crowded", report.crowded()).put("menu", report.menu())
            .put("line", report.line()).put("letters", report.letters()).put("font", report.font())
            .put("lettering", report.lettering())
            .put("typing", report.typing()).put("caret", report.caret())
            .put("effect", report.effect()).put("effects", report.effects()).put("timing", report.timing())
            .put("timings", report.timings()).put("library", report.library())
            .put("libraryPanel", report.libraryPanel()).put("libraryTab", report.libraryTab())
            .put("bill", report.bill())
            .put("billAt", report.billAt()).put("painted", report.painted()).put("shownPoints", report.shownPoints())
            .put("hoveredTube", report.hoveredTube()).put("marked", report.marked()).put("chosen", report.chosen())
            .put("faces", report.faces()).put("floating", report.floating()));
    }

    private static Result shape(String name) {
        Optional<Shape> shape = Arrays.stream(Shape.values()).filter(each -> each.name().equalsIgnoreCase(name))
            .findFirst();
        if (shape.isEmpty()) {
            return Result.error("no_such_shape");
        }
        Optional<ShapePicker> open = DesignerScreen.shapesPanel();
        return Result.ok(open.map(panel -> new Fields().put("open", true).put("at", middle(panel, shape.get())))
            .orElseGet(() -> new Fields().put("open", false)));
    }

    // The middle of a shape's cell in the shapes panel, x,y.
    private static String middle(ShapePicker panel, Shape shape) {
        return (panel.cellLeft(shape) + panel.cell() / 2) + "," + (panel.cellTop(shape) + panel.cell() / 2);
    }

    private static Result preview() {
        Optional<SignPreview.Shown> shown = SignPreview.now(Minecraft.getInstance());
        Fields fields = new Fields().put("shown", shown.isPresent()).put("drawn", SignPreview.framesDrawn());
        shown.ifPresent(preview -> previewed(fields, preview));
        return Result.ok(fields);
    }

    // Where a preview shows the sign going: its anchor, how it would lie and be held, and the cells refusing.
    private static void previewed(Fields fields, SignPreview.Shown preview) {
        BlockPos anchor = preview.anchor();
        String refusing = preview.refusing().stream().map(cell -> cell.col() + "," + cell.row())
            .collect(Collectors.joining(" "));
        fields.put("anchor", anchor.getX() + "," + anchor.getY() + "," + anchor.getZ())
            .put("facing", preview.lie().facing().getName()).put("plane", preview.lie().plane().getSerializedName())
            .put("mount", preview.mount().id()).put("refusing", refusing);
    }

    private static Result held() {
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        boolean sign = stack.is(Signs.item());
        return Result.ok(described(new Fields().put("sign", sign), sign ? SignDesigns.of(stack) : null));
    }

    // A template's design by its id, written for a give.
    private static Result template(String id) {
        Optional<Design> design = Templates.NAMED.stream().filter(template -> template.id().equals(id)).findFirst()
            .map(Templates.Template::design);
        return Result.ok(given(new Fields().put("found", design.isPresent()), design));
    }

    // A blank sign of a size with a style's frame round it, in pink regular steady tubes, written for a give.
    private static Result frame(String name, int across, int up) {
        Optional<Frames.Style> style = Arrays.stream(Frames.Style.values())
            .filter(each -> each.name().equalsIgnoreCase(name)).findFirst();
        Optional<Design> design = style.filter(each -> Limits.sizeFits(across, up) && Frames.shows(each, across, up))
            .map(each -> Design.blank(across, up).withTubes(Frames.laid(each, across, up, Palette.FIRST,
            Thickness.REGULAR)));
        return Result.ok(given(new Fields().put("fits", design.isPresent()), design));
    }

    // A line set at a height in the middle of the smallest blank sign it fits, held in by a regular tube's reach, as
    // the text tool holds a line, written for a give.
    private static Result lettered(int height, String line) {
        Optional<Lettering.Bounds> box = Lettering.bounds(line, height, 0, height);
        if (box.isEmpty()) {
            return Result.ok(given(new Fields().put("fits", false), Optional.empty()));
        }
        int inset = Thickness.REGULAR.reach();
        int wide = box.get().right() - box.get().left();
        int high = box.get().top() - box.get().bottom();
        int across = Math.max(1, (wide + 2 * inset + Limits.PIXELS - 1) / Limits.PIXELS);
        int up = Math.max(1, (high + 2 * inset + Limits.PIXELS - 1) / Limits.PIXELS);
        boolean within = across <= Limits.MAX_WIDTH && up <= Limits.MAX_HEIGHT && across * up <= Limits.MAX_AREA;
        Design blank = within ? Design.blank(across, up) : Design.blank(1, 1);
        int x = (blank.pixelsAcross() - wide) / 2 - box.get().left();
        int y = height + (blank.pixelsUp() - high) / 2 - box.get().bottom();
        Optional<Design> design = Optional.of(blank.withTubes(within
            ? Lettering.set(blank, line, height, x, y, WHITE, Thickness.REGULAR) : List.of()))
            .filter(each -> !each.tubes().isEmpty());
        return Result.ok(given(new Fields().put("fits", design.isPresent()), design));
    }

    // A design put on fields as described has it, and written in JSON as the design component's value, which a give
    // reads as it reads its own text; a blank one for none.
    private static Fields given(Fields fields, Optional<Design> design) {
        return described(fields, design.orElse(null))
            .put("design", design.map(each -> DesignCodecs.json(each).toString())
            .orElse(""));
    }

    private static Result placed(Position at) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = blockAt(at);
        if (minecraft.level == null || pos == null) {
            return Result.error("no_world");
        }
        BlockState state = minecraft.level.getBlockState(pos);
        Design design = state.getBlock() instanceof SignBlock ? SignBlock.designAt(minecraft.level, state, pos) : null;
        return Result.ok(described(new Fields().put("sign", design != null), design));
    }

    /** The block at a position a command names, from the player's where relative; null outside a world. */
    @Nullable
    static BlockPos blockAt(Position at) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (Minecraft.getInstance().level == null || player == null) {
            return null;
        }
        BlockPos base = player.blockPosition();
        Position block = at.resolve(base.getX(), base.getY(), base.getZ());
        return BlockPos.containing(block.x(), block.y(), block.z());
    }

    /** A design's size, tubes, points, tube colors and backing put on fields, or a blank size for none. */
    private static Fields described(Fields fields, @Nullable Design design) {
        if (design == null) {
            return fields.put("size", "blank");
        }
        String colors = design.tubes().stream().map(tube -> Palette.hex(tube.color())).collect(Collectors.joining(","));
        String timings = design.tubes().stream().map(tube -> TimingWords.reported(tube.timing()))
            .collect(Collectors.joining(" "));
        return fields.put("size", design.width() + "x" + design.height()).put("tubes", design.tubes().size())
            .put("points", design.pointCount()).put("colors", colors).put("timings", timings)
            .put("backing", design.backing().name().toLowerCase(Locale.ROOT))
            .put("switching", design.switching().name().toLowerCase(Locale.ROOT))
            .put("hours", design.litHours().from() + "-" + design.litHours().to());
    }

    private static Result glow(Position at) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = blockAt(at);
        if (minecraft.level == null || pos == null) {
            return Result.error("no_world");
        }
        BlockState state = minecraft.level.getBlockState(pos);
        BlockPos anchor = state.getBlock() instanceof SignBlock ? SignBlock.anchorOf(state, pos) : pos;
        Design design = state.getBlock() instanceof SignBlock ? SignBlock.designAt(minecraft.level, state, pos) : null;
        long tick = minecraft.level.getGameTime();
        Fields fields = new Fields().put("sign", design != null).put("tick", tick).put("buzzes", SignBuzz.played())
            .put("outs", SignBuzz.outs());
        if (design == null || !(minecraft.level.getBlockEntity(anchor) instanceof SignBlockEntity sign)) {
            return Result.ok(fields);
        }
        // A switched-off sign is drawn dark and buzzes not at all, whatever its effects.
        boolean on = sign.switchedOn();
        StringBuilder brightness = new StringBuilder();
        for (int tube = 0; tube < design.tubes().size(); tube++) {
            Tube each = design.tubes().get(tube);
            float[] along = TubePath.along(TubePath.sample(each, 0.5), each.closed());
            float now = Effects.at(Animation.of(each), tick, Effects.seed(anchor.asLong(), tube), 0.5F,
                along[along.length - 1]);
            brightness.append(tube == 0 ? "" : " ").append(twoPlaces(on ? now : 0F));
        }
        String lights = SignLights.castBy(sign).stream()
            .map(light -> named(light.effect()) + ":" + twoPlaces(light.intensity()))
            .collect(Collectors.joining(" "));
        String counts = SignLights.castBy(sign).stream().map(light -> twoPlaces(light.countsAs()))
            .collect(Collectors.joining(" "));
        double standsFor = SignLights.castBy(sign).stream().mapToDouble(light -> light.share() * light.countsAs())
            .sum();
        String effects = design.tubes().stream().map(tube -> named(tube.effect())).collect(Collectors.joining(" "));
        String timings = design.tubes().stream().map(tube -> TimingWords.reported(tube.timing()))
            .collect(Collectors.joining(" "));
        long next = -1;
        for (long ahead = tick + 1; on && ahead <= tick + BUZZ_AHEAD && next < 0; ahead++) {
            next = Effects.signBuzzes(design.tubes(), ahead, anchor.asLong()) ? ahead : -1;
        }
        return Result.ok(fields.put("on", on).put("effects", effects).put("timings", timings)
            .put("brightness", brightness.toString()).put("lights", lights)
            .put("litFor", SignLights.litFor(sign)).put("detail", SignLights.detailOf(sign))
            .put("counts", counts)
            .put("standsFor", twoPlaces((float) standsFor)).put("levels", levels(sign)).put("colors", colors(sign))
            .put("capped", SignLights.cappedOf(sign)).put("buzzNext", next));
    }

    // An effect's name as a design saves it.
    private static String named(Effect effect) {
        return effect.name().toLowerCase(Locale.ROOT);
    }

    // A sign's lights' colors as cast at each detail, from the most stretches to one: how many stretches, then each
    // light's color, as 8:#FF2D95,#2D6BFF.
    private static String colors(SignBlockEntity sign) {
        StringBuilder colors = new StringBuilder();
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            colors.append(colors.isEmpty() ? "" : " ").append(stretches).append(':').append(SignLights
                .lightsAt(sign, stretches).stream().map(light -> Palette.hex(light.color()))
                .collect(Collectors.joining(",")));
        }
        return colors.toString();
    }

    // A sign's lights at each detail, from the most stretches to one: how many stretches, each light's count, and their
    // shares times their counts added up, as 8:1.00,1.00:2.00.
    private static String levels(SignBlockEntity sign) {
        StringBuilder levels = new StringBuilder();
        for (int stretches = SignDetail.MOST; stretches >= 1; stretches /= 2) {
            List<SignLights.Placed> lights = SignLights.lightsAt(sign, stretches);
            String counts = lights.stream().map(light -> twoPlaces(light.countsAs())).collect(Collectors.joining(","));
            double standsFor = lights.stream().mapToDouble(light -> light.share() * light.countsAs()).sum();
            levels.append(levels.isEmpty() ? "" : " ").append(stretches).append(':').append(counts).append(':')
                .append(twoPlaces((float) standsFor));
        }
        return levels.toString();
    }

    // A share, a count or a brightness, to two places.
    private static String twoPlaces(float share) {
        return String.format(Locale.ROOT, "%.2f", share);
    }

    private static Result meshes() {
        SignMeshes.Holding holding = SignMeshes.holding();
        return Result.ok(new Fields().put("quads", SignDrawing.quadsDrawn()).put("held", holding.meshes())
            .put("bytes", holding.bytes()).put("coarse", holding.coarse()).put("plain", holding.plain())
            .put("flat", holding.flat()).put("landed", holding.landed()).put("builds", holding.builds())
            .put("plainFrom", holding.plainFrom()).put("flatFrom", holding.flatFrom())
            .put("glass", holding.glassBytes()).put("pixels", SignMeshes.inPixels()));
    }

    private static Result halos() {
        SignHalos.Frame frame = SignHalos.lastFrame();
        return Result.ok(new Fields().put("drawn", frame.drawn()).put("whole", frame.whole())
            .put("written", frame.written()).put("kept", frame.kept()).put("stepped", frame.stepped())
            .put("crowded", frame.crowded())
            .put("writingNanos", SignHalos.writingNanos()));
    }
}
