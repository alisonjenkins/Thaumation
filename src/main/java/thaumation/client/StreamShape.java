package thaumation.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import javax.annotation.Nullable;
import org.joml.Vector3f;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.stream.Flow;
import thaumation.stream.SpoutBlock;
import thaumation.stream.Web;

/** Where the streams of one storm run on this client, how busy they are, and where each thing on them is. */
final class StreamShape {
    static final int IDLE = 0x8FF0DA;
    private static final float HEART_TOP = 1.15F;
    private static final float ITEM = 0.62F;
    private static final float LANE = 0.16F;
    private static final int LOOK_AGAIN = 20;
    /** Things on a stream are lit by it. */
    private static final int STREAM_LIGHT = 11;

    /** One stretch between two places. */
    static final class Line {
        final BlockPos a;
        final BlockPos b;
        final StreamCurve curve;
        boolean open;
        /** From 0, a thread, to 1. */
        float busy;
        float red = part(IDLE, 16);
        float green = part(IDLE, 8);
        float blue = part(IDLE, 0);
        private int load;
        private int colour = IDLE;

        private Line(BlockPos a, BlockPos b, StreamCurve curve) {
            this.a = a;
            this.b = b;
            this.curve = curve;
        }

        private void settle(boolean thirsty) {
            float goal = !open ? 0 : Math.min(1, 0.16F + load * 0.45F) * (thirsty ? 0.5F : 1);
            float ease = 1 - (float) Math.exp(-Frames.seconds * 3);
            busy += (goal - busy) * ease;
            int to = load > 0 ? colour : IDLE;
            red += (part(to, 16) - red) * ease;
            green += (part(to, 8) - green) * ease;
            blue += (part(to, 0) - blue) * ease;
            load = 0;
        }
    }

    /** A thing on its way, as it is in this frame. */
    static final class Item {
        ItemStack stack;
        int colour;
        final Vector3f at = new Vector3f();
        final Vector3f heading = new Vector3f();
        float size;
        float turn;
        int light;
    }

    private record Ends(BlockPos a, BlockPos b) {
        private static Ends of(BlockPos a, BlockPos b) {
            return a.compareTo(b) < 0 ? new Ends(a, b) : new Ends(b, a);
        }
    }

    private static final class Spin {
        private float turn;
        private float busy;
    }

    private final BlockPos heart;
    private Map<Ends, Line> byEnds = Map.of();
    private List<Line> lines = List.of();
    private final Map<BlockPos, Spin> spins = new HashMap<>();
    private final List<Item> items = new ArrayList<>();
    private final Vector3f side = new Vector3f();
    private final Vector3f other = new Vector3f();
    private int seen = -1;
    private int revision;
    private long frame = -1;
    private boolean thirsty;
    private AABB bounds;

    StreamShape(BlockPos heart) {
        this.heart = heart.immutable();
        bounds = new AABB(heart);
    }

    /** All places are measured from the lowest corner of the Heart. */
    List<Line> lines() {
        return lines;
    }

    /** Goes up whenever a line runs somewhere else. */
    int revision() {
        return revision;
    }

    List<Item> items() {
        return items;
    }

    boolean thirsty() {
        return thirsty;
    }

    AABB bounds() {
        return bounds;
    }

    /** How far the hoops of a Ring have turned. */
    float turn(BlockPos ring) {
        Spin spin = spins.get(ring);
        return spin == null ? 0 : spin.turn;
    }

    float busy(BlockPos place) {
        Spin spin = spins.get(place);
        return spin == null ? 0 : spin.busy;
    }

    StreamShape update(EddyHeartBlockEntity storm, double seconds) {
        if (frame == Frames.number) {
            return this;
        }
        frame = Frames.number;
        Flow flow = storm.flow();
        thirsty = flow.thirsty();
        if (seen != flow.revision() || frame % LOOK_AGAIN == 0) {
            seen = flow.revision();
            follow(storm.getLevel(), flow);
        }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        carry(storm.getLevel(), flow, flow.now(partial), (float) (seconds % 4096));
        spins.values().forEach(spin -> spin.busy = 0);
        for (Line line : lines) {
            line.settle(thirsty);
            for (BlockPos end : List.of(line.a, line.b)) {
                Spin spin = spins.get(end);
                spin.busy = Math.max(spin.busy, line.busy);
            }
        }
        spins.values().forEach(spin -> spin.turn += Frames.seconds * (0.5F + 4 * spin.busy));
        return this;
    }

