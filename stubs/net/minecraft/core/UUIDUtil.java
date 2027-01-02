package net.minecraft.core;

public final class UUIDUtil {
    public static com.mojang.serialization.Codec<java.util.UUID> CODEC;
    public static com.mojang.serialization.Codec<java.util.UUID> STRING_CODEC;
    public static net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, java.util.UUID> STREAM_CODEC;
}
