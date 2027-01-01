package thaumation.zephyr;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** Tells everyone near a dish that its air stirs, and what it carries. */
public record StirPayload(BlockPos dish, List<Drift> drifts) implements CustomPacketPayload {
    public static final Type<StirPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "zephyr_stir"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StirPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StirPayload::dish,
            Drift.STREAM_CODEC.apply(ByteBufCodecs.list(Breeze.MOST_DRIFTS)), StirPayload::drifts,
            StirPayload::new);

    public static void handle(StirPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.dish) instanceof ZephyrBlockEntity zephyr) {
            zephyr.stir(payload.drifts);
        }
    }

    @Override
    public Type<StirPayload> type() {
        return TYPE;
    }
}