    private void follow(Level level, Flow flow) {
        Map<Ends, Line> next = new HashMap<>();
        List<Line> order = new ArrayList<>();
        Map<BlockPos, Vector3f> throughs = throughs(level, flow);
        List<Flow.Stretch> stretches = flow.allStretches();
        boolean moved = stretches.size() != lines.size();
        for (Flow.Stretch stretch : stretches) {
            Ends ends = Ends.of(stretch.a(), stretch.b());
            Line line = byEnds.get(ends);
            StreamCurve curve = new StreamCurve(end(level, ends.a), drops(level, ends.a), leaving(throughs, ends.a, ends.b),
                    end(level, ends.b), drops(level, ends.b), leaving(throughs, ends.b, ends.a));
            if (line == null || !same(line.curve, curve)) {
                Line before = line;
                line = new Line(ends.a, ends.b, curve);
                if (before != null) {
                    line.busy = before.busy;
                }
                moved = true;
            }
            line.open = stretch.open();
            next.put(ends, line);
            order.add(line);
        }
        byEnds = next;
        if (!moved) {
            return;
        }
        lines = List.copyOf(order);
        revision++;
        AABB box = new AABB(heart);
        spins.keySet().retainAll(lines.stream().flatMap(line -> Stream.of(line.a, line.b)).toList());
        for (Line line : lines) {
            spins.computeIfAbsent(line.a, k -> new Spin());
            spins.computeIfAbsent(line.b, k -> new Spin());
            box = box.minmax(new AABB(line.a)).minmax(new AABB(line.b));
        }
        bounds = box.inflate(1.5);
    }

    /** Which way the light goes through each Ring, so that it bends there and has no corner. */
    private Map<BlockPos, Vector3f> throughs(Level level, Flow flow) {
        Map<BlockPos, Vector3f> first = new HashMap<>();
        Map<BlockPos, Vector3f> throughs = new HashMap<>();
        for (Flow.Stretch stretch : flow.stretches()) {
            for (boolean back : new boolean[] {false, true}) {
                BlockPos ring = back ? stretch.b() : stretch.a();
                BlockPos other = back ? stretch.a() : stretch.b();
                if (ring.equals(heart) || drops(level, ring)) {
                    continue;
                }
                Vector3f way = way(ring, other);
                Vector3f before = first.putIfAbsent(ring, way);
                if (before != null && !throughs.containsKey(ring)) {
                    Vector3f through = way.sub(before, new Vector3f());
                    throughs.put(ring, through.lengthSquared() < 0.05F ? way : through.normalize());
                }
            }
        }
        return throughs;
    }

    private static @Nullable Vector3f leaving(Map<BlockPos, Vector3f> throughs, BlockPos ring, BlockPos to) {
        Vector3f through = throughs.get(ring);
        return through == null ? null : way(ring, to).dot(through) < 0 ? new Vector3f(through).negate() : through;
    }

    private static Vector3f way(BlockPos from, BlockPos to) {
        return new Vector3f(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ()).normalize();
    }

    private static boolean same(StreamCurve a, StreamCurve b) {
        return a.at.length == b.at.length && a.at[1].equals(b.at[1]) && a.at[a.at.length - 2].equals(b.at[b.at.length - 2]);
    }

    private static boolean drops(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof SpoutBlock;
    }

    private Vector3f end(Level level, BlockPos pos) {
        BlockPos from = pos.subtract(heart);
        float up = pos.equals(heart) ? HEART_TOP : drops(level, pos) ? 0.95F : 0.5F;
        return new Vector3f(from.getX() + 0.5F, from.getY() + up, from.getZ() + 0.5F);
    }

    private void carry(Level level, Flow flow, double now, float seconds) {
        items.clear();
        for (Flow.Seen seen : flow.moving()) {
            Web.Way<BlockPos> way = seen.way;
            double at = Mth.clamp(seen.at(now), 0, way.length());
            int i = 0;
            while (i < way.path().size() - 2 && way.marks().get(i + 1) < at) {
                i++;
            }
            BlockPos from = way.path().get(i);
            BlockPos to = way.path().get(i + 1);
            Line line = byEnds.get(Ends.of(from, to));
            if (line == null) {
                continue;
            }
            line.load++;
            line.colour = seen.moving.colour();
            double start = way.marks().get(i);
            float part = (float) ((at - start) / Math.max(1e-6, way.marks().get(i + 1) - start));
            boolean backwards = !line.a.equals(from);
            items.add(item(level, line, backwards ? 1 - part : part, backwards != seen.moving.home(), seen,
                    (float) Math.min(at, way.length() - at), seconds));
        }
    }

    private Item item(Level level, Line line, float part, boolean backwards, Flow.Seen seen, float toEnd, float seconds) {
        Item item = new Item();
        line.curve.find(part, item.at, item.heading, side);
        if (backwards) {
            item.heading.negate();
        }
        line.curve.along[0].cross(side, other);
        int id = seen.moving.id();
        float own = id * 2.399963F;
        float clear = Mth.clamp(toEnd * 2, 0, 1);
        float lane = LANE * clear;
        item.at.fma(Mth.cos(own) * lane, side).fma(Mth.sin(own) * lane + 0.05F * clear * Mth.sin(seconds * 2.6F + own), other);
        item.size = ITEM * (0.25F + 0.75F * clear);
        item.turn = seconds * 1.6F + own;
        item.stack = seen.moving.look().toStack(1);
        item.colour = seen.moving.colour();
        BlockPos block = heart.offset(Mth.floor(item.at.x), Mth.floor(item.at.y), Mth.floor(item.at.z));
        int light = LevelRenderer.getLightColor(level, block);
        item.light = LightTexture.pack(Math.max(STREAM_LIGHT, LightTexture.block(light)), LightTexture.sky(light));
        return item;
    }

    private static float part(int colour, int shift) {
        return (colour >> shift & 0xFF) / 255F;
    }
}
