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

/** All that is joined to one Heart. */
public record StretchesPayload(BlockPos heart, List<Flow.Stretch> stretches, boolean thirsty) implements CustomPacketPayload {
    public static final Type<StretchesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "stretches"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StretchesPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StretchesPayload::heart,
            Flow.Stretch.STREAM_CODEC.apply(ByteBufCodecs.list()), StretchesPayload::stretches,
            ByteBufCodecs.BOOL, StretchesPayload::thirsty,
            StretchesPayload::new);

    public static void handle(StretchesPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.heart) instanceof EddyHeartBlockEntity heart) {
            heart.flow().receive(payload);
        }
    }

    @Override
    public Type<StretchesPayload> type() {
        return TYPE;
    }
}
