package thaumation.client.jei;

import java.util.List;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import thaumation.Thaumation;
import thaumation.client.EddyScreen;
import thaumation.client.SearchScreen;
import thaumation.engine.EngineWork;

/** Only JEI loads this, so nothing here runs without it. */
@JeiPlugin
public final class ThaumationJei implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "recipes");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new UnmakingCategory(gui, UnmakingCategory.CRUSHING, EngineWork.PERDITIO),
                new UnmakingCategory(gui, UnmakingCategory.WASHING, EngineWork.AQUA));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        RecipeManager recipes = Minecraft.getInstance().level.getRecipeManager();
        registration.addRecipes(UnmakingCategory.CRUSHING, recipes.getAllRecipesFor(Thaumation.CRUSHING.get()));
        registration.addRecipes(UnmakingCategory.WASHING, recipes.getAllRecipesFor(Thaumation.WASHING.get()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(Thaumation.ESSENTIA_ENGINE.get(), UnmakingCategory.CRUSHING, UnmakingCategory.WASHING,
                RecipeTypes.STONECUTTING, RecipeTypes.CRAFTING);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(SearchScreen.class, new IGuiContainerHandler<SearchScreen<?>>() {
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory, SearchScreen<?> screen, double x, double y) {
                return screen.underMouse(x, y, (stack, cell) -> factory.createBuilder(stack).buildWithArea(cell));
            }

            @Override
            public List<Rect2i> getGuiExtraAreas(SearchScreen<?> screen) {
                return screen instanceof EddyScreen eddy ? eddy.beside() : List.of();
            }
        });
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new ZephyrRecipes(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }
}
