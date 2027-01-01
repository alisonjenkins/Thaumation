package thaumation.client.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.ResourceLocation;
import thaumation.Thaumation;

/** Only JEI loads this, so nothing here runs without it. */
@JeiPlugin
public final class ThaumationJei implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "recipes");
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new ZephyrRecipes(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }
}
