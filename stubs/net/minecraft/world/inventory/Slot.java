package net.minecraft.world.inventory;

public class Slot {
    public Slot(net.minecraft.world.Container a0, int a1, int a2, int a3) { }
    public boolean hasItem() { throw new AssertionError(); }
    public boolean mayPlace(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public net.minecraft.world.Container container;
    public net.minecraft.world.item.ItemStack getItem() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack remove(int a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack safeTake(int a0, int a1, net.minecraft.world.entity.player.Player a2) { throw new AssertionError(); }
    public void onTake(net.minecraft.world.entity.player.Player a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
    public void set(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public void setByPlayer(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
}
