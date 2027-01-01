package net.minecraft.world.item.crafting;

public class RecipeManager extends net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener {
    public <I extends net.minecraft.world.item.crafting.RecipeInput, T extends net.minecraft.world.item.crafting.Recipe<I>> java.util.List<net.minecraft.world.item.crafting.RecipeHolder<T>> getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType<T> a0) { throw new AssertionError(); }
    public <I extends net.minecraft.world.item.crafting.RecipeInput, T extends net.minecraft.world.item.crafting.Recipe<I>> java.util.List<net.minecraft.world.item.crafting.RecipeHolder<T>> getRecipesFor(net.minecraft.world.item.crafting.RecipeType<T> a0, I a1, net.minecraft.world.level.Level a2) { throw new AssertionError(); }
    public <I extends net.minecraft.world.item.crafting.RecipeInput, T extends net.minecraft.world.item.crafting.Recipe<I>> java.util.Optional<net.minecraft.world.item.crafting.RecipeHolder<T>> getRecipeFor(net.minecraft.world.item.crafting.RecipeType<T> a0, I a1, net.minecraft.world.level.Level a2) { throw new AssertionError(); }
    public java.util.Collection<net.minecraft.world.item.crafting.RecipeHolder<?>> getRecipes() { throw new AssertionError(); }
    public java.util.Optional<net.minecraft.world.item.crafting.RecipeHolder<?>> byKey(net.minecraft.resources.ResourceLocation a0) { throw new AssertionError(); }
}
