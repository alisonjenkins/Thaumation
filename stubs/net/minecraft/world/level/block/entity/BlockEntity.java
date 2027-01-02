package net.minecraft.world.level.block.entity;

public abstract class BlockEntity extends net.neoforged.neoforge.attachment.AttachmentHolder implements net.neoforged.neoforge.common.extensions.IBlockEntityExtension {
    protected net.minecraft.core.BlockPos worldPosition;
    protected net.minecraft.world.level.Level level;
    protected void applyImplicitComponents(net.minecraft.world.level.block.entity.BlockEntity.DataComponentInput a0) { throw new AssertionError(); }
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder a0) { throw new AssertionError(); }
    protected void loadAdditional(net.minecraft.nbt.CompoundTag a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    protected void saveAdditional(net.minecraft.nbt.CompoundTag a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    public BlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> a0, net.minecraft.core.BlockPos a1, net.minecraft.world.level.block.state.BlockState a2) { }
    public boolean isRemoved() { throw new AssertionError(); }
    public final <T> T removeData(net.neoforged.neoforge.attachment.AttachmentType<T> a0) { throw new AssertionError(); }
    public final <T> T setData(net.neoforged.neoforge.attachment.AttachmentType<T> a0, T a1) { throw new AssertionError(); }
    public final net.minecraft.core.component.DataComponentMap collectComponents() { throw new AssertionError(); }
    public final net.minecraft.nbt.CompoundTag saveCustomOnly(net.minecraft.core.HolderLookup.Provider a0) { throw new AssertionError(); }
    public final void applyComponents(net.minecraft.core.component.DataComponentMap a0, net.minecraft.core.component.DataComponentPatch a1) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos getBlockPos() { throw new AssertionError(); }
    public net.minecraft.nbt.CompoundTag getPersistentData() { throw new AssertionError(); }
    public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider a0) { throw new AssertionError(); }
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() { throw new AssertionError(); }
    public net.minecraft.world.level.Level getLevel() { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.BlockState getBlockState() { throw new AssertionError(); }
    public void removeComponentsFromTag(net.minecraft.nbt.CompoundTag a0) { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
    public void setRemoved() { throw new AssertionError(); }
    protected interface DataComponentInput {
        public abstract <T> T get(net.minecraft.core.component.DataComponentType<T> a0);
        public abstract <T> T getOrDefault(net.minecraft.core.component.DataComponentType<? extends T> a0, T a1);
    }
}
