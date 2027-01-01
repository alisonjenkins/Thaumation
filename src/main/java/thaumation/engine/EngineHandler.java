package thaumation.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;
import thaumation.block.EssentiaEngineBlock;

/** What hoppers and golems see: one way in, the finished items, and what has gone in, which they may only look at. */
public record EngineHandler(EssentiaEngineBlockEntity engine) implements IItemHandler {
    @Nullable
    public static IItemHandler at(Level level, BlockPos pos, BlockState state) {
        EssentiaEngineBlockEntity engine = EssentiaEngineBlock.engine(level, pos, state);
        return engine == null ? null : engine.handler();
    }

    private static final int IN = 0;
    private static final int RESULTS = 1;
    private static final int INSIDE = RESULTS + EssentiaEngineBlockEntity.CELLS;
    private static final int CRYSTALS = INSIDE + EssentiaEngineBlockEntity.CELLS;

    @Override
    public int getSlots() {
        return CRYSTALS + EssentiaEngineBlockEntity.CRYSTALS;
    }

    /** The way in always looks empty, as it takes all kinds at once. */
    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == IN ? ItemStack.EMPTY : slot < INSIDE ? engine.results.getItem(slot - RESULTS)
                : slot < CRYSTALS ? engine.cells.getItem(slot - INSIDE) : engine.crystals.getItem(slot - CRYSTALS);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return slot == IN ? engine.insert(stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot < RESULTS || slot >= INSIDE || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack there = engine.results.getItem(slot - RESULTS);
        return simulate ? there.copyWithCount(Math.min(amount, there.getCount())) : engine.results.removeItem(slot - RESULTS, amount);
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
