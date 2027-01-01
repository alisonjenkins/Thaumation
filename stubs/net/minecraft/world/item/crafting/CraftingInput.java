package net.minecraft.world.item.crafting;

public class CraftingInput implements net.minecraft.world.item.crafting.RecipeInput {
    public boolean isEmpty() { throw new AssertionError(); }
    public int height() { throw new AssertionError(); }
    public int ingredientCount() { throw new AssertionError(); }
    public int size() { throw new AssertionError(); }
    public int width() { throw new AssertionError(); }
    public java.util.List<net.minecraft.world.item.ItemStack> items() { throw new AssertionError(); }
    public net.minecraft.world.entity.player.StackedContents stackedContents() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getItem(int a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getItem(int a0, int a1) { throw new AssertionError(); }
    public static net.minecraft.world.item.crafting.CraftingInput of(int a0, int a1, java.util.List<net.minecraft.world.item.ItemStack> a2) { throw new AssertionError(); }
    public static net.minecraft.world.item.crafting.CraftingInput.Positioned ofPositioned(int a0, int a1, java.util.List<net.minecraft.world.item.ItemStack> a2) { throw new AssertionError(); }
    public static final class Positioned {
        public final boolean equals(java.lang.Object a0) { throw new AssertionError(); }
        public final int hashCode() { throw new AssertionError(); }
        public final java.lang.String toString() { throw new AssertionError(); }
        public int left() { throw new AssertionError(); }
        public int top() { throw new AssertionError(); }
        public net.minecraft.world.item.crafting.CraftingInput input() { throw new AssertionError(); }
    }
}
