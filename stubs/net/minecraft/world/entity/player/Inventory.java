package net.minecraft.world.entity.player;

public class Inventory implements net.minecraft.world.Container, net.minecraft.world.Nameable {
    public net.minecraft.world.entity.player.Player player;
    public void clearContent() { throw new AssertionError(); }
    public void placeItemBackInInventory(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
}
