package net.minecraft.world.inventory;

public class MenuType<T extends net.minecraft.world.inventory.AbstractContainerMenu> implements net.minecraft.world.flag.FeatureElement, net.neoforged.neoforge.common.extensions.IMenuTypeExtension<T> {
    public T create(int a0, net.minecraft.world.entity.player.Inventory a1, net.minecraft.network.RegistryFriendlyByteBuf a2) { throw new AssertionError(); }
    public interface MenuSupplier<T extends net.minecraft.world.inventory.AbstractContainerMenu> {
    }
}
