package thaumation.storage;

import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** One slot per kind plus an empty one at the end. Any slot accepts any item. */
public final class StormItemHandler implements IItemHandler {
    private final StormContents contents;
    private final Supplier<HolderLookup.Provider> registries;
    private final Runnable changed;

    public StormItemHandler(StormContents contents, Supplier<HolderLookup.Provider> registries, Runnable changed) {
        this.contents = contents;
        this.registries = registries;
        this.changed = changed;
    }

    @Override
    public int getSlots() {
        return contents.vault().kinds() + 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= contents.vault().kinds()) {
            return ItemStack.EMPTY;
        }
        Vault.Entry<ItemKey> e = contents.vault().entry(slot);
        return e.key().toStack((int) Math.min(e.count(), Integer.MAX_VALUE));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        ItemStack rest = contents.insert(stack, simulate, registries.get());
        if (!simulate && rest.getCount() != stack.getCount()) {
            changed.run();
        }
        return rest;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack taken = contents.extract(slot, amount, simulate);
        if (!simulate && !taken.isEmpty()) {
            changed.run();
        }
        return taken;
    }

    @Override
    public int getSlotLimit(int slot) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }
}
