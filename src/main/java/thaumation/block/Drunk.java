package thaumation.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The essentia inside a Mooring, which stays in it when it is taken down. */
public record Drunk(Essence essence, int amount) {
    public static final Drunk NOTHING = new Drunk(Essence.NONE, 0);

    public static final Codec<Drunk> CODEC = RecordCodecBuilder.create(i -> i.group(
            Essence.CODEC.fieldOf("essence").forGetter(Drunk::essence),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("amount").forGetter(Drunk::amount)
    ).apply(i, Drunk::new));

    public static final StreamCodec<ByteBuf, Drunk> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);
}
