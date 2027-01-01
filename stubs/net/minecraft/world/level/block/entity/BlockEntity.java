package net.minecraft.world.level.block.entity;

public abstract class BlockEntity extends net.neoforged.neoforge.attachment.AttachmentHolder implements net.neoforged.neoforge.common.extensions.IBlockEntityExtension {
    protected net.minecraft.core.BlockPos worldPosition;
    protected net.minecraft.world.level.Level level;
    protected void applyImplicitComponents(net.minecraft.world.level.block.entity.BlockEntity.DataComponentInput a0) { throw new AssertionError(); }
    protected void loadAdditional(net.minecraft.nbt.CompoundTag a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    protected void saveAdditional(net.minecraft.nbt.CompoundTag a0, net.minecraft.core.HolderLookup.Provider a1) { throw new AssertionError(); }
    public BlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> a0, net.minecraft.core.BlockPos a1, net.minecraft.world.level.block.state.BlockState a2) { }
    public boolean isRemoved() { throw new AssertionError(); }
    public final <T> T removeData(net.neoforged.neoforge.attachment.AttachmentType<T> a0) { throw new AssertionError(); }
    public final <T> T setData(net.neoforged.neoforge.attachment.AttachmentType<T> a0, T a1) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos getBlockPos() { throw new AssertionError(); }
    public net.minecraft.nbt.CompoundTag getPersistentData() { throw new AssertionError(); }
    public net.minecraft.world.level.Level getLevel() { throw new AssertionError(); }
    public void setChanged() { throw new AssertionError(); }
    protected interface DataComponentInput {
        public abstract <T> T get(net.minecraft.core.component.DataComponentType<T> a0);
    }
}
