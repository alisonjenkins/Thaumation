package thaumation.stream;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.storage.ItemKey;

/** The space in a target that nothing on its way has been promised yet. */
final class Room {
    /** Some mods join hundreds of chests into one. */
    private static final int MAX_TRIES = 2048;

    private final IItemHandler items;
    private final int[] taken;
    private final ItemKey[] owner;
    private int tries;

    Room(IItemHandler items) {
        this.items = items;
        int slots = items.getSlots();
        taken = new int[slots];
        owner = new ItemKey[slots];
    }

    /** Sets space aside, first where the kind already lies, as {@link #insert} fills it. Returns for how many there is some. */
    int reserve(ItemKey key, int amount) {
        ItemStack one = key.toStack(1);
        int left = amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < taken.length && left > 0 && tries < MAX_TRIES; i++) {
                boolean same = key.equals(owner[i]) || owner[i] == null && holds(items, i, one);
                if (pass == 0 ? !same : same || owner[i] != null) {
                    continue;
                }
                tries++;
                int asked = taken[i] + left;
                int fits = Math.clamp(asked - items.insertItem(i, key.toStack(asked), true).getCount() - taken[i], 0, left);
                if (fits > 0) {
                    owner[i] = key;
                    taken[i] += fits;
                    left -= fits;
                }
            }
        }
        return amount - left;
    }

    /** Returns how many went in. */
    static int insert(IItemHandler items, ItemKey key, int amount) {
        ItemStack one = key.toStack(1);
        int left = amount;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < items.getSlots() && left > 0; i++) {
                if (pass == 1 || holds(items, i, one)) {
                    left = Math.clamp(items.insertItem(i, key.toStack(left), false).getCount(), 0, left);
                }
            }
        }
        return amount - left;
    }

    static int count(IItemHandler items, ItemKey key) {
        ItemStack one = key.toStack(1);
        long count = 0;
        for (int i = 0; i < items.getSlots(); i++) {
            if (holds(items, i, one)) {
                count += items.getStackInSlot(i).getCount();
            }
        }
        return (int) Math.min(count, Integer.MAX_VALUE);
    }

    private static boolean holds(IItemHandler items, int slot, ItemStack one) {
        return ItemStack.isSameItemSameComponents(items.getStackInSlot(slot), one);
    }
}
