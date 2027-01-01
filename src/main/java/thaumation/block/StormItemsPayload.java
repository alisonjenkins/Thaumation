package thaumation.block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;
import thaumation.storage.KindPacker;
import thaumation.storage.Vault;

/**
 * Which kinds a storm shows. {@code reset} starts a full list, {@code last} ends one. Counts are
 * not sent, so a busy storm costs no traffic unless a kind appears or runs out.
 */
public record StormItemsPayload(BlockPos pos, boolean reset, boolean last, List<Integer> removed, byte[] added)
        implements CustomPacketPayload {
    public static final Type<StormItemsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "storm_items"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StormItemsPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StormItemsPayload::pos,
            ByteBufCodecs.BOOL, StormItemsPayload::reset,
            ByteBufCodecs.BOOL, StormItemsPayload::last,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), StormItemsPayload::removed,
            ByteBufCodecs.BYTE_ARRAY, StormItemsPayload::added,
            StormItemsPayload::new);

    public static List<StormItemsPayload> encode(BlockPos pos, boolean full, Vault.Changes<ItemKey> changes, RegistryAccess registries) {
        List<byte[]> parts = KindPacker.pack(changes.added().stream().map(e -> new KindPacker.Kind(e.id(), e.key().toStack(1))).toList(), registries);
        List<StormItemsPayload> payloads = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            payloads.add(new StormItemsPayload(pos, full && i == 0, i == parts.size() - 1,
                    i == 0 ? changes.removed() : List.of(), parts.get(i)));
        }
        return payloads;
    }

    public void forEachAdded(RegistryAccess registries, Consumer<KindPacker.Kind> out) {
        KindPacker.unpack(added, registries, out);
    }

    static void handle(StormItemsPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.pos) instanceof EddyHeartBlockEntity storm) {
            storm.receive(payload);
        }
    }

    @Override
    public Type<StormItemsPayload> type() {
        return TYPE;
    }
}
