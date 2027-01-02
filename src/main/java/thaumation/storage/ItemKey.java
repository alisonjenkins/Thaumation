package thaumation.storage;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One kind of item: the item and its components, without a count. */
public final class ItemKey {
    private final ItemStack stack;
    private final int hash;

    private ItemKey(ItemStack single) {
        this.stack = single;
        this.hash = ItemStack.hashItemAndComponents(single);
    }

    public static ItemKey of(ItemStack stack) {
        return new ItemKey(stack.copyWithCount(1));
    }

    /** A fresh stack that the caller may change. */
    public ItemStack toStack(int count) {
        return stack.copyWithCount(count);
    }

    public Item item() {
        return stack.getItem();
    }

    public int maxStackSize() {
        return stack.getMaxStackSize();
    }

    ItemStack shared() {
        return stack;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ItemKey k && k.hash == hash && ItemStack.isSameItemSameComponents(k.stack, stack);
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
