package thaumation.menu;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** What is offered to the storm and lies elsewhere, as far as it changed. */
public record ElsewherePayload(int containerId, List<Kind> kinds) implements CustomPacketPayload {
    /** No amount and no item means that the kind is gone. */
    public record Kind(int id, ItemStack stack, long amount) {
        static final StreamCodec<RegistryFriendlyByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Kind::id,
                ItemStack.OPTIONAL_STREAM_CODEC, Kind::stack,
                ByteBufCodecs.VAR_LONG, Kind::amount,
                Kind::new);
    }

    public static final Type<ElsewherePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "elsewhere"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ElsewherePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ElsewherePayload::containerId,
            Kind.STREAM_CODEC.apply(ByteBufCodecs.list()), ElsewherePayload::kinds,
            ElsewherePayload::new);

    public static void handle(ElsewherePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof EddyMenu menu && menu.containerId == payload.containerId) {
            menu.receive(payload);
        }
    }

    @Override
    public Type<ElsewherePayload> type() {
        return TYPE;
    }
}
