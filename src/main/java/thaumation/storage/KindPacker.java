package thaumation.storage;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.connection.ConnectionType;
import thaumation.Thaumation;

/** Packs kinds of item for the client, so that one item that can't be sent or read costs only itself. */
public final class KindPacker {
    /** Well under the 1 MiB limit of a client-bound payload. */
    private static final int SPLIT_BYTES = 256 * 1024;
    /** A bigger item is sent without its components: it may look plain, but can't break the connection. */
    private static final int MAX_ITEM_BYTES = 32 * 1024;

    public record Kind(int id, ItemStack stack) {
    }

    private KindPacker() {
    }

    /** One part for each payload to send, and always at least one. */
    public static List<byte[]> pack(Iterable<Kind> kinds, RegistryAccess registries) {
        List<byte[]> parts = new ArrayList<>();
        RegistryFriendlyByteBuf part = buffer(registries, null);
        for (Kind kind : kinds) {
            part.writeVarInt(kind.id);
            part.writeByteArray(encodeItem(kind.stack, registries));
            if (part.readableBytes() >= SPLIT_BYTES) {
                parts.add(drain(part));
            }
        }
        if (part.readableBytes() > 0 || parts.isEmpty()) {
            parts.add(drain(part));
        }
        return parts;
    }

    public static void unpack(byte[] part, RegistryAccess registries, Consumer<Kind> out) {
        RegistryFriendlyByteBuf in = buffer(registries, part);
        while (in.isReadable()) {
            int id = in.readVarInt();
            byte[] item = in.readByteArray();
            try {
                out.accept(new Kind(id, ItemStack.STREAM_CODEC.decode(buffer(registries, item))));
            } catch (RuntimeException e) {
                Thaumation.LOG.warn("Can't read item {}, so it won't be shown", id, e);
            }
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
}
