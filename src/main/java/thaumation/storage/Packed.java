package thaumation.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** On a broken storm's item: which {@link PackedStorm} holds its contents, and a summary to show. */
public record Packed(UUID id, int kinds, long items) {
    public static final Codec<Packed> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Packed::id),
            Codec.INT.fieldOf("kinds").forGetter(Packed::kinds),
            Codec.LONG.fieldOf("items").forGetter(Packed::items)
    ).apply(i, Packed::new));

    public static final StreamCodec<ByteBuf, Packed> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Packed::id,
            ByteBufCodecs.VAR_INT, Packed::kinds,
            ByteBufCodecs.VAR_LONG, Packed::items,
            Packed::new);
}
