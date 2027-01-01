package net.minecraft.world.level.chunk;

public abstract class ChunkAccess implements net.minecraft.world.level.BlockGetter, net.minecraft.world.level.biome.BiomeManager.NoiseBiomeSource, net.minecraft.world.level.chunk.LightChunk, net.minecraft.world.level.chunk.StructureAccess, net.neoforged.neoforge.attachment.IAttachmentHolder {
    public <T> T getData(net.neoforged.neoforge.attachment.AttachmentType<T> a0) { throw new AssertionError(); }
    public <T> T removeData(net.neoforged.neoforge.attachment.AttachmentType<T> a0) { throw new AssertionError(); }
    public <T> T setData(net.neoforged.neoforge.attachment.AttachmentType<T> a0, T a1) { throw new AssertionError(); }
    public boolean hasAttachments() { throw new AssertionError(); }
    public boolean hasData(net.neoforged.neoforge.attachment.AttachmentType<?> a0) { throw new AssertionError(); }
}
