package thaumation.golem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a Lunar Mind keeps when it is not thinking.
 *
 * @param number which of the world's numbered computers it thinks with, below 0 for none yet
 * @param asleep whether its program shut it down, so that it stays so until somebody touches it
 */
public record LunarMemory(int number, Optional<String> label, boolean asleep) {
    public static final LunarMemory NONE = new LunarMemory(-1, Optional.empty(), false);

    public static final Codec<LunarMemory> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("number").forGetter(LunarMemory::number),
            Codec.STRING.optionalFieldOf("label").forGetter(LunarMemory::label),
            Codec.BOOL.optionalFieldOf("asleep", false).forGetter(LunarMemory::asleep)).apply(i, LunarMemory::new));
    public static final StreamCodec<ByteBuf, LunarMemory> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LunarMemory::number,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), LunarMemory::label,
            ByteBufCodecs.BOOL, LunarMemory::asleep, LunarMemory::new);

    public static LunarMemory of(int number) {
        return new LunarMemory(number, Optional.empty(), false);
    }

    public boolean isNone() {
        return number < 0;
    }

    public LunarMemory awake() {
        return new LunarMemory(number, label, false);
    }
}
