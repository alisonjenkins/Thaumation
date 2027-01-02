package thaumation.oven;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Takes what the dish needs, and shows what is inside, but gives nothing back. */
record ChimneyHandler(OvenBlockEntity oven) implements IItemHandler {
    /** Always looks empty, as it takes all kinds at once. */
    private static final int IN = 0;
    private static final int INSIDE = 1;

    @Override
    public int getSlots() {
        return INSIDE + Dish.PLACES;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == IN ? ItemStack.EMPTY : oven.inside(slot - INSIDE);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return slot == IN ? oven.insert(stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == IN && oven.takes(stack);
    }
}
