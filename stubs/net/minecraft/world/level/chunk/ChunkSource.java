package net.minecraft.world.level.chunk;

public abstract class ChunkSource implements net.minecraft.world.level.chunk.LightChunkGetter, java.lang.AutoCloseable {
    public void close() throws java.io.IOException { throw new AssertionError(); }
}
