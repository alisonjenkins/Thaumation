package thaumation.stream;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import thaumation.storage.ItemKey;

/** What a player sees of the streams of one Eddy. It is only for show. */
public final class Flow {
    /** One stretch of stream between two joined places. */
    public record Stretch(BlockPos a, BlockPos b, boolean open) {
        static final StreamCodec<RegistryFriendlyByteBuf, Stretch> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Stretch::a, BlockPos.STREAM_CODEC, Stretch::b, ByteBufCodecs.BOOL, Stretch::open, Stretch::new);
    }

    /** One thing on its way, as it was when it was last heard of. */
    public record Moving(int id, ItemKey look, int colour, List<BlockPos> path, float at, float speed, boolean home) {
        static final StreamCodec<RegistryFriendlyByteBuf, Moving> STREAM_CODEC = StreamCodec.of((buffer, m) -> {
            buffer.writeVarInt(m.id);
            ItemStack.STREAM_CODEC.encode(buffer, m.look.toStack(1));
            buffer.writeMedium(m.colour);
            PATH.encode(buffer, m.path);
            buffer.writeFloat(m.at);
            buffer.writeFloat(m.speed);
            buffer.writeBoolean(m.home);
        }, buffer -> new Moving(buffer.readVarInt(), ItemKey.of(ItemStack.STREAM_CODEC.decode(buffer)), buffer.readUnsignedMedium(),
                PATH.decode(buffer), buffer.readFloat(), buffer.readFloat(), buffer.readBoolean()));
    }

    private static final StreamCodec<ByteBuf, List<BlockPos>> PATH = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list());

    public static final class Seen {
        public final Moving moving;
        public final Web.Way<BlockPos> way;
        private final long since;

        private Seen(Moving moving, long since) {
            this.moving = moving;
            this.way = Streams.way(moving.path);
            this.since = since;
        }

        /** How far from the Heart it is, past either end of its way once it is there. */
        public double at(double now) {
            double gone = (now - since) * moving.speed;
            return moving.home ? moving.at - gone : moving.at + gone;
        }

        private boolean over(long now) {
            double at = at(now);
            return moving.home ? at < 0 : at > way.length();
        }
    }

    private final Map<Integer, Seen> moving = new HashMap<>();
    private List<Stretch> stretches = List.of();
    private boolean thirsty;
    private int revision;
    private long now;

    public void tick() {
        now++;
        moving.values().removeIf(seen -> seen.over(now));
    }

    public double now(float partialTick) {
        return now + partialTick;
    }

    public List<Stretch> stretches() {
        return stretches;
    }

    /** Goes up whenever other places are joined. */
    public int revision() {
        return revision;
    }

    /** What goggles show at any place of these streams. */
    public List<Component> readout() {
        return thirsty ? List.of(Component.translatable("message.thaumation.stream.no_motus").withColor(SpoutBlockEntity.AMBER)) : List.of();
    }

    public boolean thirsty() {
        return thirsty;
    }

    public Collection<Seen> moving() {
        return moving.values();
    }

    public void receive(StretchesPayload payload) {
        stretches = List.copyOf(payload.stretches());
        thirsty = payload.thirsty();
        revision++;
    }

    public void receive(MovingPayload payload) {
        if (payload.reset()) {
            moving.clear();
        }
        for (Moving m : payload.moving()) {
            if (m.path.size() > 1) {
                moving.put(m.id, new Seen(m, now));
            }
        }
    }
}
