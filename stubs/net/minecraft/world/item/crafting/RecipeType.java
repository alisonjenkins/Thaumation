package net.minecraft.world.item.crafting;

public interface RecipeType<T extends net.minecraft.world.item.crafting.Recipe<?>> {
    public static <T extends net.minecraft.world.item.crafting.Recipe<?>> net.minecraft.world.item.crafting.RecipeType<T> simple(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
    public static net.minecraft.world.item.crafting.RecipeType<net.minecraft.world.item.crafting.CraftingRecipe> CRAFTING = null;
    public static net.minecraft.world.item.crafting.RecipeType<net.minecraft.world.item.crafting.SmeltingRecipe> SMELTING = null;
    public static net.minecraft.world.item.crafting.RecipeType<net.minecraft.world.item.crafting.StonecutterRecipe> STONECUTTING = null;
}
