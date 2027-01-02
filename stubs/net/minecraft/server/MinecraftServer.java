package net.minecraft.server;

public abstract class MinecraftServer extends net.minecraft.util.thread.ReentrantBlockableEventLoop<net.minecraft.server.TickTask> implements net.minecraft.server.ServerInfo, net.minecraft.world.level.chunk.storage.ChunkIOErrorReporter, net.minecraft.commands.CommandSource, java.lang.AutoCloseable {
    public final net.minecraft.server.level.ServerLevel overworld() { throw new AssertionError(); }
    public int getTickCount() { throw new AssertionError(); }
    public net.minecraft.core.RegistryAccess.Frozen registryAccess() { throw new AssertionError(); }
    public net.minecraft.server.players.GameProfileCache getProfileCache() { throw new AssertionError(); }
    public net.minecraft.server.players.PlayerList getPlayerList() { throw new AssertionError(); }
    public void close() { throw new AssertionError(); }
}
