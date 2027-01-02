package net.minecraft.world.entity.player;

public abstract class Player extends net.minecraft.world.entity.LivingEntity implements net.neoforged.neoforge.common.extensions.IPlayerExtension {
    public abstract boolean isSpectator();
    public boolean canInteractWithEntity(net.minecraft.world.phys.AABB a0, double a1) { throw new AssertionError(); }
    public boolean hasInfiniteMaterials() { throw new AssertionError(); }
    public boolean isSecondaryUseActive() { throw new AssertionError(); }
    public net.minecraft.world.entity.player.Abilities getAbilities() { throw new AssertionError(); }
    public net.minecraft.world.entity.player.Inventory getInventory() { throw new AssertionError(); }
    public net.minecraft.world.inventory.AbstractContainerMenu containerMenu;
    public void displayClientMessage(net.minecraft.network.chat.Component a0, boolean a1) { throw new AssertionError(); }
}
