package thaumation.client.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Thaumation;
import thaumation.menu.LayOutPayload;
import thaumation.menu.Layout;
import thaumation.menu.ZephyrMenu;

/** Lets JEI ask a Zephyr to lay out a recipe. The server does the choosing and the moving. */
record ZephyrRecipes(IRecipeTransferHandlerHelper helper) implements IRecipeTransferHandler<ZephyrMenu, RecipeHolder<CraftingRecipe>> {
    @Override
    public Class<? extends ZephyrMenu> getContainerClass() {
        return ZephyrMenu.class;
    }

    @Override
    public Optional<MenuType<ZephyrMenu>> getMenuType() {
        return Optional.of(Thaumation.ZEPHYR_MENU.get());
    }

    @Override
    public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    /** One of each is enough for a whole stack, as the Zephyr fills the emptied places again. */
    @Nullable
    @Override
    public IRecipeTransferError transferRecipe(ZephyrMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView slots,
            Player player, boolean maxTransfer, boolean doTransfer) {
        Layout layout = menu.plan(recipe.id());
        if (!layout.known()) {
            return helper.createUserErrorWithTooltip(Component.translatable("message.thaumation.zephyr.unknown_recipe"));
        }
        if (!layout.complete()) {
            return helper.createUserErrorForMissingSlots(Component.translatable("message.thaumation.zephyr.missing"),
                    missing(layout, recipe, slots.getSlotViews(RecipeIngredientRole.INPUT)));
        }
        if (doTransfer) {
            PacketDistributor.sendToServer(new LayOutPayload(menu.containerId, recipe.id()));
        }
        return null;
    }

    private List<IRecipeSlotView> missing(Layout layout, RecipeHolder<CraftingRecipe> recipe, List<IRecipeSlotView> views) {
        List<Ingredient> left = new ArrayList<>(layout.missing());
        List<IRecipeSlotView> missing = new ArrayList<>();
        helper.getGuiSlotIndexToIngredientMap(recipe).forEach((index, ingredient) -> {
            if (index < views.size() && left.remove(ingredient)) {
                missing.add(views.get(index));
            }
        });
        return missing;
    }
}
