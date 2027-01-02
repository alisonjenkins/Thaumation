package net.minecraft.world.level;

public abstract class Level extends net.neoforged.neoforge.attachment.AttachmentHolder implements net.minecraft.world.level.LevelAccessor, java.lang.AutoCloseable, net.neoforged.neoforge.common.extensions.ILevelExtension {
    public abstract net.minecraft.world.item.crafting.RecipeManager getRecipeManager();
    public abstract void sendBlockUpdated(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1, net.minecraft.world.level.block.state.BlockState a2, int a3);
    public boolean isClientSide() { throw new AssertionError(); }
    public boolean isClientSide;
    public boolean isLoaded(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public boolean mayInteract(net.minecraft.world.entity.player.Player a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
    public boolean removeBlock(net.minecraft.core.BlockPos a0, boolean a1) { throw new AssertionError(); }
    public boolean setBlock(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1, int a2) { throw new AssertionError(); }
    public boolean setBlockAndUpdate(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1) { throw new AssertionError(); }
    public double getMaxEntityRadius() { throw new AssertionError(); }
    public double increaseMaxEntityRadius(double a0) { throw new AssertionError(); }
    public long getGameTime() { throw new AssertionError(); }
    public net.minecraft.core.RegistryAccess registryAccess() { throw new AssertionError(); }
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension() { throw new AssertionError(); }
    public net.minecraft.server.MinecraftServer getServer() { throw new AssertionError(); }
    public net.minecraft.util.RandomSource random;
    public net.minecraft.world.DifficultyInstance getCurrentDifficultyAt(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public net.minecraft.world.level.border.WorldBorder getWorldBorder() { throw new AssertionError(); }
    public net.minecraft.world.level.chunk.LevelChunk getChunk(int a0, int a1) { throw new AssertionError(); }
    public void addParticle(net.minecraft.core.particles.ParticleOptions a0, double a1, double a2, double a3, double a4, double a5, double a6) { throw new AssertionError(); }
    public void close() throws java.io.IOException { throw new AssertionError(); }
    public void playLocalSound(double a0, double a1, double a2, net.minecraft.sounds.SoundEvent a3, net.minecraft.sounds.SoundSource a4, float a5, float a6, boolean a7) { throw new AssertionError(); }
    public void playLocalSound(net.minecraft.core.BlockPos a0, net.minecraft.sounds.SoundEvent a1, net.minecraft.sounds.SoundSource a2, float a3, float a4, boolean a5) { throw new AssertionError(); }
    public void playSound(net.minecraft.world.entity.player.Player a0, double a1, double a2, double a3, net.minecraft.sounds.SoundEvent a4, net.minecraft.sounds.SoundSource a5, float a6, float a7) { throw new AssertionError(); }
    public void playSound(net.minecraft.world.entity.player.Player a0, net.minecraft.core.BlockPos a1, net.minecraft.sounds.SoundEvent a2, net.minecraft.sounds.SoundSource a3, float a4, float a5) { throw new AssertionError(); }
}
