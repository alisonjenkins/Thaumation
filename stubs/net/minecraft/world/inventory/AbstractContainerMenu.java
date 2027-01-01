package net.minecraft.world.inventory;

public abstract class AbstractContainerMenu {
    protected AbstractContainerMenu(net.minecraft.world.inventory.MenuType<?> a0, int a1) { }
    protected boolean moveItemStackTo(net.minecraft.world.item.ItemStack a0, int a1, int a2, boolean a3) { throw new AssertionError(); }
    protected net.minecraft.world.inventory.DataSlot addDataSlot(net.minecraft.world.inventory.DataSlot a0) { throw new AssertionError(); }
    protected net.minecraft.world.inventory.Slot addSlot(net.minecraft.world.inventory.Slot a0) { throw new AssertionError(); }
    protected static boolean stillValid(net.minecraft.world.inventory.ContainerLevelAccess a0, net.minecraft.world.entity.player.Player a1, net.minecraft.world.level.block.Block a2) { throw new AssertionError(); }
    protected void clearContainer(net.minecraft.world.entity.player.Player a0, net.minecraft.world.Container a1) { throw new AssertionError(); }
    public abstract boolean stillValid(net.minecraft.world.entity.player.Player a0);
    public abstract net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player a0, int a1);
    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack a0, net.minecraft.world.inventory.Slot a1) { throw new AssertionError(); }
    public boolean clickMenuButton(net.minecraft.world.entity.player.Player a0, int a1) { throw new AssertionError(); }
    public int containerId;
    public net.minecraft.core.NonNullList<net.minecraft.world.inventory.Slot> slots;
    public net.minecraft.world.inventory.Slot getSlot(int a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getCarried() { throw new AssertionError(); }
    public void broadcastChanges() { throw new AssertionError(); }
    public void removed(net.minecraft.world.entity.player.Player a0) { throw new AssertionError(); }
    public void setCarried(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public void slotsChanged(net.minecraft.world.Container a0) { throw new AssertionError(); }
}
