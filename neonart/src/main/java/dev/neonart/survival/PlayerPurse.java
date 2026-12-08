package dev.neonart.survival;

import dev.neonart.mc.Mc;
import dev.neonart.survival.rules.Payment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A player's inventory as a {@link Payment.Purse}, by item name: the one place a bill's items are counted and taken,
 * so the designer's bill on the client and the server taking it count alike, on inventories that may differ a moment
 * as the client's catches up (a drawing the server then turns down is kept for the player). Every slot of the
 * inventory counts and pays alike, the off hand's among them. A client only counts; taking, putting away and dropping
 * are the server's. A name that is no item's puts away and drops nothing.
 */
public final class PlayerPurse implements Payment.Purse {
    private final Player player;

    /** A player's inventory, as it is when asked. */
    public PlayerPurse(Player player) {
        this.player = player;
    }

    @Override
    public int count(String item) {
        Item wanted = Mc.item(item);
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            count += !stack.isEmpty() && stack.is(wanted) ? stack.getCount() : 0;
        }
        return count;
    }

    @Override
    public void take(String item, int count) {
        Item wanted = Mc.item(item);
        Inventory inventory = player.getInventory();
        int left = count;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(wanted)) {
                int taken = Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
        inventory.setChanged();
    }

    @Override
    public int put(String item, int count) {
        Item wanted = Mc.item(item);
        if (wanted == Items.AIR) {
            return count;
        }
        int left = count;
        while (left > 0) {
            ItemStack stack = new ItemStack(wanted);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            int putting = stack.getCount();
            player.getInventory().add(stack);
            left -= putting - stack.getCount();
            if (!stack.isEmpty()) {
                break;
            }
        }
        return left;
    }

    @Override
    public void drop(String item, int count) {
        Item wanted = Mc.item(item);
        if (wanted == Items.AIR) {
            return;
        }
        int left = count;
        while (left > 0) {
            ItemStack stack = new ItemStack(wanted);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            // Given with no room for it: dropped at the player's feet, as /give drops.
            Mc.give(player, stack);
        }
    }
}
