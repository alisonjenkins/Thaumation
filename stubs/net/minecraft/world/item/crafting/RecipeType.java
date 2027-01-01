package net.minecraft.world.item.crafting;

public interface RecipeType<T extends net.minecraft.world.item.crafting.Recipe<?>> {
    public static net.minecraft.world.item.crafting.RecipeType<net.minecraft.world.item.crafting.CraftingRecipe> CRAFTING = null;
    public static net.minecraft.world.item.crafting.RecipeType<net.minecraft.world.item.crafting.SmeltingRecipe> SMELTING = null;
}
