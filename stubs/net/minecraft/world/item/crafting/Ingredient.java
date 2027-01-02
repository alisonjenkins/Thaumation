package net.minecraft.world.item.crafting;

public final class Ingredient implements java.util.function.Predicate<net.minecraft.world.item.ItemStack> {
    public boolean isEmpty() { throw new AssertionError(); }
    public boolean test(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack[] getItems() { throw new AssertionError(); }
    public static net.minecraft.world.item.crafting.Ingredient EMPTY;
}
