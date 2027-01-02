package thaumation.stream;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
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

        private boolean joinsTheSame(Stretch other) {
            return a.equals(other.a) && b.equals(other.b) || a.equals(other.b) && b.equals(other.a);
        }
    }

    /**
     * One thing on its way, as it was when it was last heard of.
     *
     * @param loose its way ends where no stream is joined, as at a golem
     */
    public record Moving(int id, ItemKey look, int colour, List<BlockPos> path, float at, float speed, boolean home, boolean loose) {
        static final StreamCodec<RegistryFriendlyByteBuf, Moving> STREAM_CODEC = StreamCodec.of((buffer, m) -> {
            buffer.writeVarInt(m.id);
            ItemStack.STREAM_CODEC.encode(buffer, m.look.toStack(1));
            buffer.writeMedium(m.colour);
            PATH.encode(buffer, m.path);
            buffer.writeFloat(m.at);
            buffer.writeFloat(m.speed);
            buffer.writeBoolean(m.home);
            buffer.writeBoolean(m.loose);
        }, buffer -> new Moving(buffer.readVarInt(), ItemKey.of(ItemStack.STREAM_CODEC.decode(buffer)), buffer.readUnsignedMedium(),
                PATH.decode(buffer), buffer.readFloat(), buffer.readFloat(), buffer.readBoolean(), buffer.readBoolean()));
    }

    private static final StreamCodec<ByteBuf, List<BlockPos>> PATH = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list());

    private static final int REMEMBERED_TICKS = 40;
    private static final double JUST_LEFT = 1.5;
    /** How long a loose ribbon stays when nothing is on it. */
    private static final int LINGER_TICKS = 40;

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
    private final Map<BlockPos, Long> passed = new HashMap<>();
    private List<Stretch> stretches = List.of();
    /** Ribbons to where no stream is joined, and when each was last of use. */
    private final Map<Stretch, Long> loose = new LinkedHashMap<>();
    private boolean thirsty;
    private int revision;
    private long now;

    public void tick() {
        now++;
        moving.values().removeIf(seen -> {
            boolean over = seen.over(now);
            if (over && !seen.moving.home) {
                passed.put(seen.moving.path.getLast(), now);
            }
            return over;
        });
        passed.values().removeIf(then -> now - then > REMEMBERED_TICKS);
        moving.values().forEach(this::keepLoose);
        if (loose.values().removeIf(then -> now - then > LINGER_TICKS)) {
            revision++;
        }
    }

    private void keepLoose(Seen seen) {
        List<BlockPos> path = seen.moving.path;
        if (seen.moving.loose && loose.put(new Stretch(path.get(path.size() - 2), path.getLast(), true), now) == null) {
            revision++;
        }
    }

    public double now(float partialTick) {
        return now + partialTick;
    }

    /** Ticks since something last went in or out at the Spout there, or less than none if that is long ago. */
    public double sincePassed(BlockPos spout, float partialTick) {
        Long then = passed.get(spout);
        return then == null ? -1 : now - then + partialTick;
    }

    public List<Stretch> stretches() {
        return stretches;
    }

    /** Those too that only last as long as something travels on them. */
    public List<Stretch> allStretches() {
        List<Stretch> all = new ArrayList<>(stretches);
        loose.keySet().stream().filter(stretch -> stretches.stream().noneMatch(stretch::joinsTheSame)).forEach(all::add);
        return all;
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
                Seen seen = new Seen(m, now);
                keepLoose(seen);
                if (moving.put(m.id, seen) == null && m.home && m.at > seen.way.length() - JUST_LEFT) {
                    passed.put(m.path.getLast(), now);
                }
            }
        }
    }
}
