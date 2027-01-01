package net.minecraft.world;

public class SimpleContainer implements net.minecraft.world.Container, net.minecraft.world.inventory.StackedContentsCompatible {
    public SimpleContainer(int a0) { }
    public boolean isEmpty() { throw new AssertionError(); }
    public int getContainerSize() { throw new AssertionError(); }
    public net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> getItems() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack addItem(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getItem(int a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack removeItem(int a0, int a1) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack removeItemNoUpdate(int a0) { throw new AssertionError(); }
    public void clearContent() { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
    public void setItem(int a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
}
