package thaumation.client.jei;

import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.resources.ResourceLocation;
import thaumation.Thaumation;
import thaumation.client.SearchScreen;

/** Only JEI loads this, so nothing here runs without it. */
@JeiPlugin
public final class ThaumationJei implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "recipes");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(SearchScreen.class, new IGuiContainerHandler<SearchScreen<?>>() {
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory, SearchScreen<?> screen, double x, double y) {
                return screen.underMouse(x, y, (stack, cell) -> factory.createBuilder(stack).buildWithArea(cell));
            }
        });
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new ZephyrRecipes(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }
}
