package thaumation.stream;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import thaumation.Config;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.Sightline;
import thaumation.essentia.Essentia;
import thaumation.menu.EddyMenu;
import thaumation.storage.ItemKey;
import thaumation.storage.StormContents;
import thaumation.storage.Vault;

/**
 * All the streams of one Eddy: what is joined, what is on its way, and when each Spout has its turn.
 * The Heart saves it. A thing on its way has left the storm or the chest, and is kept only here.
 */
public final class Streams {
    private static final int SECOND = 20;
    private static final int LINE_CHECK_TICKS = 5;
    private static final int FORGET_TICKS = 6000;
    private static final int POLLS_PER_TICK = 4;
    private static final int MOVING_PER_PACKET = 64;

    private final EddyHeartBlockEntity heart;
    private final Web<BlockPos> web;
    private final Traffic<ItemKey, BlockPos> traffic = new Traffic<>();
    private final Traits traits = new Traits();
    private final Offers offers = new Offers();
    private final Making making;
    private final Deliveries deliveries = new Deliveries();
    /** Players who wait at the Heart for a journey, by its id. */
    private final Map<Integer, EddyMenu> awaited = new HashMap<>();
    private long watchedUntil;
    private final Map<BlockPos, Long> due = new HashMap<>();
    /** Counts the Heart's own ticks, so that nothing arrives while it is not loaded. */
    private long clock;
    private double allowance;
    private int motus;
    /** Items that the Motus already drunk can still move. */
    private int flow;
    private int nextLine;
    private int nextMouth;
    private int shownRevision;
    private boolean shownThirsty = true;

    public Streams(EddyHeartBlockEntity heart) {
        this.heart = heart;
        web = new Web<>(heart.getBlockPos(), Streams::distance);
        making = new Making(this, heart.contents().vault());
    }

    static double distance(BlockPos a, BlockPos b) {
        return Vec3.atLowerCornerOf(a).distanceTo(Vec3.atLowerCornerOf(b));
    }

    public Web<BlockPos> web() {
        return web;
    }

    public Traffic<ItemKey, BlockPos> traffic() {
        return traffic;
    }

    public Offers offers() {
        return offers;
    }

    public Making making() {
        return making;
    }

    /** Somebody looks at the storm, so what is offered has to be up to date. */
    public void watch() {
        if (!watched()) {
            offers.spouts().forEach(due::remove);
        }
        watchedUntil = clock + SECOND;
    }

    boolean watched() {
        return clock < watchedUntil;
    }

    static Web.Way<BlockPos> way(List<BlockPos> path) {
        return Web.Way.along(path, Streams::distance);
    }

    // ---- what players see ----

