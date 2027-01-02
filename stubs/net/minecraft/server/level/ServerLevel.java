package net.minecraft.server.level;

public class ServerLevel extends net.minecraft.world.level.Level implements net.minecraft.world.level.WorldGenLevel {
    public boolean addFreshEntity(net.minecraft.world.entity.Entity a0) { throw new AssertionError(); }
    public boolean isPositionEntityTicking(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
    public boolean mayInteract(net.minecraft.world.entity.player.Player a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
    public net.minecraft.server.MinecraftServer getServer() { throw new AssertionError(); }
    public net.minecraft.server.level.ServerChunkCache getChunkSource() { throw new AssertionError(); }
    public net.minecraft.world.flag.FeatureFlagSet enabledFeatures() { throw new AssertionError(); }
    public net.minecraft.world.item.crafting.RecipeManager getRecipeManager() { throw new AssertionError(); }
    public net.minecraft.world.level.storage.DimensionDataStorage getDataStorage() { throw new AssertionError(); }
    public void close() throws java.io.IOException { throw new AssertionError(); }
    public void sendBlockUpdated(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1, net.minecraft.world.level.block.state.BlockState a2, int a3) { throw new AssertionError(); }
}
