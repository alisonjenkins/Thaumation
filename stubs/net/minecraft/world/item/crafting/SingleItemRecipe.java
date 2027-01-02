package net.minecraft.world.item.crafting;

public abstract class SingleItemRecipe implements net.minecraft.world.item.crafting.Recipe<net.minecraft.world.item.crafting.SingleRecipeInput> {
    protected net.minecraft.world.item.crafting.Ingredient ingredient;
    public SingleItemRecipe(net.minecraft.world.item.crafting.RecipeType<?> a0, net.minecraft.world.item.crafting.RecipeSerializer<?> a1, java.lang.String a2, net.minecraft.world.item.crafting.Ingredient a3, net.minecraft.world.item.ItemStack a4) { }
    public boolean canCraftInDimensions(int a0, int a1) { throw new AssertionError(); }
    public net.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> getIngredients() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack assemble(net.minecraft.world.item.crafting.SingleRecipeInput a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getResultItem(net.minecraft.core.HolderLookup.Provider a0) { throw new AssertionError(); }
    public net.minecraft.world.item.crafting.RecipeSerializer<?> getSerializer() { throw new AssertionError(); }
    public net.minecraft.world.item.crafting.RecipeType<?> getType() { throw new AssertionError(); }
    public interface Factory<T extends net.minecraft.world.item.crafting.SingleItemRecipe> {
        public abstract T create(java.lang.String a0, net.minecraft.world.item.crafting.Ingredient a1, net.minecraft.world.item.ItemStack a2);
    }
    public static class Serializer<T extends net.minecraft.world.item.crafting.SingleItemRecipe> implements net.minecraft.world.item.crafting.RecipeSerializer<T> {
        protected Serializer(net.minecraft.world.item.crafting.SingleItemRecipe.Factory<T> a0) { }
        public com.mojang.serialization.MapCodec<T> codec() { throw new AssertionError(); }
        public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, T> streamCodec() { throw new AssertionError(); }
    }
}
