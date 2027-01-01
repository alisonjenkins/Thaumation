package net.minecraft.server.level;

public class ServerLevel extends net.minecraft.world.level.Level implements net.minecraft.world.level.WorldGenLevel {
    public net.minecraft.server.MinecraftServer getServer() { throw new AssertionError(); }
    public net.minecraft.world.level.storage.DimensionDataStorage getDataStorage() { throw new AssertionError(); }
    public void close() throws java.io.IOException { throw new AssertionError(); }
}
