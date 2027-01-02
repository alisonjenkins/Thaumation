package thaumation.calling;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;

/** How a Calling stands. {@code progress} goes from 0 to 1. */
public record CallingPayload(BlockPos heart, boolean underWay, float progress, int slips, List<Pull> pulls) implements CustomPacketPayload {
    public static final Type<CallingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "calling"));

    /** {@code left} of {@code window} ticks remain before the Mooring slips. */
    public record Pull(BlockPos mooring, Want want, int left, int window) {
        static final StreamCodec<RegistryFriendlyByteBuf, Pull> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Pull::mooring,
                NeoForgeStreamCodecs.enumCodec(Want.class), Pull::want,
                ByteBufCodecs.VAR_INT, Pull::left,
                ByteBufCodecs.VAR_INT, Pull::window,
                Pull::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CallingPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CallingPayload::heart,
            ByteBufCodecs.BOOL, CallingPayload::underWay,
            ByteBufCodecs.FLOAT, CallingPayload::progress,
            ByteBufCodecs.VAR_INT, CallingPayload::slips,
            Pull.STREAM_CODEC.apply(ByteBufCodecs.list()), CallingPayload::pulls,
            CallingPayload::new);

    public static CallingPayload over(BlockPos heart) {
        return new CallingPayload(heart, false, 0, 0, List.of());
    }

    public static void handle(CallingPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.heart) instanceof EddyHeartBlockEntity storm) {
            storm.sight().receive(payload, storm.getLevel().getGameTime());
        }
    }

    @Override
    public Type<CallingPayload> type() {
        return TYPE;
    }
}
