package dev.neonart;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * Neon Art's own creative menu tab, the same on every loader: titled Neon Art, it lists every item stack the mod lists,
 * in the order they were listed, the first as its icon. Each loader's platform makes the tab's builder its own way and
 * registers the tab under {@link #NAME}.
 */
public final class NeonArtTab {
    /** The tab's name under the mod's id. */
    public static final String NAME = NeonArt.MOD_ID;

    private final List<Supplier<ItemStack>> listed = new ArrayList<>();

    /** Lists an item stack in the tab, after those listed before it. */
    public void list(Supplier<ItemStack> stack) {
        listed.add(stack);
    }

    /** The tab, made from a loader's builder. */
    public CreativeModeTab build(CreativeModeTab.Builder builder) {
        return builder.title(Component.translatable("itemGroup." + NeonArt.MOD_ID)).icon(this::icon)
            .displayItems((parameters, output) -> listed.forEach(stack -> output.accept(stack.get()))).build();
    }

    /** The first stack listed, or nothing before any is. */
    private ItemStack icon() {
        return listed.isEmpty() ? ItemStack.EMPTY : listed.get(0).get();
    }
}
