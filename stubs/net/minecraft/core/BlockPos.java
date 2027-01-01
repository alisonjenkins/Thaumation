package net.minecraft.core;

public class BlockPos extends net.minecraft.core.Vec3i {
    public long asLong() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos above() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos above(int a0) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos immutable() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos relative(net.minecraft.core.Direction a0) { throw new AssertionError(); }
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, net.minecraft.core.BlockPos> STREAM_CODEC;
}
