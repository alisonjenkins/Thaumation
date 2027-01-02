package thaumation.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What has become of a storm, apart from what it holds. Its item carries this too. */
public record StormState(Rank rank, Phase phase) {
    /** What every storm was before there was anything else to be, so it is never written down. */
    public static final StormState DEFAULT = new StormState(Rank.EDDY, Phase.AWAKE);

    public static final Codec<StormState> CODEC = RecordCodecBuilder.create(i -> i.group(
            StringRepresentable.fromEnum(Rank::values).optionalFieldOf("rank", Rank.EDDY).forGetter(StormState::rank),
            StringRepresentable.fromEnum(Phase::values).optionalFieldOf("phase", Phase.AWAKE).forGetter(StormState::phase)
    ).apply(i, StormState::new));

    public static final StreamCodec<ByteBuf, StormState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Rank.values()[i], Rank::ordinal), StormState::rank,
            ByteBufCodecs.idMapper(i -> Phase.values()[i], Phase::ordinal), StormState::phase,
            StormState::new);

    public StormState as(Phase next) {
        return new StormState(rank, next);
    }

    public boolean awake() {
        return phase == Phase.AWAKE;
    }

    public boolean gyre() {
        return rank == Rank.GYRE;
    }

    public enum Rank implements StringRepresentable {
        EDDY,
        /** Wound around a Void Seed, which it gives back if it is let go before it wakes. */
        GYRE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Phase implements StringRepresentable {
        AWAKE,
        /** Keeps what it holds, and lets nobody near it. */
        ASLEEP,
        /** Called, and about to wake with the first thing that it is offered. */
        WAITING;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
