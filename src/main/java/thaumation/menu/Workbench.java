package thaumation.menu;

import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import thaumation.zephyr.Breeze;

/** An ordinary crafting grid whose emptied places a breeze fills again. */
final class Workbench {
    static final int WIDTH = 3;

    final TransientCraftingContainer grid;
    final ResultContainer result = new ResultContainer();
    private final Player player;
    /** Null on the client. */
    @Nullable
    private final Breeze breeze;
    private boolean arranging;

    Workbench(SearchMenu menu, Player player, @Nullable Breeze breeze) {
        this.grid = new TransientCraftingContainer(menu, WIDTH, WIDTH);
        this.player = player;
        this.breeze = breeze;
    }

    ResultSlot resultSlot(int x, int y) {
        return new ResultSlot(player, grid, result, 0, x, y) {
            @Override
            public void onTake(Player taker, ItemStack made) {
                arrange(() -> {
                    NonNullList<ItemStack> before = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
                    for (int i = 0; i < before.size(); i++) {
                        before.set(i, grid.getItem(i).copy());
                    }
                    super.onTake(taker, made);
                    refill(before);
                });
            }
        };
    }

    private void refill(NonNullList<ItemStack> before) {
        for (int i = 0; breeze != null && i < before.size(); i++) {
            if (!before.get(i).isEmpty() && grid.getItem(i).isEmpty()) {
                grid.setItem(i, breeze.fetch(before.get(i), 1, false));
            }
        }
    }

    /** Works out the result once, after all of the change. */
    void arrange(Runnable change) {
        arranging = true;
        try {
            change.run();
        } finally {
            arranging = false;
        }
        changed();
    }

    void changed() {
        if (!arranging && player instanceof ServerPlayer server) {
            result.setItem(0, makes(server));
        }
    }

    private ItemStack makes(ServerPlayer server) {
        CraftingInput input = grid.asCraftInput();
        RecipeHolder<CraftingRecipe> recipe = server.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, server.level()).orElse(null);
        if (recipe == null || !result.setRecipeUsed(server.level(), server, recipe)) {
            return ItemStack.EMPTY;
        }
        ItemStack made = recipe.value().assemble(input, server.registryAccess());
        return made.isItemEnabled(server.level().enabledFeatures()) ? made : ItemStack.EMPTY;
    }
}
