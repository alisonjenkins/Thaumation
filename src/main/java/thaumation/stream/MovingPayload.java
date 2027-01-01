package thaumation.stream;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;

/** What has set out or turned round on the streams of one Heart; {@code reset} starts a full list. */
public record MovingPayload(BlockPos heart, boolean reset, List<Flow.Moving> moving) implements CustomPacketPayload {
    public static final Type<MovingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "moving"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MovingPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, MovingPayload::heart,
            ByteBufCodecs.BOOL, MovingPayload::reset,
            Flow.Moving.STREAM_CODEC.apply(ByteBufCodecs.list()), MovingPayload::moving,
            MovingPayload::new);

    public static void handle(MovingPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.heart) instanceof EddyHeartBlockEntity heart) {
            heart.flow().receive(payload);
        }
    }

    @Override
    public Type<MovingPayload> type() {
        return TYPE;
    }
}
