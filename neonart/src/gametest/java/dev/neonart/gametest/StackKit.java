package dev.neonart.gametest;

import javax.annotation.Nullable;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
//? if >=1.21.1 {
import com.mojang.serialization.Dynamic;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
//?}

/** What the GameTests ask of item stacks, whose data is components from 1.20.5 and a tag before. */
final class StackKit {
    /** The key a saved stack's data is under. */
    //? if >=1.21.1 {
    static final String DATA = "components";
    //?} else
    /*static final String DATA = "tag";*/

    //? if >=1.21.1 {
    /** The data version of 1.20.1's saves. */
    private static final int DATA_VERSION_1201 = 3465;
    //?}

    private StackKit() {
    }

    /** Whether two stacks are of one item with one data, as stacks that stack are. */
    static boolean alike(ItemStack one, ItemStack other) {
        //? if >=1.21.1 {
        return ItemStack.isSameItemSameComponents(one, other);
        //?} else
        /*return ItemStack.isSameItemSameTags(one, other);*/
    }

    /** Names a stack as an anvil does. */
    static void rename(ItemStack stack, Component name) {
        //? if >=1.21.1 {
        stack.set(DataComponents.CUSTOM_NAME, name);
        //?} else
        /*stack.setHoverName(name);*/
    }

    /** The name an anvil gave a stack, or none. */
    @Nullable
    static Component renamed(ItemStack stack) {
        //? if >=1.21.1 {
        return stack.get(DataComponents.CUSTOM_NAME);
        //?} else
        /*return stack.hasCustomHoverName() ? stack.getHoverName() : null;*/
    }

    /** A stack as a world saves it. */
    static CompoundTag saved(GameTestHelper helper, ItemStack stack) {
        //? if >=1.21.1 {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return (CompoundTag) ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        //?} else
        /*return stack.save(new CompoundTag());*/
    }

    /** A saved stack as a world loads it, empty where it does not load. */
    static ItemStack loaded(GameTestHelper helper, CompoundTag saved) {
        //? if >=1.21.1 {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.CODEC.parse(ops, saved).result().orElse(ItemStack.EMPTY);
        //?} else
        /*return ItemStack.of(saved);*/
    }

    /** A sign a 1.20.1 world saved with a tag, loaded by this version, upgraded as the game upgrades old worlds. */
    static ItemStack from1201(GameTestHelper helper, CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        saved.putString("id", "neonart:neon_sign");
        saved.putByte("Count", (byte) 1);
        saved.put("tag", tag);
        //? if >=1.21.1 {
        saved = (CompoundTag) DataFixers.getDataFixer().update(References.ITEM_STACK,
            new Dynamic<>(NbtOps.INSTANCE, saved), DATA_VERSION_1201, GameTestKit.dataVersion()).getValue();
        //?}
        return loaded(helper, saved);
    }

    /** Ticks a stack once as one in a player's inventory. */
    static void inInventory(GameTestHelper helper, ItemStack stack) {
        ServerPlayer player = GameTestKit.player(helper, GameType.CREATIVE);
        //? if >1.21.1 {
        /*stack.inventoryTick(helper.getLevel(), player, null);
        *///?} else
        stack.inventoryTick(helper.getLevel(), player, 0, false);
    }
}
