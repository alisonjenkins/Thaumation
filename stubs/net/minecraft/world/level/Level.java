package net.minecraft.world.level;

public abstract class Level extends net.neoforged.neoforge.attachment.AttachmentHolder implements net.minecraft.world.level.LevelAccessor, java.lang.AutoCloseable, net.neoforged.neoforge.common.extensions.ILevelExtension {
    public abstract void sendBlockUpdated(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1, net.minecraft.world.level.block.state.BlockState a2, int a3);
    public boolean isClientSide;
    public boolean isLoaded(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public boolean setBlock(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1, int a2) { throw new AssertionError(); }
    public double getMaxEntityRadius() { throw new AssertionError(); }
    public double increaseMaxEntityRadius(double a0) { throw new AssertionError(); }
    public long getGameTime() { throw new AssertionError(); }
    public net.minecraft.core.RegistryAccess registryAccess() { throw new AssertionError(); }
    public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public net.minecraft.world.level.chunk.LevelChunk getChunk(int a0, int a1) { throw new AssertionError(); }
    public void close() throws java.io.IOException { throw new AssertionError(); }
}