    public void showNews(ServerLevel level) {
        List<CustomPacketPayload> news = new ArrayList<>();
        if (web.revision() != shownRevision || thirsty() != shownThirsty) {
            shownRevision = web.revision();
            shownThirsty = thirsty();
            news.add(stretches());
        }
        addMoving(news, traffic.drainNews(), false);
        for (CustomPacketPayload p : news) {
            PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(heart.getBlockPos()), p);
        }
    }

    public void showAll(ServerPlayer player) {
        if (web.size() > 0 || !traffic.isEmpty()) {
            all().forEach(p -> PacketDistributor.sendToPlayer(player, p));
        }
    }

    public List<CustomPacketPayload> all() {
        List<CustomPacketPayload> all = new ArrayList<>(List.of(stretches()));
        addMoving(all, List.copyOf(traffic.journeys()), true);
        return all;
    }

    private StretchesPayload stretches() {
        return new StretchesPayload(heart.getBlockPos(), web.joins().stream()
                .map(join -> new Flow.Stretch(join.getKey(), join.getValue(), web.open(join.getKey(), join.getValue()))).toList(), thirsty());
    }

    private void addMoving(List<CustomPacketPayload> out, List<Traffic.Journey<ItemKey, BlockPos>> journeys, boolean reset) {
        for (int i = 0; i < journeys.size(); i += MOVING_PER_PACKET) {
            out.add(new MovingPayload(heart.getBlockPos(), reset && i == 0,
                    journeys.subList(i, Math.min(journeys.size(), i + MOVING_PER_PACKET)).stream().map(this::moving).toList()));
        }
    }

    private Flow.Moving moving(Traffic.Journey<ItemKey, BlockPos> j) {
        Traits.Trait trait = traits(j.item());
        return new Flow.Moving(j.id(), trait.look(), trait.colour(), j.way().path(), (float) j.at(clock), (float) j.speed(), j.home(), j.target().equals(j.way().end()));
    }

    public long clock() {
        return clock;
    }

    EddyHeartBlockEntity heart() {
        return heart;
    }

    Level level() {
        return heart.getLevel();
    }

    Vault<ItemKey> vault() {
        return heart.contents().vault();
    }

    Traits.Trait traits(ItemKey key) {
        return traits.of(key, level());
    }

    public void tick(ServerLevel level) {
        clock++;
        making.tick(level);
        if (web.size() == 0 && traffic.isEmpty()) {
            deliveries.clear("the Heart has no Ring yet");
            return;
        }
        if (clock % SECOND == 0) {
            dropLost(level);
        }
        if (clock % LINE_CHECK_TICKS == 0) {
            checkNextLine(level);
        }
        if (clock % FORGET_TICKS == 0) {
            traits.forget();
        }
        for (var j = traffic.arrived(clock); j != null; j = traffic.arrived(clock)) {
            land(level, j);
        }
        if (heart.awake()) {
            drinkFromNext(level);
        }
        double rate = heart.streamRate();
        allowance = Math.min(rate, allowance + rate / SECOND / slowness());
        for (int i = 0; i < POLLS_PER_TICK && allowance > 0 && traffic.size() < Config.STREAM_JOURNEYS.get(); i++) {
            // The first turn goes to whoever has waited longest, so that nobody waits for ever.
            if (!deliveries.serveInTurn(level, this) && !(i > 0 && serveNext(level, true)) && !serveNext(level, false)
                    && !deliveries.serve(level, this)) {
                break;
            }
        }
    }

    // ---- what is joined ----

    void join(BlockPos a, boolean aIsEnd, BlockPos b, boolean bIsEnd) {
        web.join(a.immutable(), aIsEnd, b.immutable(), bIsEnd);
        wake();
        rewoven();
    }

    void part(ServerLevel level, BlockPos a, BlockPos b) {
        traffic.cut(a, b, clock);
        release(level, web.part(a, b));
        rewoven();
    }

    void lose(ServerLevel level, BlockPos place) {
        if (web.contains(place)) {
            List.copyOf(web.neighbours(place)).forEach(other -> traffic.cut(place, other, clock));
            release(level, web.remove(place));
            rewoven();
        }
    }

    /** For when the Heart goes. */
    public void letGo(ServerLevel level) {
        List<BlockPos> places = List.copyOf(web.places());
        web.clear();
        release(level, places);
    }

    private void release(ServerLevel level, Collection<BlockPos> places) {
        for (BlockPos place : places) {
            due.remove(place);
            offers.drop(place);
            making.forget(place);
            if (level.isLoaded(place) && level.getBlockEntity(place) instanceof StreamNodeBlockEntity node && heart.getBlockPos().equals(node.heart())) {
                node.setHeart(null);
            }
        }
    }

    private void rewoven() {
        heart.streamsChanged();
    }

    /** One in a chunk that is not loaded still counts. */
    private void dropLost(ServerLevel level) {
        for (BlockPos place : List.copyOf(web.places())) {
            if (!place.equals(web.root()) && level.isLoaded(place)
                    && !(level.getBlockEntity(place) instanceof StreamNodeBlockEntity node && heart.getBlockPos().equals(node.heart()))) {
                lose(level, place);
            }
        }
    }

    private void checkNextLine(ServerLevel level) {
        var joins = web.joins();
        if (joins.isEmpty()) {
            return;
        }
        nextLine = (nextLine + 1) % joins.size();
        BlockPos a = joins.get(nextLine).getKey();
        BlockPos b = joins.get(nextLine).getValue();
        if (Sightline.loaded(level, a, b) && web.setOpen(a, b, Sightline.clear(level, a, b))) {
            if (!web.open(a, b)) {
                traffic.cut(a, b, clock);
            }
            wake();
            rewoven();
        }
    }

    // ---- Motus ----

    public int motus() {
        return motus;
    }

    int thirst() {
        return web.size() == 0 || !heart.awake() ? 0 : Math.max(0, Config.STREAM_MOTUS.get() - motus);
    }

    public boolean thirsty() {
        return motus == 0 && flow == 0;
    }

    int drink(int amount, boolean simulate) {
        int drunk = Math.min(amount, thirst());
        if (!simulate && drunk > 0) {
            boolean news = thirsty();
            motus += drunk;
            if (news) {
                traffic.quicken(speed(), clock);
                rewoven();
            } else {
                heart.setChanged();
            }
        }
        return drunk;
    }

    private void drinkFromNext(ServerLevel level) {
        if (thirst() == 0) {
            return;
        }
        List<BlockPos> mouths = web.places().stream().filter(place -> !web.isEnd(place)).toList();
        nextMouth = (nextMouth + 1) % mouths.size();
        BlockPos mouth = mouths.get(nextMouth);
        if (level.isLoaded(mouth)) {
            Essentia.draw(level, mouth, new MotusMouth(this), MotusMouth::isMotus);
        }
    }

    private double slowness() {
        return thirsty() ? Config.STREAM_THIRST.get() : 1;
    }

    private double speed() {
        return Config.STREAM_SPEED.get() / SECOND / slowness();
    }

    private void spend(int items) {
        allowance -= items;
        boolean wasThirsty = thirsty();
        if (flow < items && motus > 0) {
            motus--;
            flow += Config.STREAM_ITEMS_PER_MOTUS.get();
        }
        flow = Math.max(0, flow - items);
        if (thirsty() != wasThirsty) {
            rewoven();
        }
    }

    // ---- what is on its way ----

    /** Sends up to {@code amount} from the storm, for which the target must have room. */
    boolean send(ItemKey key, int amount, Web.Way<BlockPos> way, BlockPos target) {
        return post(key, amount, way, target) != null;
    }

    /** As above. Null if the storm has none. Whoever calls this must have been given a turn. */
    @Nullable
    public Traffic.Journey<ItemKey, BlockPos> post(ItemKey key, int amount, Web.Way<BlockPos> way, BlockPos target) {
        var entry = vault().entry(key);
        int taken = entry == null ? 0 : (int) vault().send(entry.id(), amount);
        if (taken == 0) {
            return null;
        }
        var journey = traffic.send(key, taken, way, target, speed(), clock);
        spend(taken);
        heart.setChanged();
        return journey;
    }

    /**
     * Brings home up to so many that somebody holds, if the storm has room. Null if none could set out. Whoever calls
     * this must have been given a turn.
     *
     * @param give lets go of as many of what it is shown as it can
     */
    @Nullable
    public Traffic.Journey<ItemKey, BlockPos> bringHome(ServerLevel level, ItemKey key, int amount, Web.Way<BlockPos> way,
            UnaryOperator<ItemStack> give) {
        int room = heart.contents().canSave(key, level.registryAccess()) ? (int) vault().expect(key, amount) : 0;
        int got = room == 0 ? 0 : give.apply(key.toStack(room)).getCount();
        vault().settle(key, room - got);
        return got == 0 ? null : fetch(key, got, way, way.end());
    }

    /** How many things are on their way to there. */
    public int onTheWay(BlockPos target) {
        return coming(target).values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Asks for something by name. False if too many wait already. */
    public boolean ask(Delivery delivery) {
        return deliveries.ask(delivery);
    }

    /** A way to somewhere that no stream is joined to, or null. */
    @Nullable
    public Web.Way<BlockPos> wayTo(ServerLevel level, BlockPos to) {
        return Deliveries.wayTo(level, this, to);
    }

    /** Sends what a job has just taken from the storm. */
    void sendFor(int errand, ItemKey key, int count, Web.Way<BlockPos> way, BlockPos target) {
        traffic.send(key, count, way, target, speed(), clock, errand);
        spend(count);
        heart.setChanged();
    }

    /** Carries home what was just taken from a target. The storm must have been told to expect it. */
    Traffic.Journey<ItemKey, BlockPos> fetch(ItemKey key, int amount, Web.Way<BlockPos> way, BlockPos target) {
        return fetch(key, amount, way, target, 0);
    }

    Traffic.Journey<ItemKey, BlockPos> fetch(ItemKey key, int amount, Web.Way<BlockPos> way, BlockPos target, int errand) {
        var journey = traffic.fetch(key, amount, way, target, speed(), clock, errand);
        spend(amount);
        heart.setChanged();
        return journey;
    }

    /** Sends for up to a stack of something offered, to hand to whoever looks at the storm through {@code menu}. Returns how many have set out. */
    public int sendFor(ServerLevel level, ItemKey key, int amount, EddyMenu menu) {
        return sendFor(level, key, amount, 0, journey -> awaited.put(journey.id(), menu));
    }

    /** As above, for a job. */
    int sendFor(ServerLevel level, ItemKey key, int amount, int errand) {
        return sendFor(level, key, amount, errand, journey -> {
        });
    }

    private int sendFor(ServerLevel level, ItemKey key, int amount, int errand, Consumer<Traffic.Journey<ItemKey, BlockPos>> sent) {
        int coming = 0;
        for (BlockPos place : offers.spoutsWith(key)) {
            SpoutBlockEntity spout = spout(level, place);
            var journey = spout == null ? null : spout.work().bring(level, this, key, Math.min(amount, key.maxStackSize()) - coming, errand);
            if (journey != null) {
                sent.accept(journey);
                coming += journey.count();
            }
            if (coming >= Math.min(amount, key.maxStackSize())) {
                break;
            }
        }
        return coming;
    }

    private void land(ServerLevel level, Traffic.Journey<ItemKey, BlockPos> j) {
        if (j.home()) {
            vault().arrive(j.item(), j.count());
            making.home(j.errand(), j.item(), j.count());
            deliveries.turnedBack(j.id());
            EddyMenu menu = awaited.remove(j.id());
            if (menu != null) {
                menu.handOver(j.item(), j.count());
            }
        } else {
            int delivered = deliveries.land(level, this, j);
            if (delivered < 0) {
                SpoutBlockEntity spout = spout(level, j.way().end());
                delivered = spout == null ? 0 : spout.work().receive(level, this, j.item(), j.count(), j.target(), j.errand());
            }
            if (delivered > 0) {
                vault().settle(j.item(), delivered);
                making.jobs().delivered(j.errand(), j.item(), delivered, clock);
            }
            if (delivered < j.count()) {
                traffic.turn(j, j.count() - delivered, clock);
            }
        }
        heart.setChanged();
    }

    /** What each target has been sent and not yet been given. */
    Map<ItemKey, Integer> coming(BlockPos target) {
        Map<ItemKey, Integer> coming = new HashMap<>();
        for (var j : traffic.journeys()) {
            if (!j.home() && j.target().equals(target)) {
                coming.merge(j.item(), j.count(), Integer::sum);
            }
        }
        return coming;
    }

    /** What is on its way home from a target, or from all if that is null. */
    Map<ItemKey, Integer> comingHome(@Nullable BlockPos target) {
        Map<ItemKey, Integer> coming = new HashMap<>();
        for (var j : traffic.journeys()) {
            if (j.home() && j.errand() == 0 && (target == null || j.target().equals(target))) {
                coming.merge(j.item(), j.count(), Integer::sum);
            }
        }
        return coming;
    }

    /** Puts everything that is on its way back in the storm, for when the Heart goes. */
    public void gather() {
        awaited.clear();
        deliveries.clear();
        traffic.gather(j -> vault().arrive(j.item(), j.count()));
        making.end();
    }

    /** For commands that empty the Heart. */
    public void clear() {
        awaited.clear();
        deliveries.clear();
        offers.clear();
        making.clear();
        traffic.gather(j -> {
        });
    }

    // ---- Spouts ----

    /** Null if it is not loaded or not ours. */
    @Nullable
    public SpoutBlockEntity spout(ServerLevel level, BlockPos place) {
        return web.contains(place) && level.isLoaded(place) && level.getBlockEntity(place) instanceof SpoutBlockEntity spout
                && heart.getBlockPos().equals(spout.heart()) ? spout : null;
    }

    public List<SpoutBlockEntity> spouts(ServerLevel level) {
        List<SpoutBlockEntity> found = new ArrayList<>();
        for (BlockPos place : web.places()) {
            SpoutBlockEntity spout = web.isEnd(place) ? spout(level, place) : null;
            if (spout != null) {
                found.add(spout);
            }
        }
        return found;
    }

    /** Lets every Spout look again soon. */
    public void wake() {
        due.clear();
    }

    void wake(BlockPos spout) {
        due.remove(spout);
    }

    /** Gives a turn to the Spout that has waited longest, or to the one among those that work for a job. */
    private boolean serveNext(ServerLevel level, boolean jobsOnly) {
        BlockPos next = null;
        long soonest = clock + 1;
        for (BlockPos place : web.places()) {
            if (web.isEnd(place)) {
                long when = due.getOrDefault(place, 0L);
                if (when < soonest && (!jobsOnly || making.taskAt(place) != null)) {
                    soonest = when;
                    next = place;
                }
            }
        }
        if (next == null) {
            return false;
        }
        SpoutBlockEntity spout = spout(level, next);
        if (spout == null) {
            offers.drop(next);
            making.forget(next);
        }
        due.put(next, clock + (spout == null ? SECOND : spout.work().poll(level, this)));
        return true;
    }

    // ---- saving ----

    public void save(CompoundTag into, HolderLookup.Provider registries) {
        if (web.size() == 0 && traffic.isEmpty() && motus == 0) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("at", NbtUtils.writeBlockPos(heart.getBlockPos()));
        tag.putInt("motus", motus);
        tag.putInt("flow", flow);
        ListTag joins = new ListTag();
        for (var join : web.joins()) {
            CompoundTag saved = new CompoundTag();
            saved.putLong("a", join.getKey().asLong());
            saved.putLong("b", join.getValue().asLong());
            saved.putBoolean("a_end", web.isEnd(join.getKey()));
            saved.putBoolean("b_end", web.isEnd(join.getValue()));
            saved.putBoolean("open", web.open(join.getKey(), join.getValue()));
            joins.add(saved);
        }
        tag.put("joins", joins);
        ListTag journeys = new ListTag();
        for (var j : traffic.journeys()) {
            CompoundTag saved = StormContents.write(j.item(), j.count(), registries);
            saved.putLongArray("way", j.way().path().stream().mapToLong(BlockPos::asLong).toArray());
            saved.putLong("target", j.target().asLong());
            saved.putBoolean("home", j.home());
            saved.putDouble("at", j.at(clock));
            saved.putDouble("speed", j.speed());
            if (j.errand() != 0) {
                saved.putInt("errand", j.errand());
            }
            journeys.add(saved);
        }
        tag.put("journeys", journeys);
        making.save(tag, registries);
        into.put("streams", tag);
    }

    /** After the storm itself. A Heart that was copied to another place starts without streams. */
    public void load(CompoundTag from, HolderLookup.Provider registries) {
        web.clear();
        clear();
        due.clear();
        CompoundTag tag = from.getCompound("streams");
        motus = tag.getInt("motus");
        flow = tag.getInt("flow");
        boolean here = NbtUtils.readBlockPos(tag, "at").filter(heart.getBlockPos()::equals).isPresent();
        if (here) {
            for (Tag join : tag.getList("joins", Tag.TAG_COMPOUND)) {
                CompoundTag saved = (CompoundTag) join;
                BlockPos a = BlockPos.of(saved.getLong("a"));
                BlockPos b = BlockPos.of(saved.getLong("b"));
                web.join(a, saved.getBoolean("a_end"), b, saved.getBoolean("b_end"));
                web.setOpen(a, b, saved.getBoolean("open"));
            }
        }
        for (Tag journey : tag.getList("journeys", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) journey;
            heart.contents().read(saved, registries, (key, count) -> {
                long[] path = saved.getLongArray("way");
                if (!here || path.length < 2 || !(saved.getDouble("speed") > 0)) {
                    vault().restore(key, count);
                    return;
                }
                var way = way(Arrays.stream(path).mapToObj(BlockPos::of).toList());
                vault().depart(key, count);
                traffic.resume(key, (int) count, way, BlockPos.of(saved.getLong("target")), saved.getBoolean("home"),
                        saved.getDouble("at"), saved.getDouble("speed"), clock, saved.getInt("errand"));
            });
        }
        if (here) {
            making.load(tag, registries);
        }
    }
}
