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

/** The amounts that changed, by kind, and the kinds that are new. Zero means that the kind is gone. */
public record ZephyrKindsPayload(int containerId, Map<Integer, Long> amounts, byte[] added) implements CustomPacketPayload {
    public static final Type<ZephyrKindsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "zephyr_kinds"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ZephyrKindsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ZephyrKindsPayload::containerId,
            ByteBufCodecs.map(LinkedHashMap::new, ByteBufCodecs.VAR_INT, ByteBufCodecs.VAR_LONG), ZephyrKindsPayload::amounts,
            ByteBufCodecs.BYTE_ARRAY, ZephyrKindsPayload::added,
            ZephyrKindsPayload::new);

    public static void handle(ZephyrKindsPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof ZephyrMenu menu && menu.containerId == payload.containerId) {
            menu.receive(payload);
        }
    }

    @Override
    public Type<ZephyrKindsPayload> type() {
        return TYPE;
    }
}
