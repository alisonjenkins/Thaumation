package net.minecraft.world.item.crafting;

public interface CraftingRecipe extends net.minecraft.world.item.crafting.Recipe<net.minecraft.world.item.crafting.CraftingInput> {
    default public net.minecraft.world.item.crafting.RecipeType<?> getType() { throw new AssertionError(); }
}
