package thaumation.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;
import thaumation.storage.StormState;

public record StormStatePayload(BlockPos heart, StormState state, int lopsided) implements CustomPacketPayload {
    public static final Type<StormStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "storm_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StormStatePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StormStatePayload::heart,
            StormState.STREAM_CODEC, StormStatePayload::state,
            ByteBufCodecs.VAR_INT, StormStatePayload::lopsided,
            StormStatePayload::new);

    public static void handle(StormStatePayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.heart) instanceof EddyHeartBlockEntity storm) {
            storm.receive(payload.state, payload.lopsided);
        }
    }

    @Override
    public Type<StormStatePayload> type() {
        return TYPE;
    }
}
