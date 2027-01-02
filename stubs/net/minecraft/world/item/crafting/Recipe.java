package net.minecraft.world.item.crafting;

public interface Recipe<T extends net.minecraft.world.item.crafting.RecipeInput> {
    default public boolean isSpecial() { throw new AssertionError(); }
    default public boolean showNotification() { throw new AssertionError(); }
    default public net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> getRemainingItems(T a0) { throw new AssertionError(); }
    default public net.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> getIngredients() { throw new AssertionError(); }
    public abstract boolean canCraftInDimensions(int a0, int a1);
    public abstract boolean matches(T a0, net.minecraft.world.level.Level a1);
    public abstract net.minecraft.world.item.ItemStack assemble(T a0, net.minecraft.core.HolderLookup.Provider a1);
    public abstract net.minecraft.world.item.ItemStack getResultItem(net.minecraft.core.HolderLookup.Provider a0);
    public abstract net.minecraft.world.item.crafting.RecipeSerializer<?> getSerializer();
    public abstract net.minecraft.world.item.crafting.RecipeType<?> getType();
}
