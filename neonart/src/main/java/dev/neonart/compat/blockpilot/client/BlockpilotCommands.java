package dev.neonart.compat.blockpilot.client;

import dev.blockpilot.api.BlockpilotApi;
import dev.blockpilot.api.CommandSpec;
import dev.blockpilot.api.Fields;
import dev.blockpilot.api.Result;
import dev.neonart.NeonArt;
import dev.neonart.client.ClientPlatform;
import dev.neonart.design.rules.Design;
import dev.neonart.designer.client.DesignerScreen;
import dev.neonart.designer.rules.Palette;
import dev.neonart.light.client.SignHalos;
import dev.neonart.sign.Signs;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Neon Art's commands for Blockpilot, which plays the development client in the play tests: what the eye cannot tell
 * from a frame. {@code neonart:halos} says what the last frame wrote of the signs' halos over a light renderer's light,
 * so a play test can tell a halo giving way to its light from one stuck whole. {@code neonart:designer} says where the
 * open designer's grid and palette lie and what its editor holds, so a play test can click a design's pixels, and
 * {@code neonart:held} what design the sign in hand carries, as the server saved it. Run on the client thread, as the
 * halos are written and the screen drawn. Entered by {@link dev.neonart.compat.Compat}'s client table where Blockpilot
 * is loaded.
 */
public final class BlockpilotCommands implements Consumer<ClientPlatform> {
    @Override
    public void accept(ClientPlatform platform) {
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("halos", (context, args) -> halos())
            .help("what the last frame wrote of the signs' halos over a light renderer's light")
            .field("drawn", "signs drawn with their glow left out of the frame's pass, for their halo over the light")
            .field("whole", "the quads those halos hold, whole")
            .field("written", "the quads written, at any strength: none once every light shows whole")
            .field("crowded", "signs whose halos found no room, drawing their glow in the pass"));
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
            .field("tool", "draw or edit")
            .field("tubes", "the design's tubes")
            .field("points", "the design's points")
            .field("drawing", "the points of the tube being drawn")
            .field("selected", "the tube selected, -1 for none")
            .field("shape", "the selected tube's points, x,y each, ~ after a smooth one")
            .field("color", "the color of the next tube, as hex")
            .field("hex", "the hex field's text")
            .field("thickness", "thin, regular or bold, of the next tube")
            .field("backing", "none or board")
            .field("picker", "the size picker's top left and cell, x,y,cell, while it is open")
            .field("hint", "the tool's hint: rows,widest,top")
            .field("title", "the title's span and the room between the buttons: left,right,from,to, the span 0,0 "
                + "where it is left out"));
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("held", (context, args) -> held())
            .help("the design the Neon Sign in the main hand carries")
            .field("sign", "whether a Neon Sign is in the main hand")
            .field("size", "its design's size in blocks, width x height; blank for none")
            .field("tubes", "its design's tubes")
            .field("points", "its design's points")
            .field("colors", "its tubes' colors, as hex, in order")
            .field("backing", "none or board"));
    }

    private static Result designer() {
        Optional<DesignerScreen.Report> open = DesignerScreen.report();
        int textures = DesignerScreen.liveTextures();
        if (open.isEmpty()) {
            return Result.ok(new Fields().put("open", false).put("textures", textures));
        }
        DesignerScreen.Report report = open.get();
        return Result.ok(new Fields().put("open", true).put("textures", textures)
            .put("screen", report.screenWidth() + "," + report.screenHeight())
            .put("grid", report.gridLeft() + "," + report.gridTop())
            .put("scale", report.scale()).put("pixels", report.pixelsAcross() + "," + report.pixelsUp())
            .put("palette", report.paletteLeft() + "," + report.paletteTop()).put("step", report.swatchStep())
            .put("tool", report.tool()).put("tubes", report.tubes()).put("points", report.points())
            .put("drawing", report.drawing()).put("selected", report.selected()).put("shape", report.selectedPoints())
            .put("color", report.color()).put("hex", report.hex()).put("thickness", report.thickness())
            .put("backing", report.backing()).put("picker", report.picker()).put("hint", report.hint())
            .put("title", report.title()));
    }

    private static Result held() {
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        Design design = stack.get(Signs.designComponent());
        if (!stack.is(Signs.item()) || design == null) {
            return Result.ok(new Fields().put("sign", stack.is(Signs.item())).put("size", "blank"));
        }
        String colors = design.tubes().stream().map(tube -> Palette.hex(tube.color())).collect(Collectors.joining(","));
        return Result.ok(new Fields().put("sign", true).put("size", design.width() + "x" + design.height())
            .put("tubes", design.tubes().size()).put("points", design.pointCount()).put("colors", colors)
            .put("backing", design.backing().name().toLowerCase(Locale.ROOT)));
    }

    private static Result halos() {
        SignHalos.Frame frame = SignHalos.lastFrame();
        return Result.ok(new Fields().put("drawn", frame.drawn()).put("whole", frame.whole())
            .put("written", frame.written()).put("crowded", frame.crowded()));
    }
}
