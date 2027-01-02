package net.minecraft.world.inventory;

public class ResultContainer implements net.minecraft.world.Container, net.minecraft.world.inventory.RecipeCraftingHolder {
    public ResultContainer() { }
    public int getContainerSize() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getItem(int a0) { throw new AssertionError(); }
    public void clearContent() { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
    public void setItem(int a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
}
