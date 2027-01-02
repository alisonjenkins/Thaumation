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

/** What the storm can have made. The first part of a list ends the one before. */
public record MakeablePayload(int containerId, boolean first, List<Kind> kinds) implements CustomPacketPayload {
    public record Kind(int id, ItemStack stack) {
        static final StreamCodec<RegistryFriendlyByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Kind::id,
                ItemStack.STREAM_CODEC, Kind::stack,
                Kind::new);
    }

    public static final Type<MakeablePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "makeable"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MakeablePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MakeablePayload::containerId,
            ByteBufCodecs.BOOL, MakeablePayload::first,
            Kind.STREAM_CODEC.apply(ByteBufCodecs.list()), MakeablePayload::kinds,
            MakeablePayload::new);

    public static void handle(MakeablePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof EddyMenu menu && menu.containerId == payload.containerId) {
            menu.making().receive(payload);
        }
    }

    @Override
    public Type<MakeablePayload> type() {
        return TYPE;
    }
}
