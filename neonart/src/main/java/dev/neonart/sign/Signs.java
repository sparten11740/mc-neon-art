package dev.neonart.sign;

import dev.neonart.Platform;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import dev.neonart.examples.rules.ExampleDesigns;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * The sign feature's parts: the {@code neonart:design} data component an item carries its design in, the sign's block
 * and its block entity, and the Neon Sign item, registered through the loader's platform, the item listed in Neon Art's
 * creative tab blank and with each example design.
 */
public final class Signs {
    /** The light a cell its tubes run through gives. */
    public static final int LIGHT = 10;
    /** How long a cell takes to break by hand, as a block's strength: as glass does. */
    private static final float STRENGTH = 0.3F;
    /** How a piston finds a cell: it neither pushes nor breaks it, named so from 26.3. */
    //? if >=26.3 {
    /*private static final PushReaction IMMOVABLE = PushReaction.IMMOVEABLE;
    *///?} else
    private static final PushReaction IMMOVABLE = PushReaction.BLOCK;
    /** The name the block, its block entity and its item are registered under. */
    private static final String NAME = "neon_sign";

    private static Supplier<DataComponentType<Design>> designComponent;
    private static Supplier<NeonSignBlock> block;
    private static Supplier<BlockEntityType<NeonSignBlockEntity>> blockEntityType;
    private static Supplier<SignItem> item;

    private Signs() {
    }

    /** Registers the design component, the block, its block entity and the item, and lists the item. */
    public static void register(Platform platform) {
        designComponent = platform.register(BuiltInRegistries.DATA_COMPONENT_TYPE, "design",
            () -> DataComponentType.<Design>builder().persistent(DesignCodecs.CODEC)
                .networkSynchronized(DesignCodecs.STREAM_CODEC).build());
        block = platform.block(NAME, NeonSignBlock::new, Signs::properties);
        blockEntityType = platform.blockEntity(NAME, NeonSignBlockEntity::new, List.of(block));
        item = platform.item(NAME, NeonSignItem::new);
        platform.list(Signs::blankStack);
        ExampleDesigns.ALL.forEach(design -> platform.list(() -> stackOf(design)));
        platform.beforeBreaking((level, player, pos, state) -> mayBreakAnchor(platform, level, player, pos, state));
    }

    /**
     * Whether a player breaking a cell may break its anchor too, which goes with it and drops the sign: where the
     * player may build at the anchor and the loader, and claims hearing it, let them break it. So a sign belongs to its
     * anchor's block: it may be taken down from any of its cells wherever its anchor may be broken, and from none where
     * it may not, though cells of it lie in a claim the anchor is outside. Any other block, the anchor itself, or a
     * cell whose anchor is gone, needs nothing more.
     */
    private static boolean mayBreakAnchor(Platform platform, Level level, Player player, BlockPos pos,
        BlockState state) {
        if (!(state.getBlock() instanceof SignBlock) || SignBlock.isAnchor(state)) {
            return true;
        }
        BlockPos anchor = SignBlock.anchorOf(state, pos);
        BlockState there = level.getBlockState(anchor);
        if (!(there.getBlock() instanceof SignBlock) || !SignBlock.isAnchor(there)) {
            return true;
        }
        return level.mayInteract(player, anchor) && platform.mayBreak(level, player, anchor, there);
    }

    /** The component an item carries its design in. */
    public static DataComponentType<Design> designComponent() {
        return designComponent.get();
    }

    /** The sign's block, one for every cell. */
    public static NeonSignBlock block() {
        return block.get();
    }

    /** The anchor's block entity type. */
    public static BlockEntityType<NeonSignBlockEntity> blockEntityType() {
        return blockEntityType.get();
    }

    /** The Neon Sign item. */
    public static SignItem item() {
        return item.get();
    }

    /** A blank Neon Sign. */
    public static ItemStack blankStack() {
        return new ItemStack(item());
    }

    /** A Neon Sign carrying a design. */
    public static ItemStack stackOf(Design design) {
        ItemStack stack = blankStack();
        stack.set(designComponent(), design);
        return stack;
    }

    /**
     * A cell's properties: breaking as glass does, passed through, pistons neither pushing nor breaking it, lit where
     * tubes run through it.
     */
    private static BlockBehaviour.Properties properties() {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(MapColor.NONE)
            .strength(STRENGTH).sound(SoundType.GLASS).noOcclusion().pushReaction(IMMOVABLE)
            .lightLevel(state -> state.getValue(SignBlock.LIT) && state.getValue(SignBlock.ON) ? LIGHT : 0);
        //? if >=1.21.2 {
        /*return properties.noCollision();
        *///?} else
        return properties.noCollission();
    }
}
