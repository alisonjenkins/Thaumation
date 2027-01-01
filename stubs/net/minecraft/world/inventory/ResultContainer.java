package net.minecraft.world.inventory;

public class ResultContainer implements net.minecraft.world.Container, net.minecraft.world.inventory.RecipeCraftingHolder {
    public ResultContainer() { }
    public void clearContent() { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
    public void setItem(int a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
}
