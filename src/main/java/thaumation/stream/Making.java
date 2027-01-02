package thaumation.stream;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.engine.EngineCrafts;
import thaumation.engine.EngineState;
import thaumation.making.Craft;
import thaumation.making.Craft.Need;
import thaumation.making.Job;
import thaumation.making.Job.Task;
import thaumation.making.Jobs;
import thaumation.making.Plan;
import thaumation.making.Planner;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;

/** What a Gyre can have made, and what it is having made. The Spouts with a Sigil of Making do the work. */
public final class Making {
    private static final int SECOND = 20;
    private static final int RETRY_TICKS = 200;
    /** How long a job that was called off waits for what makers may still bring. */
    private static final int ENDING_TICKS = 600;
    private static final int REMEMBERED = 256;

    private record Known(Object setting, List<Craft<ItemKey, BlockPos>> crafts) {
    }

    private final Streams streams;
    private final Jobs<ItemKey, BlockPos> jobs;
    private final Map<BlockPos, Known> known = new HashMap<>();
    private final Map<ItemKey, Integer> ids = new LinkedHashMap<>();
    private Map<Integer, ItemKey> makeable = Map.of();
    /** Of the last jobs that are over, whether all was made. Not saved. */
    private final Map<Integer, Boolean> over = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Boolean> eldest) {
            return size() > REMEMBERED;
        }
    };
    private int nextId = 1;
    private int revision;
    private boolean relearnt;

    Making(Streams streams, Vault<ItemKey> vault) {
        this.streams = streams;
        jobs = new Jobs<>(vault);
    }

    public Jobs<ItemKey, BlockPos> jobs() {
        return jobs;
    }

    // ---- what can be made ----

    /** What a maker makes, found out anew only if its setting has changed. */
    List<Craft<ItemKey, BlockPos>> learn(ServerLevel level, SpoutBlockEntity spout, Target target) {
        BlockPos place = spout.getBlockPos();
        Object setting = target.engine() != null ? EngineCrafts.setting(level, target.engine()) : List.of(spout.takes(), spout.gives());
        Known before = known.get(place);
        if (before != null && before.setting.equals(setting)) {
            return before.crafts;
        }
        List<Craft<ItemKey, BlockPos>> crafts = target.engine() != null ? EngineCrafts.of(level, target.engine(), place) : shown(spout);
        known.put(place.immutable(), new Known(setting, crafts));
        relearnt = true;
        return crafts;
    }

    private static List<Craft<ItemKey, BlockPos>> shown(SpoutBlockEntity spout) {
        if (spout.takes().isEmpty() || spout.gives().isEmpty()) {
            return List.of();
        }
        Portion result = spout.gives().getFirst();
        Map<ItemKey, Integer> leftovers = new HashMap<>();
        spout.gives().stream().skip(1).forEach(more -> leftovers.merge(more.item(), more.count(), Integer::sum));
        return List.of(new Craft<>(spout.getBlockPos().immutable(), spout.takes().stream().map(p -> new Need<>(List.of(p.item()), p.count())).toList(),
                result.item(), result.count(), leftovers, 0));
    }

    void forget(BlockPos place) {
        relearnt |= known.remove(place) != null;
    }

    private void count() {
        relearnt = false;
        Map<Integer, ItemKey> now = new LinkedHashMap<>();
        known.values().forEach(k -> k.crafts.forEach(craft -> now.put(ids.computeIfAbsent(craft.result(), key -> nextId++), craft.result())));
        if (!now.equals(makeable)) {
            makeable = now;
            revision++;
        }
    }

    /** What can be made, by an id of its own. */
    public Map<Integer, ItemKey> makeable() {
        return makeable;
    }

    /** Changes whenever {@link #makeable} does. */
    public int revision() {
        return revision;
    }

    // ---- planning ----

    /** Thinks beside the game, and then tells {@code then} on the server's own thread, unless the storm has gone meanwhile. */
    public void plan(ServerLevel level, ItemKey wanted, long amount, Consumer<Plan<ItemKey, BlockPos>> then) {
        Map<ItemKey, Long> stock = new HashMap<>();
        Vault<ItemKey> vault = streams.vault();
        vault.entries().forEach(entry -> stock.put(entry.key(), vault.free(entry.key())));
        offered().forEach((key, count) -> stock.merge(key, count, Long::sum));
        stock.values().removeIf(count -> count <= 0);
        Map<BlockPos, Integer> burdens = jobs.burdens();
        List<Known> makers = List.copyOf(known.values());
        Planner.Limits limits = new Planner.Limits(Config.MAKING_DEPTH.get(), Config.MAKING_STEPS.get(), Config.MAKING_TRIES.get());
        CompletableFuture.supplyAsync(() -> {
            List<Craft<ItemKey, BlockPos>> crafts = new ArrayList<>();
            makers.forEach(maker -> maker.crafts.forEach(craft -> crafts.add(craft.burdened(burdens.getOrDefault(craft.maker(), 0)))));
            return Planner.plan(crafts, stock, wanted, amount, limits);
        }, Util.backgroundExecutor()).exceptionally(problem -> {
            Thaumation.LOG.error("Could not work out how to make {}", wanted, problem);
            return new Plan<>(wanted, amount, Plan.Outcome.TOO_LARGE, List.of(), Map.of(), Map.of());
        }).thenAcceptAsync(plan -> {
            if (!streams.heart().isRemoved() && streams.heart().gyre()) {
                then.accept(plan);
            }
        }, level.getServer()).exceptionally(problem -> {
            Thaumation.LOG.error("Could not use the plan for {}", wanted, problem);
            return null;
        });
    }

    /** What Spouts offer, without what jobs will send for. */
    private Map<ItemKey, Long> offered() {
        Map<ItemKey, Long> offered = new HashMap<>();
        streams.offers().amounts().forEach((id, count) -> offered.put(streams.offers().key(id), count));
        jobs.lacks().forEach((key, count) -> offered.computeIfPresent(key, (k, there) -> Math.max(0, there - count)));
        return offered;
    }

    /** Null if the storm is too busy, or no longer has what the plan counts on. */
    @Nullable
    public Job<ItemKey, BlockPos> begin(Plan<ItemKey, BlockPos> plan, UUID owner, @Nullable BlockPos keeper) {
        if (!streams.heart().gyre() || tooBusy()) {
            return null;
        }
        Job<ItemKey, BlockPos> job = jobs.start(plan, offered(), owner, keeper, streams.clock());
        if (job != null) {
            streams.wake();
            streams.heart().setChanged();
        }
        return job;
    }

    public boolean tooBusy() {
        return jobs.all().size() >= Config.MAKING_JOBS.get();
    }

    public void cancel(ServerLevel level, Job<ItemKey, BlockPos> job) {
        List<Task<ItemKey, BlockPos>> tasks = List.copyOf(job.tasks());
        jobs.cancel(job, streams.clock());
        over.put(job.id(), false);
        for (Task<ItemKey, BlockPos> task : tasks) {
            streams.traffic().callBack(task.errand(), streams.clock());
        }
        streams.wake();
        streams.heart().setChanged();
    }

    /** Whether a job that is over was done, or else called off. Null if nobody remembers. */
    @Nullable
    public Boolean wasDone(int job) {
        return over.get(job);
    }

    /** How many of a thing the storm has, or will have, that no job needs. */
    long inHand(ItemKey key) {
        long sum = streams.vault().free(key) + streams.comingHome(null).getOrDefault(key, 0);
        for (Job<ItemKey, BlockPos> job : jobs.all()) {
            if (job.wanted().equals(key) && !job.ending()) {
                sum += Math.max(0, job.amount() - job.made());
            }
        }
        return sum;
    }

    // ---- at work ----

    /** So many have come into the storm. */
    void home(int errand, ItemKey key, int count) {
        if (errand != 0) {
            jobs.returned(errand, key, count, retryAt());
        }
        jobs.arrived(errand, key, count, streams.clock());
    }

    /** Somebody brought these to the Heart themselves, perhaps from a maker that throws things out. */
    public void brought(ItemKey key, int count) {
        if (!jobs.isEmpty()) {
            jobs.arrived(0, key, count, streams.clock());
        }
    }

    void tick(ServerLevel level) {
        if (relearnt) {
            count();
        }
        if (jobs.isEmpty()) {
            return;
        }
        if (!streams.heart().gyre()) {
            if (streams.heart().awake()) {
                jobs.clear();
            }
            return;
        }
        if (streams.clock() % SECOND != 0) {
            return;
        }
        int before = jobs.revision();
        for (Job<ItemKey, BlockPos> job : List.copyOf(jobs.all())) {
            if (job.keeper() != null && !job.ending() && outdated(level, job)) {
                cancel(level, job);
            }
            if (job.ending()) {
                job.tasks().stream().filter(task -> !level.isLoaded(task.craft().maker())).forEach(task -> jobs.outOfSight(task, streams.clock()));
            }
        }
        for (Job<ItemKey, BlockPos> job : jobs.all()) {
            jobs.supply(job);
            for (Map.Entry<ItemKey, Long> lack : List.copyOf(job.lacks().entrySet())) {
                int coming = streams.sendFor(level, lack.getKey(), (int) Math.min(Integer.MAX_VALUE, lack.getValue()), job.errand());
                if (coming > 0) {
                    jobs.sentFor(job, lack.getKey(), coming);
                }
            }
        }
        for (Job<ItemKey, BlockPos> job : jobs.finish(streams.clock(), ENDING_TICKS)) {
            over.put(job.id(), true);
            ServerPlayer owner = job.keeper() != null ? null : level.getServer().getPlayerList().getPlayer(job.owner());
            if (owner != null) {
                owner.displayClientMessage(Component.translatable("message.thaumation.making.done", job.amount(), job.wanted().toStack(1).getHoverName()), true);
            }
        }
        if (jobs.revision() != before) {
            streams.heart().setChanged();
        }
    }

    /** Whether a Spout that asked for this by itself no longer wants it so. Players decide for themselves. */
    private boolean outdated(ServerLevel level, Job<ItemKey, BlockPos> job) {
        if (level.isLoaded(job.keeper())) {
            SpoutBlockEntity keeper = streams.spout(level, job.keeper());
            if (keeper == null || keeper.sigil() != Sigil.MAKE || keeper.stock() == 0) {
                return true;
            }
        }
        return job.tasks().stream().anyMatch(task -> known.containsKey(task.craft().maker()) && !serves(task));
    }

    @Nullable
    Task<ItemKey, BlockPos> taskAt(BlockPos place) {
        return jobs.isEmpty() ? null : jobs.at(place);
    }

    /** All that was begun there and is not done. */
    List<Task<ItemKey, BlockPos>> begunAt(BlockPos place) {
        List<Task<ItemKey, BlockPos>> begun = new ArrayList<>();
        for (Job<ItemKey, BlockPos> job : jobs.all()) {
            for (Task<ItemKey, BlockPos> task : job.tasks()) {
                if (task.begun() > 0 && !task.finished() && task.craft().maker().equals(place)) {
                    begun.add(task);
                }
            }
        }
        return begun;
    }

    Job<ItemKey, BlockPos> jobOf(Task<ItemKey, BlockPos> task) {
        return jobs.all().stream().filter(job -> job.tasks().contains(task)).findFirst().orElseThrow();
    }

    /** Whether a maker still does what it did when this errand was planned. */
    boolean serves(BlockPos place, int errand) {
        return begunAt(place).stream().anyMatch(task -> task.errand() == errand && serves(task));
    }

    private boolean serves(Task<ItemKey, BlockPos> task) {
        Known maker = known.get(task.craft().maker());
        return maker != null && maker.crafts.contains(task.craft());
    }

    boolean silent(Task<ItemKey, BlockPos> task) {
        return !task.due().isEmpty() && streams.clock() - task.lastNews() > Config.MAKING_PATIENCE.get();
    }

    long retryAt() {
        return streams.clock() + RETRY_TICKS;
    }

    // ---- what players are told ----

    /** What a step does or waits for, in a few words. */
    public Component why(ServerLevel level, Job<ItemKey, BlockPos> job, Task<ItemKey, BlockPos> task) {
        SpoutBlockEntity spout = streams.spout(level, task.craft().maker());
        if (job.ending()) {
            return say("ending");
        }
        if (spout == null) {
            return say("gone");
        }
        Target target = spout.target();
        if (target != null && !serves(task) && known.containsKey(spout.getBlockPos())) {
            EngineState state = target.engine() == null ? null : target.engine().state();
            return state == EngineState.OWNER_AWAY || state == EngineState.RESEARCH ? state.message() : say("changed");
        }
        if (spout.waitsFor().calls() && (target == null || target.engine() == null || spout.waitsFor() != Wait.SILENT)) {
            return spout.waitsFor().message();
        }
        if (task.due().isEmpty()) {
            Task<ItemKey, BlockPos> now = jobs.at(task.craft().maker());
            if (now != null && now != task) {
                return say("busy");
            }
            for (Need<ItemKey> need : task.craft().needs()) {
                for (ItemKey key : need.options()) {
                    if (job.lacks().containsKey(key)) {
                        return Component.translatable("message.thaumation.making.lacks", key.toStack(1).getHoverName());
                    }
                }
            }
            return say("before");
        }
        if (!task.owed().isEmpty() || !task.travelling().isEmpty()) {
            return say("coming");
        }
        EngineState state = target == null || target.engine() == null ? EngineState.WORKING : target.engine().state();
        if (state != EngineState.WORKING) {
            return state.message();
        }
        return silent(task) ? Wait.SILENT.message() : say("at_work");
    }

    private static Component say(String key) {
        return Component.translatable("message.thaumation.making." + key);
    }

    /** The name of the device that a maker serves. */
    public Component nameOf(ServerLevel level, BlockPos maker) {
        SpoutBlockEntity spout = streams.spout(level, maker);
        Target target = spout == null ? null : spout.target();
        return target == null ? Component.translatable("block.thaumation.spout") : target.state().getBlock().getName();
    }

    // ---- saving ----

    void save(CompoundTag into, HolderLookup.Provider registries) {
        if (!jobs.isEmpty()) {
            into.put("making", SavedJobs.write(jobs.save(), registries));
        }
    }

    void load(CompoundTag from, HolderLookup.Provider registries) {
        Map<Integer, Map<ItemKey, Long>> onTheWay = new HashMap<>();
        for (var j : streams.traffic().journeys()) {
            if (j.errand() != 0) {
                onTheWay.computeIfAbsent(j.errand(), e -> new HashMap<>()).merge(j.item(), (long) j.count(), Long::sum);
            }
        }
        jobs.load(SavedJobs.read(from.getCompound("making"), registries), onTheWay, streams.clock());
    }

    void clear() {
        known.clear();
        jobs.forget();
        relearnt = true;
    }

    /** What is on its way comes into the storm by another way, and nothing is promised any more. */
    void end() {
        jobs.clear();
    }
}
