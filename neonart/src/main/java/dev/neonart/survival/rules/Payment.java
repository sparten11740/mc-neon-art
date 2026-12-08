package dev.neonart.survival.rules;

import java.util.Map;

/**
 * Paying an edit's bill (docs/backlog/20-paying-for-signs.md) from what a player carries: all of what it takes or
 * nothing, and what it gives back put away, any that finds no room dropped where the player stands.
 */
public final class Payment {
    private Payment() {
    }

    /** What a bill is paid from and given back into, by item name: a player's inventory, on the server. */
    public interface Purse {
        /** How many of an item it holds. */
        int count(String item);

        /** Takes as many of an item as it holds or fewer. */
        void take(String item, int count);

        /** Puts as many of an item away as there is room for; how many found none. */
        int put(String item, int count);

        /** Drops as many of an item where the player stands. */
        void drop(String item, int count);
    }

    /**
     * Pays a bill from a purse: where it lacks some of what the bill takes, nothing changes hands and what it lacks is
     * the answer; otherwise what the bill takes is taken, what it gives back is put away or dropped, and the answer is
     * {@link Bill#NONE}.
     */
    public static Bill pay(Bill bill, Purse purse) {
        Bill lacking = bill.lacking(purse::count);
        if (!lacking.isEmpty()) {
            return lacking;
        }
        for (Map.Entry<String, Integer> paid : bill.paid().items().entrySet()) {
            purse.take(paid.getKey(), paid.getValue());
        }
        for (Map.Entry<String, Integer> back : bill.returned().items().entrySet()) {
            int left = purse.put(back.getKey(), back.getValue());
            if (left > 0) {
                purse.drop(back.getKey(), left);
            }
        }
        return Bill.NONE;
    }
}
