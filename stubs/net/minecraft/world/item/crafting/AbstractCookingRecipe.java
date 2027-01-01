package net.minecraft.world.item.crafting;

public abstract class AbstractCookingRecipe implements net.minecraft.world.item.crafting.Recipe<net.minecraft.world.item.crafting.SingleRecipeInput> {
    public boolean canCraftInDimensions(int a0, int a1) { throw new AssertionError(); }
    public boolean matches(net.minecraft.world.item.crafting.SingleRecipeInput a0, net.minecraft.world.level.Level a1) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack assemble(net.minecraft.world.item.crafting.SingleRecipeInput a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getResultItem(net.minecraft.core.HolderLookup.Provider a0) { throw new AssertionError(); }
    public net.minecraft.world.item.crafting.RecipeType<?> getType() { throw new AssertionError(); }
}
