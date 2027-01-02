package net.minecraft.network.codec;

public interface ByteBufCodecs {
    public static <B extends io.netty.buffer.ByteBuf, K, V, M extends java.util.Map<K, V>> net.minecraft.network.codec.StreamCodec<B, M> map(java.util.function.IntFunction<? extends M> a0, net.minecraft.network.codec.StreamCodec<? super B, K> a1, net.minecraft.network.codec.StreamCodec<? super B, V> a2) { throw new AssertionError(); }
    public static <B extends io.netty.buffer.ByteBuf, V> net.minecraft.network.codec.StreamCodec.CodecOperation<B, V, java.util.List<V>> list() { throw new AssertionError(); }
    public static <B extends io.netty.buffer.ByteBuf, V> net.minecraft.network.codec.StreamCodec.CodecOperation<B, V, java.util.List<V>> list(int a0) { throw new AssertionError(); }
    public static <B extends io.netty.buffer.ByteBuf, V> net.minecraft.network.codec.StreamCodec<B, java.util.Optional<V>> optional(net.minecraft.network.codec.StreamCodec<B, V> a0) { throw new AssertionError(); }
    public static <T> net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, T> fromCodec(com.mojang.serialization.Codec<T> a0) { throw new AssertionError(); }
    public static <T> net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, T> idMapper(java.util.function.IntFunction<T> a0, java.util.function.ToIntFunction<T> a1) { throw new AssertionError(); }
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, byte[]> BYTE_ARRAY = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Boolean> BOOL = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Byte> BYTE = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Float> FLOAT = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Integer> VAR_INT = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.Long> VAR_LONG = null;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.lang.String> STRING_UTF8 = null;
}
