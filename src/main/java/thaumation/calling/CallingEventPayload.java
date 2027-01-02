package thaumation.calling;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;

/** Something to see and hear once. {@code from} is the jar that an answer was drawn from. */
public record CallingEventPayload(BlockPos heart, Kind kind, BlockPos at, BlockPos from, Want want) implements CustomPacketPayload {
    public static final Type<CallingEventPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "calling_event"));

    public enum Kind {
        ANSWERED, SLIPPED, LOST, WON
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CallingEventPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CallingEventPayload::heart,
            NeoForgeStreamCodecs.enumCodec(Kind.class), CallingEventPayload::kind,
            BlockPos.STREAM_CODEC, CallingEventPayload::at,
            BlockPos.STREAM_CODEC, CallingEventPayload::from,
            NeoForgeStreamCodecs.enumCodec(Want.class), CallingEventPayload::want,
            CallingEventPayload::new);

    public static void handle(CallingEventPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.heart) instanceof EddyHeartBlockEntity storm) {
            CallingSight.receive(storm, payload);
        }
    }

    @Override
    public Type<CallingEventPayload> type() {
        return TYPE;
    }
}
