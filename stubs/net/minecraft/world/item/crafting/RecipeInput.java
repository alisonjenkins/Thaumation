package net.minecraft.world.item.crafting;

public interface RecipeInput {
    default public boolean isEmpty() { throw new AssertionError(); }
    public abstract int size();
    public abstract net.minecraft.world.item.ItemStack getItem(int a0);
}
