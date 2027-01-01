package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneCraftingInput;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

/** What the Engine lays out for an arcane recipe: trimmed ingredients, and the crystals beside them. */
public record EngineGrid(CraftingInput grid, AspectList availableCrystals) implements IArcaneCraftingInput {
    @Override
    public ItemStack getItem(int x, int y) {
        return grid.getItem(x, y);
    }

    @Override
    public ItemStack getItem(int index) {
        return grid.getItem(index);
    }

    @Override
    public int size() {
        return grid.size();
    }

    @Override
    public boolean isEmpty() {
        return grid.isEmpty();
    }

    @Override
    public int width() {
        return grid.width();
    }

    @Override
    public int height() {
        return grid.height();
    }

    @Override
    @Nullable
    public Player player() {
        return null;
    }

    @Override
    public int ingredientCount() {
        return grid.ingredientCount();
    }

    @Override
    public List<ItemStack> items() {
        return grid.items();
    }

    @Override
    public StackedContents stackedContents() {
        return grid.stackedContents();
    }

    @Override
    public ItemStack wandStack() {
        return ItemStack.EMPTY;
    }
}
