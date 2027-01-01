package thaumation.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;
import thaumation.block.EssentiaEngineBlock;

/** What hoppers and golems see: one way in, which shares ingredients out evenly, and the finished items. */
public record EngineHandler(EssentiaEngineBlockEntity engine) implements IItemHandler {
    @Nullable
    public static IItemHandler at(Level level, BlockPos pos, BlockState state) {
        EssentiaEngineBlockEntity engine = EssentiaEngineBlock.engine(level, pos, state);
        return engine == null ? null : engine.handler();
    }

    private static final int IN = 0;

    @Override
    public int getSlots() {
        return 1 + engine.results.getContainerSize();
    }

    /** The way in always looks empty, as nothing that has gone in may be taken back out. */
    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == IN ? ItemStack.EMPTY : engine.results.getItem(slot - 1);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return slot == IN ? engine.insert(stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot == IN || amount <= 0) {
            return ItemStack.EMPTY;
        }
        return simulate ? engine.results.getItem(slot - 1).copyWithCount(Math.min(amount, engine.results.getItem(slot - 1).getCount()))
                : engine.results.removeItem(slot - 1, amount);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == IN && engine.takes(stack);
    }
}
