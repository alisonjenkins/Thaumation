package net.minecraft.world.entity;

public abstract class LivingEntity extends net.minecraft.world.entity.Entity implements net.minecraft.world.entity.Attackable, net.neoforged.neoforge.common.extensions.ILivingEntityExtension {
    public boolean isAlive() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getItemInHand(net.minecraft.world.InteractionHand a0) { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getMainHandItem() { throw new AssertionError(); }
    public net.minecraft.world.item.ItemStack getOffhandItem() { throw new AssertionError(); }
    public void setItemInHand(net.minecraft.world.InteractionHand a0, net.minecraft.world.item.ItemStack a1) { throw new AssertionError(); }
}
