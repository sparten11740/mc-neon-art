package dev.neonart.gametest;

import static dev.neonart.gametest.GameTestKit.check;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.neonart.design.DesignClips;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.LitHours;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.mc.Mc;
import dev.neonart.sign.Mounting;
import dev.neonart.sign.Plane;
import dev.neonart.sign.SignBlock;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.SignDesigns;
import dev.neonart.sign.SignGlass;
import dev.neonart.sign.SignPlacing;
import dev.neonart.sign.SignSpace;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.templates.rules.Templates;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * The save fixtures (F14): signs as a release saved them, which every later build must load as they were saved. The
 * test lays this build's signs, one on each mount, facing each way, on each backing, in water, at the largest sizes,
 * one at the design limits using every effect, thickness and speed, and the switchings and lit hours, and beside them a
 * chest of signs as items, one renamed. It describes each, saves the box as a structure, places it again on a cleared
 * site and checks that each sign and item loaded as described; then it does the same for every fixture frozen at a
 * release by a Minecraft version no newer than this one, of either loader, upgraded as the game upgrades old data. Its
 * own recording goes into the node's build folder, where tools/fixtures.mjs freezes a release's into
 * src/test/resources/fixtures/&lt;version&gt;/&lt;node&gt;/.
 *
 * <p>This build's signs are loaded from the files it writes, as a frozen fixture is, and the files are kept for
 * freezing only once they load as saved. Designs are compared in their saved form, never as loaded, so a value a later
 * build reads as its default shows here. A deliberate change to that form fails here too, until the description is
 * taught the old form; a field added later loads old signs as they were only while it is optional and left out at its
 * default (DesignCodecs). Elsewhere only what a fixture described is compared, so a block state property or a
 * description added since passes over fixtures that have none. Placing a structure works each block out again from
 * its neighbors, as a world's chunk loading does not, so this asks more of a sign than loading a world.
 */
