package net.minecraft.world;

public interface Container extends net.minecraft.world.Clearable {
    default public int countItem(net.minecraft.world.item.Item a0) { throw new AssertionError(); }
    public abstract int getContainerSize();
    public abstract net.minecraft.world.item.ItemStack getItem(int a0);
    public abstract void setChanged();
    public static boolean stillValidBlockEntity(net.minecraft.world.level.block.entity.BlockEntity a0, net.minecraft.world.entity.player.Player a1) { throw new AssertionError(); }
}
