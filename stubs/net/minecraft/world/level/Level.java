package net.minecraft.world.level;

public abstract class Level extends net.neoforged.neoforge.attachment.AttachmentHolder implements net.minecraft.world.level.LevelAccessor, java.lang.AutoCloseable, net.neoforged.neoforge.common.extensions.ILevelExtension {
    public boolean isClientSide;
    public double getMaxEntityRadius() { throw new AssertionError(); }
    public double increaseMaxEntityRadius(double a0) { throw new AssertionError(); }
    public net.minecraft.core.RegistryAccess registryAccess() { throw new AssertionError(); }
    public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public void close() throws java.io.IOException { throw new AssertionError(); }
}
