package thaumation.oven;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.block.OvenPartBlock;

/** Takes what the dish needs, and shows what is inside, but gives nothing back. */
record ChimneyHandler(OvenBlockEntity oven) implements IItemHandler {
    /** Always looks empty, as it takes all kinds at once. */
    private static final int IN = 0;
    private static final int INSIDE = 1;

    @Nullable
    static IItemHandler at(Level level, BlockPos pos, BlockState state, @Nullable Direction side) {
        boolean above = state.getValue(OvenPartBlock.CELL) == Cell.CHIMNEY && (side == null || side == Direction.UP);
        OvenBlockEntity oven = above ? OvenPartBlock.oven(level, pos, state) : null;
        return oven == null ? null : oven.chimney();
    }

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
