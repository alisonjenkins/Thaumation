package net.minecraft.world.entity.player;

public class Inventory implements net.minecraft.world.Container, net.minecraft.world.Nameable {
    public int getContainerSize() { throw new AssertionError(); }
    public net.minecraft.world.entity.player.Player player;
    public net.minecraft.world.item.ItemStack getItem(int a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack removeItemNoUpdate(int a0) { throw new AssertionError(); }
    public void clearContent() { throw new AssertionError(); }
    public void placeItemBackInInventory(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
}
