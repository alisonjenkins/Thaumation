package thaumation.menu;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import thaumation.Thaumation;

/** Everything that a storm is having made, those first that it serves first. */
public record JobsPayload(int containerId, List<Row> rows) implements CustomPacketPayload {
    /**
     * @param parts how many pieces of work all its steps have, and how many of them are done
     * @param why   what it does just now or waits for
     */
    public record Row(int id, ItemStack wanted, long amount, Parts parts, Component why, boolean ending) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Row::id,
                ItemStack.STREAM_CODEC, Row::wanted,
                ByteBufCodecs.VAR_LONG, Row::amount,
                Parts.STREAM_CODEC, Row::parts,
                ComponentSerialization.STREAM_CODEC, Row::why,
                ByteBufCodecs.BOOL, Row::ending,
                Row::new);

        /** One of each, so that two rows are the same if they look the same. */
        boolean same(Row other) {
            return id == other.id && amount == other.amount && parts.equals(other.parts) && ending == other.ending && why.equals(other.why);
        }
    }

    /** @param made how many of what was wanted have come home */
    public record Parts(long made, float progress) {
        static final StreamCodec<RegistryFriendlyByteBuf, Parts> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Parts::made,
                ByteBufCodecs.FLOAT, Parts::progress,
                Parts::new);
    }

    public static final Type<JobsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "jobs"));

    public static final StreamCodec<RegistryFriendlyByteBuf, JobsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, JobsPayload::containerId,
            Row.STREAM_CODEC.apply(ByteBufCodecs.list()), JobsPayload::rows,
            JobsPayload::new);

    public static void handle(JobsPayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof EddyMenu menu && menu.containerId == payload.containerId) {
            menu.making().receive(payload);
        }
    }

    @Override
    public Type<JobsPayload> type() {
        return TYPE;
    }
}
