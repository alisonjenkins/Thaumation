package thaumation.block;

import io.netty.buffer.Unpooled;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;
import thaumation.storage.ItemKey;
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

    /** Well under the 1 MiB limit of a client-bound payload. */
    private static final int SPLIT_BYTES = 256 * 1024;
    /** A bigger item is sent without its components: it may look plain, but can't break the connection. */
    private static final int MAX_ITEM_BYTES = 32 * 1024;

    public record Kind(int id, ItemStack stack) {
    }

    public static List<StormItemsPayload> encode(BlockPos pos, boolean full, Vault.Changes<ItemKey> changes, RegistryAccess registries) {
        List<byte[]> parts = new ArrayList<>();
        RegistryFriendlyByteBuf part = buffer(registries, null);
        for (Vault.Entry<ItemKey> e : changes.added()) {
            byte[] item = encodeItem(e.key().toStack(1), registries);
            part.writeVarInt(e.id());
            part.writeByteArray(item);
            if (part.readableBytes() >= SPLIT_BYTES) {
                parts.add(drain(part));
            }
        }
        if (part.readableBytes() > 0 || parts.isEmpty()) {
            parts.add(drain(part));
        }
        List<StormItemsPayload> payloads = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            payloads.add(new StormItemsPayload(pos, full && i == 0, i == parts.size() - 1,
                    i == 0 ? changes.removed() : List.of(), parts.get(i)));
        }
        return payloads;
    }

    public void forEachAdded(RegistryAccess registries, Consumer<Kind> out) {
        RegistryFriendlyByteBuf in = buffer(registries, added);
        while (in.isReadable()) {
            int id = in.readVarInt();
            byte[] item = in.readByteArray();
            try {
                out.accept(new Kind(id, ItemStack.STREAM_CODEC.decode(buffer(registries, item))));
            } catch (RuntimeException e) {
                Thaumation.LOG.warn("Can't read item {} of the storm at {}, so it won't be shown", id, pos, e);
            }
        }
    }

    static void handle(StormItemsPayload payload, IPayloadContext context) {
        if (context.player().level().getBlockEntity(payload.pos) instanceof EddyHeartBlockEntity storm) {
            storm.receive(payload);
        }
    }

    private static byte[] encodeItem(ItemStack stack, RegistryAccess registries) {
        byte[] bytes = encodeWhole(stack, registries);
        return bytes.length > 0 && bytes.length <= MAX_ITEM_BYTES ? bytes : encodeWhole(new ItemStack(stack.getItem()), registries);
    }

    private static byte[] encodeWhole(ItemStack stack, RegistryAccess registries) {
        RegistryFriendlyByteBuf buf = buffer(registries, null);
        try {
            ItemStack.STREAM_CODEC.encode(buf, stack);
            return drain(buf);
        } catch (RuntimeException e) {
            Thaumation.LOG.warn("Can't send the components of {}", stack.getItem(), e);
            return new byte[0];
        }
    }

    private static byte[] drain(RegistryFriendlyByteBuf buf) {
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        buf.clear();
        return bytes;
    }

    private static RegistryFriendlyByteBuf buffer(RegistryAccess registries, byte[] from) {
        return new RegistryFriendlyByteBuf(from == null ? Unpooled.buffer() : Unpooled.wrappedBuffer(from), registries, ConnectionType.NEOFORGE);
    }

    @Override
    public Type<StormItemsPayload> type() {
        return TYPE;
    }
}
