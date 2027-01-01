package thaumation.menu;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** The amounts that changed, by kind. Zero means that the kind is gone. */
public record EddyAmountsPayload(int containerId, int kindLimit, long itemLimit, long total, Map<Integer, Long> amounts)
        implements CustomPacketPayload {
    public static final Type<EddyAmountsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "eddy_amounts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EddyAmountsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EddyAmountsPayload::containerId,
            ByteBufCodecs.VAR_INT, EddyAmountsPayload::kindLimit,
            ByteBufCodecs.VAR_LONG, EddyAmountsPayload::itemLimit,
            ByteBufCodecs.VAR_LONG, EddyAmountsPayload::total,
            ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.VAR_INT, ByteBufCodecs.VAR_LONG), EddyAmountsPayload::amounts,
            EddyAmountsPayload::new);

    public static void handle(EddyAmountsPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof EddyMenu menu && menu.containerId == payload.containerId) {
            menu.receive(payload);
        }
    }

    @Override
    public Type<EddyAmountsPayload> type() {
        return TYPE;
    }
}
