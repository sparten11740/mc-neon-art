package dev.neonart.sign;

import dev.neonart.NeonArt;
import dev.neonart.Platform;
import dev.neonart.design.DesignCodecs;
import dev.neonart.design.rules.Design;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.1 {
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.component.CustomData;
//?} else {
/*import com.google.common.collect.MapMaker;
import java.util.Map;
import java.util.Optional;
*///?}

/**
 * The design an item carries: as its {@code neonart:design} component, or on 1.20.1, whose items have none, in its tag
 * under that name. An item from a world last saved by 1.20.1 comes with its tag as custom data, so a design found there
 * is the item's too, until the item is next in a player's inventory, where it becomes the component ({@link #kept}).
 */
public final class SignDesigns {
    /** The component's name, and the key in an item's tag on 1.20.1: saved with worlds, so never to change. */
    private static final String NAME = "design";
    private static final String KEY = NeonArt.MOD_ID + ":" + NAME;

    //? if >=1.21.1 {
    private static Supplier<DataComponentType<Design>> component;
    //?} else {
    /*// The design each tag holds, or none where it does not read, as it is asked for every frame: by the tag itself,
    // as a stack changed holds another.
    private static final Map<Tag, Optional<Design>> READ = new MapMaker().weakKeys().makeMap();
    *///?}

    private SignDesigns() {
    }

    /** Registers the component, where items have them. */
    static void register(Platform platform) {
        //? if >=1.21.1 {
        component = platform.register(BuiltInRegistries.DATA_COMPONENT_TYPE, NAME,
            () -> DataComponentType.<Design>builder().persistent(DesignCodecs.CODEC)
                .networkSynchronized(DesignCodecs.STREAM_CODEC).build());
        //?}
    }

    /** Whether an item carries a design. */
    public static boolean carried(ItemStack stack) {
        return of(stack) != null;
    }

    /** The design an item carries, or none. */
    @Nullable
    public static Design of(ItemStack stack) {
        //? if >=1.21.1 {
        Design design = stack.get(component.get());
        return design != null ? design : read(upgraded(stack));
        //?} else {
        /*CompoundTag tag = stack.getTag();
        Tag held = tag == null ? null : tag.get(KEY);
        return held == null ? null : READ.computeIfAbsent(held, unread -> Optional.ofNullable(read(unread)))
            .orElse(null);
        *///?}
    }

    /** Has an item carry a design, in place of any it carried. */
    public static void set(ItemStack stack, Design design) {
        //? if >=1.21.1 {
        stack.set(component.get(), design);
        //?} else
        /*stack.getOrCreateTag().put(KEY, DesignCodecs.tag(design));*/
    }

    // The design a tag holds as saved, or none where it holds none or it does not read.
    @Nullable
    private static Design read(@Nullable Tag saved) {
        return saved == null ? null : DesignCodecs.CODEC.parse(NbtOps.INSTANCE, saved).result().orElse(null);
    }

    //? if >=1.21.1 {
    /** The component an item carries its design in. */
    static DataComponentType<Design> component() {
        return component.get();
    }

    /** An item in a player's inventory: a design it still has from 1.20.1 becomes its component. */
    static void kept(ItemStack stack) {
        Design design = stack.has(component.get()) ? null : read(upgraded(stack));
        if (design != null) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
            set(stack, design);
        }
    }

    // The design an item has from 1.20.1, as saved, or none.
    @Nullable
    private static Tag upgraded(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? null : data.copyTag();
        return tag == null ? null : tag.get(KEY);
    }
    //?}
}
