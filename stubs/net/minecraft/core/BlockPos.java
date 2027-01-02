package net.minecraft.core;

public class BlockPos extends net.minecraft.core.Vec3i {
    public long asLong() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos above() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos above(int a0) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos below() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos immutable() { throw new AssertionError(); }
    public net.minecraft.core.BlockPos offset(int a0, int a1, int a2) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos relative(net.minecraft.core.Direction a0) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos relative(net.minecraft.core.Direction a0, int a1) { throw new AssertionError(); }
    public net.minecraft.core.BlockPos subtract(net.minecraft.core.Vec3i a0) { throw new AssertionError(); }
    public net.minecraft.world.phys.Vec3 getBottomCenter() { throw new AssertionError(); }
    public net.minecraft.world.phys.Vec3 getCenter() { throw new AssertionError(); }
    public static com.mojang.serialization.Codec<net.minecraft.core.BlockPos> CODEC;
    public static java.lang.Iterable<net.minecraft.core.BlockPos> betweenClosed(net.minecraft.core.BlockPos a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
    public static net.minecraft.core.BlockPos ZERO;
    public static net.minecraft.core.BlockPos containing(double a0, double a1, double a2) { throw new AssertionError(); }
    public static net.minecraft.core.BlockPos containing(net.minecraft.core.Position a0) { throw new AssertionError(); }
    public static net.minecraft.core.BlockPos max(net.minecraft.core.BlockPos a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
    public static net.minecraft.core.BlockPos min(net.minecraft.core.BlockPos a0, net.minecraft.core.BlockPos a1) { throw new AssertionError(); }
    public static net.minecraft.core.BlockPos of(long a0) { throw new AssertionError(); }
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, net.minecraft.core.BlockPos> STREAM_CODEC;
}
