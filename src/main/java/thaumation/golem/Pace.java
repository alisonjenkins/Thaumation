package thaumation.golem;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the clockwork of a Lunar Mind goes. */
public enum Pace {
    /** It is asleep. */
    STILL,
    /** It waits for somebody to write. */
    SLOW,
    /** A program runs. */
    FAST;

    static final StreamCodec<ByteBuf, Pace> STREAM_CODEC = ByteBufCodecs.BYTE.map(number -> values()[number], pace -> (byte) pace.ordinal());
}
