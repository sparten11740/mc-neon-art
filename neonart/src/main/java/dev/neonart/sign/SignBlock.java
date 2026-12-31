package dev.neonart.sign;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.LitHours;
import dev.neonart.design.rules.Switching;
import dev.neonart.effects.SignBuzz;
import dev.neonart.light.SignLights;
import dev.neonart.mc.Mc;
import dev.neonart.net.DesignPackets;
import dev.neonart.sign.rules.Mount;
import dev.neonart.sign.rules.Mount.Hold;
import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import dev.neonart.sign.rules.SignCells.Side;
import dev.neonart.sign.rules.Slab;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
//? if neoforge || forge {
import net.minecraft.world.entity.Mob;
//?}
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A cell of a neon sign: one block of its grid, the same on every Minecraft version. Its state holds the way the sign
 * faces and the plane it lies in ({@link Lie}), its place in the sign ({@link #COL} across, {@link #ROW} up, from the
 * lower left as seen from the front), whether the sign goes on to its right and above it, whether tubes run through it,
 * which lights it while the sign is switched on, whether it is, and whether it holds water. The cell at 0, 0, the
 * anchor, holds the sign's {@link SignBlockEntity}, its design; every other cell finds it by its place.
 *
 * <p>A redstone signal at any cell counts for the whole sign, as its design answers it ({@link Switching}): told a
 * block beside it changed, a cell has its sign worked out afresh ({@link #repower}), at once, so the sign follows the
 * signal within the tick.
 *
 * <p>A sign goes the one way: whenever a block beside a cell changes, the cell checks that what holds it stands and
 * that a neighbor its state puts in the sign is still that cell ({@link #stays}); failing either, it goes, and its
 * neighbors in turn. What holds a cell is its sign's mount's ({@link Mount#hold}): the wall behind every cell of a sign
 * on a wall, the pane behind or before every cell of one against panes, or for a free sign the wall beside its
 * bracket's column, the blocks over its chains or the block under its post or base, its other cells held by their
 * neighbors. A cell knows its neighbors from its own state, never from the anchor, and asks the anchor only how the
 * sign is held, keeping where the anchor is not there or not loaded to say, so a sign built in any order (a structure
 * places its anchor last, and loads its design after) or straddling an unloaded chunk stands. Only the anchor drops
 * anything, by its loot table, the item carrying its design. Each version's {@code NeonSignBlock} adds the overrides
 * whose signatures are that version's own, handing the work here.
 */
public abstract class SignBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    /** The way the sign faces, toward the player who placed it. */
    public static final Property<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The plane the sign lies in: upright, or flat on a floor or under a ceiling. */
    public static final EnumProperty<Plane> PLANE = EnumProperty.create("plane", Plane.class);
    /** The cell's place across the sign, from its left as seen from the front. */
    public static final IntegerProperty COL = IntegerProperty.create("col", 0, 7);
    /** The cell's place up the sign, from its bottom. */
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 5);
    /** Whether the sign goes on to the cell's right, as seen from the front. */
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    /** Whether the sign goes on above the cell. */
    public static final BooleanProperty UP = BooleanProperty.create("up");
    /** Whether tubes run through the cell, which gives it light while the sign is on. */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    /** Whether the sign is switched on, as its design answers redstone: the same in each of its cells. */
    public static final BooleanProperty ON = BooleanProperty.create("on");
    /** Whether it holds water, hung in water or with water poured on it. */
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** A cell's outline, by its sign's mount and the way its front faces ({@link Lie#out}): the mount's slab. */
    private static final Map<Mount, Map<Direction, VoxelShape>> SHAPES = shapes();

    protected SignBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PLANE, Plane.UPRIGHT)
            .setValue(COL, 0).setValue(ROW, 0).setValue(RIGHT, false).setValue(UP, false).setValue(LIT, false)
            .setValue(ON, true).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PLANE, COL, ROW, RIGHT, UP, LIT, ON, WATERLOGGED);
    }

    /** How a cell's sign lies: the way it faces and its plane. */
    public static Lie lieOf(BlockState state) {
        return new Lie(state.getValue(FACING), state.getValue(PLANE));
    }

    /** A cell's place in its sign. */
    public static Cell cellOf(BlockState state) {
        return new Cell(state.getValue(COL), state.getValue(ROW));
    }

    /** Whether a cell is its sign's anchor, the one holding the design. */
    public static boolean isAnchor(BlockState state) {
        return state.getValue(COL) == 0 && state.getValue(ROW) == 0;
    }

    /** Where a sign's cell is, from its anchor ({@link SignSpace#cellPos}). */
    public static BlockPos cellPos(BlockPos anchor, Lie lie, Cell cell) {
        return SignSpace.cellPos(anchor, lie, cell);
    }

    /** Where a cell's anchor is ({@link SignSpace#anchorOf}). */
    public static BlockPos anchorOf(BlockState state, BlockPos pos) {
        return SignSpace.anchorOf(pos, lieOf(state), cellOf(state));
    }

    /** The design a cell's anchor holds, or nothing where its anchor is gone or holds none. */
    @Nullable
    public static Design designAt(BlockGetter level, BlockState state, BlockPos pos) {
        return level.getBlockEntity(anchorOf(state, pos)) instanceof SignBlockEntity anchor ? anchor.design() : null;
    }

    /** The anchor holds the sign's block entity; every other cell finds it by its place. */
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isAnchor(state) ? Signs.blockEntityType().create(pos, state) : null;
    }

    /**
     * On a client, the anchor's block entity ticks, to cast the sign's light where a light renderer is installed
     * ({@link SignLights}) and to buzz where a tube flickers ({@link SignBuzz}); on the server, to switch a sign lit
     * through some hours of the day on or off as the hour comes ({@link #serverTick}).
     */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
        BlockEntityType<T> type) {
        if (type != Signs.blockEntityType()) {
            return null;
        }
        if (!level.isClientSide()) {
            return (tickLevel, pos, tickState, sign) -> serverTick(tickLevel, pos, (SignBlockEntity) sign);
        }
        return (tickLevel, pos, tickState, sign) -> clientTick((SignBlockEntity) sign);
    }

    /**
     * A sign's server tick: once a second, each sign on its own tick of it ({@link LitHours#checkedOn}), a sign lit
     * through some hours of the day looks at the time, and where that has taken it into or out of its hours since it
     * last looked, or it never had, it is worked out afresh ({@link #repower}): it switches within a second of the
     * hour, the time set or a night slept through as much as passing. Redstone and a new design switch it as they come.
     */
    private static void serverTick(Level level, BlockPos pos, SignBlockEntity sign) {
        if (!LitHours.checkedOn(level.getGameTime(), pos.asLong())) {
            return;
        }
        Design design = sign.design();
        if (design != null && !design.litHours().allDay() && sign.hoursTurned(litNow(level, design.litHours()))) {
            repower(level, pos);
        }
    }

    // A sign's client tick: its light cast where a light renderer is installed, and flicker's buzz.
    private static void clientTick(SignBlockEntity sign) {
        if (SignLights.casts()) {
            SignLights.tick(sign);
        }
        SignBuzz.tick(sign);
    }

    /** Held where its sign's mount holds it, or by its neighbors alone ({@link #holdOf}). */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Hold hold = holdOf(level, state, pos);
        return hold == null || holds(level, pos, SignSpace.toward(lieOf(state), hold), hold);
    }

    /**
     * Where a cell is held from by its sign's mount, seen from the sign's front ({@link Mount#hold}); none where its
     * neighbors hold it, or where its anchor is not there, not loaded or holds no design yet to say how the sign is
     * held, as while a structure places it.
     */
    @Nullable
    private static Hold holdOf(LevelReader level, BlockState state, BlockPos pos) {
        BlockPos anchor = anchorOf(state, pos);
        if (!level.hasChunkAt(anchor) || !(level.getBlockEntity(anchor) instanceof SignBlockEntity sign)
            || sign.design() == null) {
            return null;
        }
        return sign.mount().hold(cellOf(state), sign.design().width(), sign.design().height());
    }

    /**
     * Whether the block the way given from a cell holds it as a hold asks: by a solid face toward the cell for a wall,
     * by the middle of one for the block over or under it, as a hanging sign or a torch is held, or as a pane running
     * across the cell.
     */
    static boolean holds(LevelReader level, BlockPos cell, Direction toward, Hold hold) {
        BlockPos support = cell.relative(toward);
        Direction side = toward.getOpposite();
        return switch (hold) {
            case BEHIND, LEFT, RIGHT -> level.getBlockState(support).isFaceSturdy(level, support, side);
            case ABOVE, BELOW -> Block.canSupportCenter(level, support, side);
            case PANE_BEHIND, PANE_BEFORE -> Panes.across(level.getBlockState(support), side);
        };
    }

    /**
     * Whether a cell stays, told the block beside it the way given changed: what holds it still does, where that is
     * what changed; else, where its state puts a neighbor of the sign that way, that neighbor is still that cell, the
     * same way, at the place next to its own (its light, whether it is on and its water being no matter). Any other
     * change beside it, before or behind it is no matter.
     */
    protected boolean stays(BlockState state, LevelReader level, BlockPos pos, Direction toward, BlockState there) {
        Lie lie = lieOf(state);
        Hold hold = holdOf(level, state, pos);
        if (hold != null && toward == SignSpace.toward(lie, hold)) {
            return holds(level, pos, toward, hold);
        }
        Side side = sideOf(lie, toward);
        if (side == null || !goesOn(state, side)) {
            return true;
        }
        return there.getBlock() instanceof SignBlock && lieOf(there).equals(lie)
            && cellOf(there).equals(cellOf(state).beside(side));
    }

    /** Whether a cell's sign goes on past it on a side, by its own state. */
    private static boolean goesOn(BlockState state, Side side) {
        return switch (side) {
            case LEFT -> state.getValue(COL) > 0;
            case DOWN -> state.getValue(ROW) > 0;
            case RIGHT -> state.getValue(RIGHT);
            case UP -> state.getValue(UP);
        };
    }

    /** A cell of a sign of a size, lying one way, its light, whether it is on and its water as given. */
    public BlockState cell(Lie lie, Cell cell, int width, int height, boolean lit, boolean on, boolean water) {
        return defaultBlockState().setValue(FACING, lie.facing()).setValue(PLANE, lie.plane())
            .setValue(COL, cell.col()).setValue(ROW, cell.row())
            .setValue(RIGHT, SignCells.inSign(cell, Side.RIGHT, width, height))
            .setValue(UP, SignCells.inSign(cell, Side.UP, width, height)).setValue(LIT, lit).setValue(ON, on)
            .setValue(WATERLOGGED, water);
    }

    /**
     * Whether a sign of a design hung from an anchor, lying one way, is switched on now: within the hours of the day
     * its design is lit, in a level whose day goes round, and as its design answers a redstone signal at any of its
     * cells, the signal not looked for where the design always lights. A cell in a chunk not loaded counts as
     * unpowered, so working it out loads no chunk.
     */
    public static boolean switchedOn(Level level, BlockPos anchor, Lie lie, Design design) {
        Switching switching = design.switching();
        return litNow(level, design.litHours())
            && switching.on(switching != Switching.ALWAYS_ON && powered(level, anchor, lie, design));
    }

    /** Whether a level's time of day lies within hours a sign is lit, as {@link LitHours#litIn} tells. */
    static boolean litNow(Level level, LitHours hours) {
        return hours.litIn(dayGoesRound(level), dayTime(level));
    }

    /**
     * Whether a level's day goes round: not where its time stands still, as the Nether's and the End's do, nor, from
     * 26.1, where it has no clock to keep its time, as a data pack's level may not.
     */
    public static boolean dayGoesRound(Level level) {
        //? if >=26.1 {
        /*return !level.dimensionType().hasFixedTime() && level.dimensionType().defaultClock().isPresent();
        *///?} else
        return !level.dimensionType().hasFixedTime();
    }

    /** A level's time of day in the game's ticks: from 26.1, its own clock's, as each kind of level has its clock. */
    public static long dayTime(Level level) {
        //? if >=26.1 {
        /*return level.getDefaultClockTime();
        *///?} else
        return level.getDayTime();
    }

    // Whether a redstone signal reaches any loaded cell of a sign of a design hung from an anchor.
    private static boolean powered(Level level, BlockPos anchor, Lie lie, Design design) {
        for (Cell cell : SignCells.cells(design.width(), design.height())) {
            BlockPos at = cellPos(anchor, lie, cell);
            if (level.isLoaded(at) && level.hasNeighborSignal(at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Works out afresh whether a hung sign is switched on ({@link #switchedOn}), and sets each of its loaded cells so,
     * sent to the clients with no neighbor's neighborChanged called, as a redstone lamp sets itself: nothing beside a
     * cell hangs on whether it is on. Nothing for an anchor not loaded, so no chunk is loaded for it, or one that holds
     * no design yet, as a structure's does before its data loads.
     */
    public static void repower(Level level, BlockPos anchor) {
        if (!level.isLoaded(anchor)) {
            return;
        }
        BlockState there = level.getBlockState(anchor);
        if (!(there.getBlock() instanceof SignBlock) || !isAnchor(there)
            || !(level.getBlockEntity(anchor) instanceof SignBlockEntity sign) || sign.design() == null) {
            return;
        }
        Design design = sign.design();
        Lie lie = lieOf(there);
        boolean on = switchedOn(level, anchor, lie, design);
        for (Cell cell : SignCells.cells(design.width(), design.height())) {
            BlockPos at = cellPos(anchor, lie, cell);
            BlockState state = level.isLoaded(at) ? level.getBlockState(at) : null;
            if (state != null && state.getBlock() instanceof SignBlock && cellOf(state).equals(cell)
                && state.getValue(ON) != on) {
                level.setBlock(at, state.setValue(ON, on), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Told on the server that a block beside a cell changed: its sign worked out afresh, as the redstone signal there
     * may have. Each version's {@code NeonSignBlock} hands its own neighborChanged here.
     */
    protected void neighborChanged(BlockState state, Level level, BlockPos pos) {
        if (!level.isClientSide()) {
            repower(level, anchorOf(state, pos));
        }
    }

    /** The side of a cell a direction leads to, as seen from the front of a sign lying one way; none for its front. */
    @Nullable
    private static Side sideOf(Lie lie, Direction toward) {
        if (toward == lie.up()) {
            return Side.UP;
        }
        if (toward == lie.up().getOpposite()) {
            return Side.DOWN;
        }
        if (toward == lie.right()) {
            return Side.RIGHT;
        }
        return toward == lie.right().getOpposite() ? Side.LEFT : null;
    }

    /**
     * About to be broken by a player: in creative mode, a cell other than the anchor takes the anchor first, set to air
     * (or its water) so it drops nothing, as a door's top takes its bottom; the rest then go as cells do, broken with
     * their drops, which are none, as only the anchor's loot table drops anything. The anchor itself broken in
     * creative drops nothing of its own. A sign inside glass gives its other cells their glass back first ({@link
     * SignGlass#giveBack}). Each version's {@code NeonSignBlock} hands its own playerWillDestroy here.
     */
    protected void breaking(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && mountAt(level, state, pos) == Mount.GLASS) {
            SignGlass.giveBack(level, pos, state, player);
        } else if (!level.isClientSide() && player.isCreative() && !isAnchor(state)) {
            BlockPos anchor = anchorOf(state, pos);
            BlockState there = level.getBlockState(anchor);
            if (there.getBlock() instanceof SignBlock && isAnchor(there)) {
                level.setBlock(anchor, there.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, anchor, Block.getId(there));
            }
        }
    }

    /**
     * Used while sneaking, which the game asks of a block only with both hands empty: on the server, the designer
     * opened on the sign's design for the player, where they may change it ({@link DesignPackets#openPlaced}); on a
     * client, the hand swung, the server deciding. Used otherwise, nothing. Each version's {@code NeonSignBlock} hands
     * its own use here.
     */
    protected InteractionResult used(BlockState state, Level level, BlockPos pos, Player player) {
        if (!player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            DesignPackets.openPlaced(serverPlayer, anchorOf(state, pos));
        }
        return Mc.success(level);
    }

    /**
     * Gives a hung sign a design of its size: each of its cells lit where the design's tubes run through it, and only
     * there, its anchor holding the design, sent to the clients that see it, and the sign switched on or off as the
     * design answers the redstone signal at its cells.
     */
    public static void redesign(Level level, BlockPos anchor, Design design) {
        Lie lie = lieOf(level.getBlockState(anchor));
        Set<Cell> lit = SignCells.lit(design);
        for (Cell cell : SignCells.cells(design.width(), design.height())) {
            BlockPos at = cellPos(anchor, lie, cell);
            BlockState there = level.getBlockState(at);
            boolean tubeLit = lit.contains(cell);
            if (there.getBlock() instanceof SignBlock && cellOf(there).equals(cell) && there.getValue(LIT) != tubeLit) {
                level.setBlock(at, there.setValue(LIT, tubeLit), Block.UPDATE_ALL);
            }
        }
        if (level.getBlockEntity(anchor) instanceof SignBlockEntity sign) {
            sign.setDesign(design);
        }
        repower(level, anchor);
    }

    /** What picking a cell gives: a Neon Sign carrying its anchor's design, or a blank one where there is none. */
    protected ItemStack picked(BlockGetter level, BlockPos pos, BlockState state) {
        Design design = designAt(level, state, pos);
        return design == null ? Signs.blankStack() : Signs.stackOf(design);
    }

    /** Its cell's outline, as {@link #outline} has it for the sign's mount. */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outline(mountAt(level, state, pos), lieOf(state));
    }

    /** A cell's outline, from its block: the slab its sign's mount gives it ({@link Mount#slab}). */
    public static VoxelShape outline(Mount mount, Lie lie) {
        return SHAPES.get(mount).get(lie.out());
    }

    private static Map<Mount, Map<Direction, VoxelShape>> shapes() {
        Map<Mount, Map<Direction, VoxelShape>> shapes = new EnumMap<>(Mount.class);
        for (Mount mount : Mount.values()) {
            Map<Direction, VoxelShape> ways = new EnumMap<>(Direction.class);
            for (Direction out : Direction.values()) {
                ways.put(out, across(mount.slab(), out));
            }
            shapes.put(mount, ways);
        }
        return shapes;
    }

    // A slab across a block, its front facing a way.
    private static VoxelShape across(Slab slab, Direction out) {
        boolean ahead = out.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double from = ahead ? slab.back() : 16 - slab.front();
        double to = ahead ? slab.front() : 16 - slab.back();
        return switch (out.getAxis()) {
            case X -> Block.box(from, 0, 0, to, 16, 16);
            case Y -> Block.box(0, from, 0, 16, to, 16);
            case Z -> Block.box(0, 0, from, 16, 16, to);
        };
    }

    /** How a cell's sign is held, as its anchor says; on its wall where the anchor is not there or not loaded. */
    public static Mount mountAt(BlockGetter level, BlockState state, BlockPos pos) {
        Mount mount = knownMount(level, state, pos);
        return mount != null ? mount : Mount.WALL;
    }

    // How a cell's sign is held, as its anchor says; none where the anchor is not there or not loaded, which is never
    // loaded for it.
    private static @Nullable Mount knownMount(BlockGetter level, BlockState state, BlockPos pos) {
        BlockPos anchor = anchorOf(state, pos);
        if (level instanceof LevelReader reader && !reader.hasChunkAt(anchor)) {
            return null;
        }
        return level.getBlockEntity(anchor) instanceof SignBlockEntity sign ? sign.mount() : null;
    }

    /**
     * As solid as it shows: its outline, so players and mobs walk into a free sign and stand on one lying on a floor,
     * never through either; arrows stick in it.
     *
     * <p>The game also keeps each state's shape read once, with no level and so no mount. An upright sign's is one
     * outside its block, as against a pane: an arrow flying by asks the kept shape whether it is stuck, and would hang
     * in the air at one inside the block; and only a kept shape past the block's sides has the game ask the real one
     * about a body beside the block, as at the glass.
     */
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
        CollisionContext context) {
        boolean kept = level == EmptyBlockGetter.INSTANCE && state.getValue(PLANE) == Plane.UPRIGHT;
        return kept ? outline(Mount.ON_PANE, lieOf(state)) : getShape(state, level, pos, context);
    }

    /**
     * How mobs find their way through a cell: as through a wall for a sign standing across the block's middle, where a
     * mob walks ({@link Slab#acrossMiddle}), and where the anchor can't be read, as from the edge of the region a mob
     * searches, since the level keeps what it finds for every mob; null, as the game finds it, for one on a wall, a
     * floor, a ceiling or a pane, which leaves a mob room to pass, as a ladder or a carpet does. Each loader asks it:
     * NeoForge and Forge through the block, Fabric as its entry point registered it.
     */
    public static @Nullable PathType pathType(BlockState state, BlockGetter level, BlockPos pos) {
        Mount mount = knownMount(level, state, pos);
        return mount == null || mount.slab().acrossMiddle() ? PathType.BLOCKED : null;
    }

    /**
     * Nothing hangs on a cell or stands on it, a torch, a button or another sign: the game keeps each block's support
     * read once, with no level and so no mount, which would take a free sign's slab for one on a wall.
     */
    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    //? if neoforge || forge {
    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return pathType(state, level, pos);
    }
    //?}

    /** The water it holds, or none. */
    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : Fluids.EMPTY.defaultFluidState();
    }

    /** Turned with a structure, its cells keep their places, as they are counted from its own lower left. */
    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
