package net.minecraft.world.level.block.entity;

public abstract class BaseContainerBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity implements net.minecraft.world.Container, net.minecraft.world.MenuProvider, net.minecraft.world.Nameable {
    protected BaseContainerBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> a0, net.minecraft.core.BlockPos a1, net.minecraft.world.level.block.state.BlockState a2) { super((net.minecraft.world.level.block.entity.BlockEntityType) null, (net.minecraft.core.BlockPos) null, (net.minecraft.world.level.block.state.BlockState) null); }
    public boolean canOpen(net.minecraft.world.entity.player.Player a0) { throw new AssertionError(); }
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int a0, net.minecraft.world.entity.player.Inventory a1, net.minecraft.world.entity.player.Player a2) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getItem(int a0) { throw new AssertionError(); }
    public void clearContent() { throw new AssertionError(); }
}