final class SaveFixtures {
    static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
        "signs saved by this build and by every release load as they were saved", SaveFixtures::loadAsSaved);

    /**
     * Where the frozen fixtures are, the folder this run records its own in and the commit it was built from: set by
     * the build.
     */
    private static final String FROZEN = "neonart.fixtures";
    private static final String RECORDED = "neonart.fixtureRecord";
    private static final String COMMIT = "neonart.commit";
    /** The keys a sign's or a stack's design and name are described under. */
    private static final String DESIGN = "design";
    private static final String NAME = "name";
    /** A fixture's two files: the structure, and what each sign and item in it is. */
    private static final String STRUCTURE = "fixture.nbt";
    private static final String DESCRIBED = "fixture.json";
    /**
     * The time of day the signs are laid and loaded at, midnight, as placing a structure works out again whether each
     * sign is switched on: four hours inside the night sign's lit hours, so it is on on every version.
     */
    private static final long MIDNIGHT = 18_000;
    private static final LitHours NIGHT = new LitHours(20, 4);
    /** Where the chest of signs stands. */
    private static final BlockPos CHEST = new BlockPos(15, 1, 15);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private SaveFixtures() {
    }

    /** A fixture: the structure saved, and the description of what each sign and item in it is. */
    private record Fixture(String name, CompoundTag structure, JsonObject described) {
    }

    /**
     * A sign the fixture lays at an anchor, as a player's click on a face would hang it; a post or base under the cell
     * the click stands it on, and in water, or neither.
     */
    private record Laying(String name, BlockPos anchor, Direction face, Mounting mounting, Design design,
        @Nullable Block support, boolean inWater) {
        Laying(String name, BlockPos anchor, Direction face, Mounting mounting, Design design) {
            this(name, anchor, face, mounting, design, null, false);
        }
    }

    /** A sign laid: its anchor and every cell, from the site's corner. */
    private record Laid(String name, BlockPos anchor, List<BlockPos> cells) {
    }

    /**
     * Records this build's signs to files, loads them from those again and then every frozen release's, each on a
     * cleared site at midnight, and fails naming each fixture that did not load as it was saved, keeping no recording
     * to freeze; and fails where the build names no folder of frozen fixtures, as when it moved.
     */
    private static void loadAsSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long was = SignBlock.dayTime(level);
        try {
            GameTestKit.setDayTime(level, MIDNIGHT);
            Path recorded = Path.of(property(RECORDED));
            Path pending = recorded.resolveSibling(recorded.getFileName() + "-pending");
            write(record(helper), pending);
            Fixture own = fromFiles("this build's", pending);
            List<String> wrong = new ArrayList<>();
            Stream.concat(Stream.of(own), frozen().stream()).map(fixture -> loadedOtherwise(helper, fixture))
                .filter(Objects::nonNull).forEach(wrong::add);
            check(wrong.isEmpty(), "saved signs loaded otherwise:\n" + String.join("\n", wrong));
            keep(pending, recorded);
        } finally {
            GameTestKit.setDayTime(level, was);
        }
    }

    /** Lays this build's signs and fills the chest, and saves and describes the box. */
    private static Fixture record(GameTestHelper helper) {
        int bytes = DesignCodecs.bytes(atTheLimits());
        check(bytes <= DesignCodecs.MOST_BYTES, "the design at the limits takes " + bytes + " bytes, too many");
        build(helper);
        List<Laid> laid = layings().stream().map(laying -> lay(helper, laying)).toList();
        fillChest(helper);
        JsonObject described = new JsonObject();
        described.addProperty("dataVersion", GameTestKit.dataVersion());
        described.addProperty("commit", property(COMMIT));
        JsonArray signs = new JsonArray();
        laid.forEach(sign -> signs.add(describe(helper, sign.name(), sign.anchor(), sign.cells())));
        described.add("signs", signs);
        described.add("chest", describeChest(helper, CHEST));
        JsonObject clip = new JsonObject();
        Design clipped = Templates.ROCKET.withLitHours(NIGHT);
        clip.addProperty("text", DesignClips.clip(clipped));
        clip.add(DESIGN, saved(clipped));
        described.add("clip", clip);
        return new Fixture("this build's", GameTestKit.saveStructure(helper, BlockPos.ZERO, NeonArtTests.siteSize()),
            described);
    }

    /**
     * What holds the signs, all within the box: its floor; a wall across it, with signs on both faces; a pillar with
     * a sign facing east and one facing west; a ceiling; blocks to hang chains from and for brackets; a fence for a
     * post and a block for a base; a wall of glass, the anchor's red; and a window of panes.
     */
    private static void build(GameTestHelper helper) {
        fill(helper, new BlockPos(0, 0, 0), new BlockPos(15, 0, 15), Blocks.STONE);
        fill(helper, new BlockPos(0, 1, 2), new BlockPos(15, 7, 2), Blocks.STONE);
        fill(helper, new BlockPos(8, 1, 6), new BlockPos(8, 3, 9), Blocks.STONE);
        fill(helper, new BlockPos(3, 4, 10), new BlockPos(6, 4, 14), Blocks.STONE);
        fill(helper, new BlockPos(8, 4, 12), new BlockPos(9, 4, 12), Blocks.STONE);
        fill(helper, new BlockPos(15, 1, 10), new BlockPos(15, 2, 10), Blocks.STONE);
        fill(helper, new BlockPos(8, 1, 10), new BlockPos(8, 2, 10), Blocks.STONE);
        fill(helper, new BlockPos(0, 1, 15), new BlockPos(3, 3, 15), Blocks.GLASS);
        helper.setBlock(new BlockPos(3, 1, 15), Mc.block("minecraft:red_stained_glass").defaultBlockState());
        BlockPos.betweenClosed(new BlockPos(12, 1, 6), new BlockPos(13, 2, 6)).forEach(at -> helper.setBlock(
            at.immutable(), Blocks.GLASS_PANE.defaultBlockState().setValue(BlockStateProperties.EAST, true)
                .setValue(BlockStateProperties.WEST, true)));
    }

    private static void fill(GameTestHelper helper, BlockPos from, BlockPos to, Block block) {
        BlockPos.betweenClosed(from, to).forEach(at -> helper.setBlock(at.immutable(), block.defaultBlockState()));
    }

    /** Every sign the fixture lays. */
    private static List<Laying> layings() {
        return List.of(
            new Laying("at the design limits, every effect, thickness and speed, on a board", new BlockPos(15, 1, 1),
                Direction.NORTH, new Mounting(Mount.WALL, Direction.NORTH), atTheLimits()),
            new Laying("lettered, eight blocks wide", new BlockPos(7, 1, 1), Direction.NORTH,
                new Mounting(Mount.WALL, Direction.NORTH), Templates.HELLO),
            new Laying("hung in water, off while powered", new BlockPos(10, 1, 1), Direction.NORTH,
                new Mounting(Mount.WALL, Direction.NORTH), inWater(), null, true),
            new Laying("switched off, on while powered", new BlockPos(0, 1, 3), Direction.SOUTH,
                new Mounting(Mount.WALL, Direction.SOUTH), Templates.OPEN_LEVER),
            new Laying("framed, on a board", new BlockPos(7, 1, 3), Direction.SOUTH,
                new Mounting(Mount.WALL, Direction.SOUTH), Templates.SHOP_FRAME),
            new Laying("lit at night, its right cell with no tube", new BlockPos(12, 1, 3), Direction.SOUTH,
                new Mounting(Mount.WALL, Direction.SOUTH), atNight()),
            new Laying("facing east", new BlockPos(9, 1, 8), Direction.EAST, new Mounting(Mount.WALL, Direction.EAST),
                Templates.COCKTAIL),
            new Laying("facing west, on clear acrylic", new BlockPos(7, 1, 7), Direction.WEST,
                new Mounting(Mount.WALL, Direction.WEST), Templates.BEER.withBacking(Backing.ACRYLIC)),
            new Laying("flat on the floor", new BlockPos(1, 1, 12), Direction.UP,
                new Mounting(Mount.WALL, Direction.NORTH, Plane.FLOOR), Templates.COFFEE),
            new Laying("flat under a ceiling", new BlockPos(4, 3, 12), Direction.DOWN,
                new Mounting(Mount.WALL, Direction.NORTH, Plane.CEILING), Templates.PIZZA),
            new Laying("hanging on chains", new BlockPos(9, 2, 12), Direction.DOWN,
                new Mounting(Mount.HANGING, Direction.NORTH), Templates.HEART),
            new Laying("on a post", new BlockPos(12, 2, 12), Direction.UP, new Mounting(Mount.POST, Direction.NORTH),
                Templates.MUSIC, Blocks.OAK_FENCE, false),
            new Laying("on a base", new BlockPos(14, 2, 14), Direction.UP, new Mounting(Mount.BASE, Direction.NORTH),
                Templates.MOON_AND_STARS, Blocks.STONE, false),
            new Laying("on a bracket, the wall at its left", new BlockPos(14, 1, 10), Direction.WEST,
                new Mounting(Mount.BRACKET_LEFT, Direction.NORTH), Templates.STORM_CLOUD),
            new Laying("on a bracket, the wall at its right, on clear acrylic", new BlockPos(10, 1, 10), Direction.EAST,
                new Mounting(Mount.BRACKET_RIGHT, Direction.NORTH), Templates.COCKTAIL.withBacking(Backing.ACRYLIC)),
            new Laying("inside glass, red and clear", new BlockPos(3, 1, 15), Direction.NORTH,
                new Mounting(Mount.GLASS, Direction.NORTH), Templates.HEART),
            new Laying("before a window", new BlockPos(13, 1, 5), Direction.NORTH,
                Mounting.onPane(Direction.NORTH, false), Templates.HEART),
            new Laying("behind a window, on clear acrylic", new BlockPos(13, 1, 7), Direction.NORTH,
                Mounting.onPane(Direction.NORTH, true), Templates.HEART.withBacking(Backing.ACRYLIC)));
    }

    /**
     * A 4×6 sign on a board holding as many tubes and points as a design may, each tube taking the next effect, then
     * thickness, then speed, a delay of its own, open and closed in turn, its corners sharp and smooth.
     */
    private static Design atTheLimits() {
        Effect[] effects = Effect.values();
        Thickness[] thicknesses = Thickness.values();
        Speed[] speeds = Speed.values();
        int points = Limits.MAX_POINTS / Limits.MAX_TUBES;
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> placed = new ArrayList<>();
            for (int i = 0; i < points; i++) {
                int x = 2 + tube % 8 * 8 + i % 4;
                int y = 2 + tube / 8 * 11 + i / 4 * 2;
                placed.add(i % 3 == 0 ? Point.sharp(x, y) : Point.smooth(x, y));
            }
            tubes.add(new Tube(placed, tube % 2 == 0, tube * 0x0F1E2D & 0xFFFFFF,
                thicknesses[tube / effects.length % thicknesses.length], effects[tube % effects.length],
                new Timing(tube % Timing.STEPS, speeds[tube / (effects.length * thicknesses.length) % speeds.length])));
        }
        return Design.blank(4, 6).withBacking(Backing.BOARD).withTubes(tubes);
    }

    /** A 2×1 sign of one thin loop, off while powered, so on unpowered. */
    private static Design inWater() {
        return Design.blank(2, 1).withSwitching(Switching.OFF_WHILE_POWERED).withTube(Tube.loop(0x33CCFF,
            List.of(Point.sharp(4, 4), Point.sharp(28, 4), Point.smooth(28, 12), Point.smooth(4, 12)))
            .withThickness(Thickness.THIN));
    }

    /** A 2×1 sign lit at night, its one tube in its left cell, so its right cell has none. */
    private static Design atNight() {
        return Design.blank(2, 1).withLitHours(NIGHT).withTube(Tube.open(0xFF66AA,
            List.of(Point.sharp(2, 4), Point.smooth(13, 4), Point.sharp(13, 12))));
    }

    /**
     * Lays a sign as a player's click would, once it fits, and fails unless it stands whole at its anchor: every cell
     * a sign's, the anchor saving the mount. The click is on the block before the cell a click puts there, or for a
     * sign inside glass, on that cell's glass, or behind a window, on the pane at its front; its post or base goes
     * there first. In water, each cell holds water first, which the sign takes in.
     */
    private static Laid lay(GameTestHelper helper, Laying laying) {
        ServerLevel level = helper.getLevel();
        Mounting mounting = laying.mounting();
        Cell inFront = mounting.mount().clicked(laying.design().width(), laying.design().height());
        BlockPos in = SignSpace.cellPos(helper.absolutePos(laying.anchor()), mounting.lie(), inFront);
        BlockPos clicked = switch (mounting.mount()) {
            case GLASS -> in;
            case BEHIND_PANE -> in.relative(laying.face());
            default -> in.relative(laying.face().getOpposite());
        };
        if (laying.support() != null) {
            level.setBlock(clicked, laying.support().defaultBlockState(), Block.UPDATE_ALL);
        }
        SignPlacing placing = SignPlacing.at(clicked, laying.face(), laying.design(), mounting);
        check(placing.misfits(level).isEmpty(), laying.name() + ": does not fit, at " + placing.misfits(level));
        if (laying.inWater()) {
            placing.cells().forEach(cell -> level.setBlock(cell, Blocks.WATER.defaultBlockState(),
                Block.UPDATE_CLIENTS));
        }
        placing.place(level);
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        List<BlockPos> cells = placing.cells().stream().map(cell -> cell.subtract(corner)).toList();
        check(cells.stream().allMatch(cell -> helper.getBlockState(cell).getBlock() instanceof SignBlock),
            laying.name() + ": not every cell was laid");
        Mount saved = level.getBlockEntity(placing.anchor()) instanceof SignBlockEntity sign ? sign.mount() : null;
        check(saved == mounting.mount(), laying.name() + ": the anchor saved " + saved);
        check(placing.anchor().subtract(corner).equals(laying.anchor()), laying.name() + ": its anchor moved");
        return new Laid(laying.name(), laying.anchor(), cells);
    }

    /**
     * The chest of signs as items: one carrying a design, three blank, and one renamed, whose name later versions save
     * otherwise beside the design. A sign picked with its data is one carrying its design, nothing more.
     */
    private static void fillChest(GameTestHelper helper) {
        helper.setBlock(CHEST, Blocks.CHEST.defaultBlockState());
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CHEST));
        ItemStack blank = Signs.blankStack();
        blank.setCount(3);
        ItemStack renamed = Signs.stackOf(Templates.OPEN);
        StackKit.rename(renamed, Component.literal("Corner shop"));
        List<ItemStack> stacks = List.of(Signs.stackOf(Templates.ROCKET), blank, renamed);
        for (int slot = 0; slot < stacks.size(); slot++) {
            chest.setItem(slot, stacks.get(slot));
        }
    }

    /**
     * Places a fixture on a cleared site, and says how many of its signs, the chest and the clip loaded otherwise than
     * they were saved, and where the first differs; nothing when all loaded as saved.
     */
    @Nullable
    private static String loadedOtherwise(GameTestHelper helper, Fixture fixture) {
        NeonArtTests.clearSite(helper);
        GameTestKit.placeStructure(helper, fixture.structure(), BlockPos.ZERO);
        JsonObject described = fixture.described();
        List<String> wrong = new ArrayList<>();
        JsonArray signs = described.getAsJsonArray("signs");
        for (JsonElement entry : signs) {
            JsonObject was = entry.getAsJsonObject();
            List<BlockPos> cells = was.getAsJsonObject("cells").keySet().stream().map(SaveFixtures::place).toList();
            JsonObject now = describe(helper, was.get(NAME).getAsString(), place(was.get("anchor").getAsString()),
                cells);
            differs(wrong, was.get(NAME).getAsString(), was, asSaved(now, was));
            readsBack(wrong, was.get(NAME).getAsString(), was.get(DESIGN));
        }
        JsonObject chest = described.getAsJsonObject("chest");
        JsonObject chestNow = describeChest(helper, place(chest.get("at").getAsString()));
        differs(wrong, "the chest", chest, asSaved(chestNow, chest));
        chest.getAsJsonArray("items").forEach(item -> readsBack(wrong, "the chest's slot "
            + item.getAsJsonObject().get("slot"), item.getAsJsonObject().get(DESIGN)));
        JsonObject clip = described.getAsJsonObject("clip");
        JsonElement unclipped = DesignClips.unclip(clip.get("text").getAsString()).<JsonElement>map(SaveFixtures::saved)
            .orElse(JsonNull.INSTANCE);
        differs(wrong, "the clip", clip.get(DESIGN), unclipped);
        return wrong.isEmpty() ? null : fixture.name() + ": " + wrong.size() + " of " + (signs.size() + 2)
            + " differ, the first " + wrong.get(0);
    }

    /**
     * What loaded, as far as a fixture described it: of an object only the keys it has, of an array of the same length
     * each part so. A design is kept whole, as its saved form is compared field by field, and a design or a name is
     * kept where the fixture has none, as every fixture describes one wherever there was one, so a blank that loads
     * with either differs.
     */
    private static JsonElement asSaved(JsonElement now, JsonElement was) {
        if (now.isJsonObject() && was.isJsonObject()) {
            return objectAsSaved(now.getAsJsonObject(), was.getAsJsonObject());
        }
        if (now.isJsonArray() && was.isJsonArray() && now.getAsJsonArray().size() == was.getAsJsonArray().size()) {
            JsonArray kept = new JsonArray();
            for (int i = 0; i < now.getAsJsonArray().size(); i++) {
                kept.add(asSaved(now.getAsJsonArray().get(i), was.getAsJsonArray().get(i)));
            }
            return kept;
        }
        return now;
    }

    private static JsonObject objectAsSaved(JsonObject now, JsonObject was) {
        JsonObject kept = new JsonObject();
        for (String key : now.keySet()) {
            if (key.equals(DESIGN) || key.equals(NAME)) {
                kept.add(key, now.get(key));
            } else if (was.has(key)) {
                kept.add(key, asSaved(now.get(key), was.get(key)));
            }
        }
        return kept;
    }

    /** Notes where something loaded otherwise than it was saved: the first place they differ. */
    private static void differs(List<String> wrong, String what, JsonElement was, JsonElement now) {
        if (!was.equals(now)) {
            wrong.add(what + ", at " + firstDifference(was, now, "/"));
        }
    }

    /**
     * Notes a design whose saved form, as a saved designs file or a clip holds it, does not read back as itself:
     * nothing where none was saved.
     */
    private static void readsBack(List<String> wrong, String what, @Nullable JsonElement design) {
        if (design == null || design.isJsonNull()) {
            return;
        }
        JsonElement read = DesignCodecs.CODEC.parse(JsonOps.INSTANCE, design).result().<JsonElement>map(
            SaveFixtures::saved).orElse(JsonNull.INSTANCE);
        differs(wrong, what + "'s design read from its file", design, read);
    }

    /**
     * The first place two descriptions that differ do: its path, what was saved there and what loaded; within objects
     * by key, and arrays of one length by place.
     */
    private static String firstDifference(JsonElement was, JsonElement now, String path) {
        if (was.isJsonObject() && now.isJsonObject()) {
            TreeSet<String> keys = new TreeSet<>(was.getAsJsonObject().keySet());
            keys.addAll(now.getAsJsonObject().keySet());
            String key = keys.stream().filter(named -> !Objects.equals(was.getAsJsonObject().get(named),
                now.getAsJsonObject().get(named))).findFirst().orElseThrow();
            return within(was.getAsJsonObject().get(key), now.getAsJsonObject().get(key), path + key);
        }
        if (was.isJsonArray() && now.isJsonArray() && was.getAsJsonArray().size() == now.getAsJsonArray().size()) {
            int place = 0;
            while (was.getAsJsonArray().get(place).equals(now.getAsJsonArray().get(place))) {
                place++;
            }
            return within(was.getAsJsonArray().get(place), now.getAsJsonArray().get(place), path + place);
        }
        return path + ": " + was + " loaded as " + now;
    }

    /** Where within two parts that differ they do, either missing being a difference of its own. */
    private static String within(@Nullable JsonElement was, @Nullable JsonElement now, String path) {
        return was == null || now == null ? path + ": " + Objects.requireNonNullElse(was, "missing") + " loaded as "
            + Objects.requireNonNullElse(now, "missing") : firstDifference(was, now, path + "/");
    }

    /**
     * A sign as the fixture describes it: its anchor's mount, the glass it gives back, by the block each name it kept
     * gives now, and its design in its saved form; and every cell's block and state.
     */
    private static JsonObject describe(GameTestHelper helper, String name, BlockPos anchor, List<BlockPos> cells) {
        JsonObject sign = new JsonObject();
        sign.addProperty(NAME, name);
        sign.addProperty("anchor", text(anchor));
        if (helper.getLevel().getBlockEntity(helper.absolutePos(anchor)) instanceof SignBlockEntity entity) {
            sign.addProperty("mount", entity.mount().id());
            JsonArray glass = new JsonArray();
            for (int i = 0; i < entity.glass().size(); i++) {
                glass.add(BuiltInRegistries.BLOCK.getKey(SignGlass.of(entity.glass(), i).getBlock()).toString());
            }
            sign.add("glass", glass);
            if (entity.design() != null) {
                sign.add(DESIGN, saved(entity.design()));
            }
        }
        JsonObject described = new JsonObject();
        cells.forEach(cell -> described.add(text(cell), stateOf(helper.getBlockState(cell))));
        sign.add("cells", described);
        return sign;
    }

    /** A block's state as the fixture describes it: the block, and each property's value, by name. */
    private static JsonObject stateOf(BlockState state) {
        JsonObject described = new JsonObject();
        described.addProperty("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        state.getProperties().stream().sorted((a, b) -> a.getName().compareTo(b.getName()))
            .forEach(property -> described.addProperty(property.getName(), valueOf(state, property)));
        return described;
    }

    private static <T extends Comparable<T>> String valueOf(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** The chest and each stack in it: the item, how many, its name if renamed, and its design. */
    private static JsonObject describeChest(GameTestHelper helper, BlockPos at) {
        JsonObject chest = new JsonObject();
        chest.addProperty("at", text(at));
        JsonArray items = new JsonArray();
        Container container = helper.getLevel().getBlockEntity(helper.absolutePos(at)) instanceof Container held
            ? held : new SimpleContainer(0);
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (!container.getItem(slot).isEmpty()) {
                items.add(describeStack(slot, container.getItem(slot)));
            }
        }
        chest.add("items", items);
        return chest;
    }

    private static JsonObject describeStack(int slot, ItemStack stack) {
        JsonObject item = new JsonObject();
        item.addProperty("slot", slot);
        item.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        item.addProperty("count", stack.getCount());
        Component name = StackKit.renamed(stack);
        if (name != null) {
            item.addProperty(NAME, name.getString());
        }
        Design design = SignDesigns.of(stack);
        if (design != null) {
            item.add(DESIGN, saved(design));
        }
        return item;
    }

    /** A design's saved form, as a saved designs file and a clip hold it. */
    private static JsonElement saved(Design design) {
        return DesignCodecs.json(design);
    }

    private static String text(BlockPos at) {
        return at.getX() + " " + at.getY() + " " + at.getZ();
    }

    private static BlockPos place(String text) {
        String[] at = text.split(" ");
        return new BlockPos(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
    }

    /** Writes a fixture's two files into a folder. */
    private static void write(Fixture fixture, Path folder) {
        try {
            Files.createDirectories(folder);
            GameTestKit.writeNbt(fixture.structure(), folder.resolve(STRUCTURE));
            Files.writeString(folder.resolve(DESCRIBED), GSON.toJson(fixture.described()) + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException("could not record the save fixture in " + folder, e);
        }
    }

    /**
     * Keeps this build's recording, which loaded as saved, where tools/fixtures.mjs freezes it at a release, in place
     * of any kept before.
     */
    private static void keep(Path pending, Path recorded) {
        try {
            if (Files.isDirectory(recorded)) {
                try (Stream<Path> old = Files.walk(recorded)) {
                    old.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
                }
            }
            Files.move(pending, recorded);
        } catch (IOException e) {
            throw new UncheckedIOException("could not keep the save fixture in " + recorded, e);
        }
    }

    /** A fixture read from its two files in a folder. */
    private static Fixture fromFiles(String name, Path folder) {
        return new Fixture(name, GameTestKit.readNbt(folder.resolve(STRUCTURE)), read(folder.resolve(DESCRIBED)));
    }

    /**
     * Every frozen fixture this version can load: a release's, of a node, saved by a Minecraft version no newer than
     * this one. The folder they are frozen in must be there, though it holds none before the first release.
     */
    private static List<Fixture> frozen() {
        Path root = Path.of(property(FROZEN));
        check(Files.isDirectory(root), "the save fixtures' folder is not at " + root);
        try (Stream<Path> found = Files.walk(root)) {
            return found.filter(folder -> Files.isRegularFile(folder.resolve(DESCRIBED))).sorted()
                .map(folder -> fromFiles(root.relativize(folder).toString(), folder))
                .filter(fixture -> fixture.described().get("dataVersion").getAsInt() <= GameTestKit.dataVersion())
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("could not list the save fixtures in " + root, e);
        }
    }

    private static JsonObject read(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException("could not read " + file, e);
        }
    }

    private static String property(String name) {
        String value = System.getProperty(name);
        check(value != null, "the build sets no " + name + " for the GameTests");
        return value;
    }
}
