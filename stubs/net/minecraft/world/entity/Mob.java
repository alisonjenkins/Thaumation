package net.minecraft.world.entity;

public abstract class Mob extends net.minecraft.world.entity.LivingEntity implements net.minecraft.world.entity.EquipmentUser, net.minecraft.world.entity.Leashable, net.minecraft.world.entity.Targeting {
    public boolean hasRestriction() { throw new AssertionError(); }
    public float getRestrictRadius() { throw new AssertionError(); }
    public net.minecraft.world.entity.ai.control.MoveControl getMoveControl() { throw new AssertionError(); }
    public net.minecraft.world.entity.ai.goal.GoalSelector goalSelector;
    public net.minecraft.world.entity.ai.navigation.PathNavigation getNavigation() { throw new AssertionError(); }
    public void restrictTo(net.minecraft.core.BlockPos a0, int a1) { throw new AssertionError(); }
}
