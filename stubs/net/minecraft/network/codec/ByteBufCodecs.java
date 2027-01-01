package net.minecraft.network.codec;

public interface ByteBufCodecs {
    public static <B extends io.netty.buffer.ByteBuf, V> net.minecraft.network.codec.StreamCodec.CodecOperation<B, V, java.util.List<V>> list() { throw new AssertionError(); }
    public static <T> net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, T> fromCodec(com.mojang.serialization.Codec<T> a0) { throw new AssertionError(); }
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, byte[]> BYTE_ARRAY = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Boolean> BOOL = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Integer> VAR_INT = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Long> VAR_LONG = null;
}
