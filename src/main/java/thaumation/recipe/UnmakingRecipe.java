package thaumation.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import thaumation.Thaumation;

/** One item in, one kind out, written as a stonecutter's recipes are. None may give back more than went in. */
public final class UnmakingRecipe extends SingleItemRecipe {
    private UnmakingRecipe(RecipeType<?> type, RecipeSerializer<?> serializer, String group, Ingredient ingredient, ItemStack result) {
        super(type, serializer, group, ingredient, result);
    }

    public static UnmakingRecipe crushing(String group, Ingredient ingredient, ItemStack result) {
        return new UnmakingRecipe(Thaumation.CRUSHING.get(), Thaumation.CRUSHING_SERIALIZER.get(), group, ingredient, result);
    }

    public static UnmakingRecipe washing(String group, Ingredient ingredient, ItemStack result) {
        return new UnmakingRecipe(Thaumation.WASHING.get(), Thaumation.WASHING_SERIALIZER.get(), group, ingredient, result);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    /** Keeps it out of the recipe book, which has no page for it. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    public static final class Serializer extends SingleItemRecipe.Serializer<UnmakingRecipe> {
        public Serializer(SingleItemRecipe.Factory<UnmakingRecipe> factory) {
            super(factory);
        }
    }
}
