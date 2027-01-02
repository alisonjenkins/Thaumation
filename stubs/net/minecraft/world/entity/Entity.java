package net.minecraft.world.entity;

public abstract class Entity extends net.neoforged.neoforge.attachment.AttachmentHolder implements net.minecraft.network.syncher.SyncedDataHolder, net.minecraft.world.Nameable, net.minecraft.world.level.entity.EntityAccess, net.minecraft.commands.CommandSource, net.minecraft.world.scores.ScoreHolder, net.neoforged.neoforge.common.extensions.IEntityExtension {
    public boolean canTrample(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.core.BlockPos a1, float a2) { throw new AssertionError(); }
    public boolean isAlive() { throw new AssertionError(); }
    public boolean isShiftKeyDown() { throw new AssertionError(); }
    public boolean isSpectator() { throw new AssertionError(); }
    public double distanceToSqr(net.minecraft.world.entity.Entity a0) { throw new AssertionError(); }
    public double distanceToSqr(net.minecraft.world.phys.Vec3 a0) { throw new AssertionError(); }
    public final <T> T setData(net.neoforged.neoforge.attachment.AttachmentType<T> a0, T a1) { throw new AssertionError(); }
    public final boolean isAddedToLevel() { throw new AssertionError(); }
    public final boolean isInFluidType() { throw new AssertionError(); }
    public final boolean isInFluidType(java.util.function.BiPredicate<net.neoforged.neoforge.fluids.FluidType, java.lang.Double> a0, boolean a1) { throw new AssertionError(); }
    public final boolean isRemoved() { throw new AssertionError(); }
    public final double getFluidTypeHeight(net.neoforged.neoforge.fluids.FluidType a0) { throw new AssertionError(); }
    public final double getX() { throw new AssertionError(); }
    public final double getY() { throw new AssertionError(); }
    public final double getZ() { throw new AssertionError(); }
    public final net.minecraft.world.phys.AABB getBoundingBox() { throw new AssertionError(); }
    public final net.minecraft.world.phys.Vec3 getEyePosition() { throw new AssertionError(); }
    public final net.neoforged.neoforge.fluids.FluidType getEyeInFluidType() { throw new AssertionError(); }
    public final void discard() { throw new AssertionError(); }
    public final void setPos(net.minecraft.world.phys.Vec3 a0) { throw new AssertionError(); }
    public float getYRot() { throw new AssertionError(); }
    public java.util.Collection<net.minecraft.world.entity.item.ItemEntity> captureDrops() { throw new AssertionError(); }
    public java.util.Collection<net.minecraft.world.entity.item.ItemEntity> captureDrops(java.util.Collection<net.minecraft.world.entity.item.ItemEntity> a0) { throw new AssertionError(); }
    public java.util.UUID getUUID() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos blockPosition() { throw new AssertionError(); }
    public net.minecraft.core.RegistryAccess registryAccess() { throw new AssertionError(); }
    public net.minecraft.nbt.CompoundTag getPersistentData() { throw new AssertionError(); }
    public net.minecraft.nbt.CompoundTag saveWithoutId(net.minecraft.nbt.CompoundTag a0) { throw new AssertionError(); }
    public net.minecraft.network.chat.Component getDisplayName() { throw new AssertionError(); }
    public net.minecraft.server.MinecraftServer getServer() { throw new AssertionError(); }
    public net.minecraft.world.entity.Entity.RemovalReason getRemovalReason() { throw new AssertionError(); }
    public net.minecraft.world.entity.Pose getPose() { throw new AssertionError(); }
    public net.minecraft.world.entity.item.ItemEntity spawnAtLocation(net.minecraft.world.item.ItemStack a0) { throw new AssertionError(); }
    public net.minecraft.world.level.Level level() { throw new AssertionError(); }
    public net.minecraft.world.phys.Vec3 getDeltaMovement() { throw new AssertionError(); }
    public net.minecraft.world.phys.Vec3 getLookAngle() { throw new AssertionError(); }
    public net.minecraft.world.phys.Vec3 position() { throw new AssertionError(); }
    public net.neoforged.neoforge.fluids.FluidType getMaxHeightFluidType() { throw new AssertionError(); }
    public void load(net.minecraft.nbt.CompoundTag a0) { throw new AssertionError(); }
    public void moveTo(double a0, double a1, double a2, float a3, float a4) { throw new AssertionError(); }
    public void onAddedToLevel() { throw new AssertionError(); }
    public void onRemovedFromLevel() { throw new AssertionError(); }
    public void playSound(net.minecraft.sounds.SoundEvent a0, float a1, float a2) { throw new AssertionError(); }
    public void revive() { throw new AssertionError(); }
    public void setDeltaMovement(double a0, double a1, double a2) { throw new AssertionError(); }
    public void setDeltaMovement(net.minecraft.world.phys.Vec3 a0) { throw new AssertionError(); }
    public void setPos(double a0, double a1, double a2) { throw new AssertionError(); }
    public void setShiftKeyDown(boolean a0) { throw new AssertionError(); }
    public void setYRot(float a0) { throw new AssertionError(); }
    public void teleportTo(double a0, double a1, double a2) { throw new AssertionError(); }
    public enum RemovalReason {
        ;
        public boolean shouldDestroy() { throw new AssertionError(); }
    }
}
