package net.minecraft.network.codec;

public interface StreamCodec<B, V> extends net.minecraft.network.codec.StreamDecoder<B, V>, net.minecraft.network.codec.StreamEncoder<B, V> {
    default public <O> net.minecraft.network.codec.StreamCodec<B, O> apply(net.minecraft.network.codec.StreamCodec.CodecOperation<B, V, O> a0) { throw new AssertionError(); }
    default public <O> net.minecraft.network.codec.StreamCodec<B, O> map(java.util.function.Function<? super V, ? extends O> a0, java.util.function.Function<? super O, ? extends V> a1) { throw new AssertionError(); }
    public static <B, C, T1, T2, T3, T4, T5> net.minecraft.network.codec.StreamCodec<B, C> composite(net.minecraft.network.codec.StreamCodec<? super B, T1> a0, java.util.function.Function<C, T1> a1, net.minecraft.network.codec.StreamCodec<? super B, T2> a2, java.util.function.Function<C, T2> a3, net.minecraft.network.codec.StreamCodec<? super B, T3> a4, java.util.function.Function<C, T3> a5, net.minecraft.network.codec.StreamCodec<? super B, T4> a6, java.util.function.Function<C, T4> a7, net.minecraft.network.codec.StreamCodec<? super B, T5> a8, java.util.function.Function<C, T5> a9, com.mojang.datafixers.util.Function5<T1, T2, T3, T4, T5, C> a10) { throw new AssertionError(); }
    public static <B, C, T1, T2, T3> net.minecraft.network.codec.StreamCodec<B, C> composite(net.minecraft.network.codec.StreamCodec<? super B, T1> a0, java.util.function.Function<C, T1> a1, net.minecraft.network.codec.StreamCodec<? super B, T2> a2, java.util.function.Function<C, T2> a3, net.minecraft.network.codec.StreamCodec<? super B, T3> a4, java.util.function.Function<C, T3> a5, com.mojang.datafixers.util.Function3<T1, T2, T3, C> a6) { throw new AssertionError(); }
    public static <B, C, T1, T2> net.minecraft.network.codec.StreamCodec<B, C> composite(net.minecraft.network.codec.StreamCodec<? super B, T1> a0, java.util.function.Function<C, T1> a1, net.minecraft.network.codec.StreamCodec<? super B, T2> a2, java.util.function.Function<C, T2> a3, java.util.function.BiFunction<T1, T2, C> a4) { throw new AssertionError(); }
    public static <B, V> net.minecraft.network.codec.StreamCodec<B, V> of(net.minecraft.network.codec.StreamEncoder<B, V> a0, net.minecraft.network.codec.StreamDecoder<B, V> a1) { throw new AssertionError(); }
    public interface CodecOperation<B, S, T> {
    }
}
