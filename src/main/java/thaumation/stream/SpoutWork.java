package thaumation.stream;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Config;
import thaumation.engine.EngineCrafts;
import thaumation.making.Craft;
import thaumation.making.Craft.Need;
import thaumation.making.Job;
import thaumation.making.Job.Task;
import thaumation.making.Jobs;
import thaumation.making.Plan;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;

/** What a Spout does on its turn. None of it is saved: it is all found out again. */
final class SpoutWork {
    private static final int MAX_SLOTS = 2048;
    private static final int MAX_REFUSED = 8;
    private static final int MAX_TRIES = 16;
    private static final int BACK_OFF_TICKS = 600;
    /** Between two looks at what is offered, while a player looks at the storm. */
    private static final int WATCHED_TICKS = 20;

    private final SpoutBlockEntity spout;
    private int rest = 1;
    private int nextSlot;
    private int nextCandidate;
    private List<ItemKey> candidates = List.of();
    private int candidatesRevision = -1;
    /** Kinds that the target took when asked, and then did not. */
    private final Map<ItemKey, Long> balked = new HashMap<>();
    /** The target took something in and does not show it, so it cannot be counted. */
    private boolean hidden;
    /** The Spout at the same target that wants the opposite, and what both want. */
    @Nullable
    private BlockPos rival;
    @Nullable
    private ItemKey disputed;

    private long planAgain;
    private long restUntil;

    SpoutWork(SpoutBlockEntity spout) {
        this.spout = spout;
    }

    void settingsChanged() {
        rest = 1;
        candidatesRevision = -1;
        balked.clear();
        hidden = false;
        rival = null;
        disputed = null;
        planAgain = 0;
    }

    /** What is asked for by name comes no faster than what a Sigil asks for. */
    boolean isRested(long clock) {
        return clock >= restUntil;
    }

    void restUntil(long clock) {
        restUntil = clock;
    }

    /** Sends as much of this as there is room for, up to a stack. Null if there is none. */
    @Nullable
    Traffic.Journey<ItemKey, BlockPos> post(Streams streams, Web.Way<BlockPos> way, ItemKey key, int most) {
        Target target = spout.target();
        int amount = room(target, streams.coming(target.pos())).reserve(key, Math.min(most, key.maxStackSize()));
        return amount == 0 ? null : streams.post(key, amount, way, target.pos());
    }

    /** Returns after how many ticks to ask again. */
    int poll(ServerLevel level, Streams streams) {
        int before = streams.traffic().size();
        int shown = streams.offers().revision();
        Wait wait = work(level, streams);
        spout.setWait(wait);
        if (spout.sigil() != Sigil.MAKE || !streams.heart().gyre() || spout.target() == null || wait == Wait.FORBIDDEN) {
            streams.making().forget(spout.getBlockPos());
        }
        if (spout.sigil() != Sigil.OFFER || wait != Wait.NOTHING) {
            streams.offers().drop(spout.getBlockPos());
        } else if (streams.watched()) {
            return rest = WATCHED_TICKS;
        }
        rest = streams.traffic().size() > before || streams.offers().revision() != shown ? Config.SPOUT_QUICK.get()
                : Math.min(Config.SPOUT_QUIET.get(), Math.max(Config.SPOUT_QUICK.get(), rest * 3 / 2 + 1));
        return rest;
    }

    private Wait work(ServerLevel level, Streams streams) {
        Sigil sigil = spout.sigil();
        if (sigil == null) {
            return Wait.NO_SIGIL;
        }
        if (!streams.heart().awake()) {
            return Wait.ASLEEP;
        }
        if (sigil.needsGyre() && !streams.heart().gyre()) {
            return Wait.NEEDS_GYRE;
        }
        if (sigil.brings() && spout.choices().isEmpty()) {
            return Wait.UNNAMED;
        }
        Web.Way<BlockPos> way = streams.web().way(spout.getBlockPos());
        if (way == null) {
            return Wait.NO_WAY;
        }
        Target target = spout.target();
        if (target == null) {
            return Wait.NO_TARGET;
        }
        if (!spout.mayOpen(level, target, streams.clock())) {
            return Wait.FORBIDDEN;
        }
        if (stillDisputed(level, streams, target)) {
            return Wait.CLASH;
        }
        return switch (sigil) {
            case DRAW -> draw(level, streams, target, way);
            case KEEP -> keep(streams, target, way);
            case WELCOME -> welcome(streams, target, way);
            case OFFER -> show(streams, target);
            case MAKE -> make(level, streams, target, way);
        };
    }

    // ---- Draw ----

    private Wait draw(ServerLevel level, Streams streams, Target target, Web.Way<BlockPos> way) {
        IItemHandler items = target.items();
        int slots = items.getSlots();
        Set<ItemKey> refused = new HashSet<>();
        Wait wait = Wait.NOTHING;
        for (int n = 0; n < Math.min(slots, MAX_SLOTS) && refused.size() < MAX_REFUSED; n++) {
            int slot = (nextSlot + n) % slots;
            if (items.getStackInSlot(slot).isEmpty()) {
                continue;
            }
            ItemStack offered = items.extractItem(slot, Integer.MAX_VALUE, true);
            if (offered.isEmpty()) {
                continue;
            }
            ItemKey key = ItemKey.of(offered);
            if (refused.contains(key) || !spout.choices().isEmpty() && !spout.names(key, streams)) {
                continue;
            }
            if (dispute(level, streams, target, key)) {
                return Wait.CLASH;
            }
            Vault<ItemKey> vault = streams.vault();
            int room = streams.heart().contents().canSave(key, level.registryAccess()) ? (int) vault.expect(key, key.maxStackSize()) : 0;
            if (room == 0) {
                refused.add(key);
                wait = vault.roomForKind(key) ? Wait.STORM_AMOUNT : Wait.STORM_KINDS;
                continue;
            }
            int got = take(streams, target, way, key, room, slot);
            if (got < room) {
                vault.settle(key, room - got);
            }
            if (got > 0) {
                streams.fetch(key, got, way, target.pos());
                nextSlot = slot;
                return Wait.NOTHING;
            }
            refused.add(key);
        }
        return wait;
    }

    /** Gathers one stack from as many slots as it takes. */
    private int take(Streams streams, Target target, Web.Way<BlockPos> way, ItemKey key, int amount, int first) {
        IItemHandler items = target.items();
        ItemStack one = key.toStack(1);
        int slots = items.getSlots();
        int got = 0;
        for (int n = 0; n < Math.min(slots, MAX_SLOTS) && got < amount; n++) {
            int slot = (first + n) % slots;
            if (!ItemStack.isSameItemSameComponents(items.getStackInSlot(slot), one)) {
                continue;
            }
            ItemStack taken = items.extractItem(slot, amount - got, false);
            if (ItemStack.isSameItemSameComponents(taken, one)) {
                got += taken.getCount();
            } else if (!taken.isEmpty()) {
                // It gave something else than it showed. That is ours now all the same.
                ItemKey other = ItemKey.of(taken);
                streams.vault().depart(other, taken.getCount());
                streams.fetch(other, taken.getCount(), way, target.pos());
            }
        }
        return got;
    }

    // ---- Offer ----

    private Wait show(Streams streams, Target target) {
        IItemHandler items = target.items();
        Map<ItemKey, Integer> found = new LinkedHashMap<>();
        for (int slot = 0; slot < Math.min(items.getSlots(), MAX_SLOTS); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemKey key = ItemKey.of(stack);
            if (!found.containsKey(key) && found.size() >= Config.OFFER_KINDS.get() || !spout.choices().isEmpty() && !spout.names(key, streams)
                    || items.extractItem(slot, 1, true).isEmpty()) {
                continue;
            }
            found.merge(key, stack.getCount(), (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
        }
        streams.offers().show(spout.getBlockPos(), target.pos(), found);
        return Wait.NOTHING;
    }

    /** Sends up to a stack of what it offers to the storm. Null if none could set out. */
    @Nullable
    Traffic.Journey<ItemKey, BlockPos> bring(ServerLevel level, Streams streams, ItemKey key, int amount, int errand) {
        Web.Way<BlockPos> way = streams.web().way(spout.getBlockPos());
        Target target = spout.target();
        if (spout.sigil() != Sigil.OFFER || !streams.heart().gyre() || way == null || target == null
                || !spout.choices().isEmpty() && !spout.names(key, streams) || !spout.mayOpen(level, target, streams.clock())
                || !streams.heart().contents().canSave(key, level.registryAccess())) {
            return null;
        }
        Vault<ItemKey> vault = streams.vault();
        int room = (int) vault.expect(key, Math.min(amount, key.maxStackSize()));
        int got = room == 0 ? 0 : take(streams, target, way, key, room, 0);
        vault.settle(key, room - got);
        Traffic.Journey<ItemKey, BlockPos> journey = got == 0 ? null : streams.fetch(key, got, way, target.pos(), errand);
        show(streams, target);
        return journey;
    }

    // ---- Make ----

    private Wait make(ServerLevel level, Streams streams, Target target, Web.Way<BlockPos> way) {
        Making making = streams.making();
        List<Craft<ItemKey, BlockPos>> crafts = making.learn(level, spout, target);
        Wait wait = crafts.isEmpty() ? Wait.UNTAUGHT : Wait.NOTHING;
        List<Task<ItemKey, BlockPos>> begun = making.begunAt(spout.getBlockPos());
        if (!begun.isEmpty()) {
            begun.stream().filter(task -> making.jobOf(task).ending() && making.jobs().askBack(task)).forEach(task -> recall(streams, target, way, task));
            Wait full = collect(level, streams, target, way, begun);
            wait = full != Wait.NOTHING ? full : begun.stream().anyMatch(making::silent) ? Wait.SILENT : wait;
        }
        Task<ItemKey, BlockPos> task = making.taskAt(spout.getBlockPos());
        if (task == null) {
            restock(level, making, crafts);
            return wait;
        }
        Job<ItemKey, BlockPos> job = making.jobOf(task);
        if (job.ending() || !crafts.contains(task.craft()) || task.retryAt() > streams.clock()) {
            return wait;
        }
        Jobs<ItemKey, BlockPos> jobs = making.jobs();
        jobs.begin(job, task, jobs.roomFor(task, craft -> mostInside(target, craft)), streams.clock());
        Map<ItemKey, Integer> coming = streams.coming(target.pos());
        Room room = target.engine() == null ? room(target, coming) : null;
        for (Map.Entry<ItemKey, Long> owed : List.copyOf(task.owed().entrySet())) {
            ItemKey key = owed.getKey();
            int most = (int) Math.min(owed.getValue(), key.maxStackSize());
            int fits = room != null ? room.reserve(key, most) : fits(target.items(), key, most, coming.getOrDefault(key, 0));
            int count = jobs.ship(job, task, key, fits);
            if (count > 0) {
                streams.sendFor(task.errand(), key, count, way, target.pos());
            }
        }
        return wait;
    }

    /** An Engine takes all kinds at its one way in, and finds a place for each itself. */
    private static int fits(IItemHandler items, ItemKey key, int want, int coming) {
        return Math.clamp(want - items.insertItem(0, key.toStack(want + coming), true).getCount(), 0, want);
    }

    private static int mostInside(Target target, Craft<ItemKey, BlockPos> craft) {
        if (target.engine() != null) {
            return EngineCrafts.mostInside(target.engine(), craft);
        }
        int most = Config.MAKING_AHEAD.get();
        for (Need<ItemKey> need : craft.needs()) {
            most = Math.min(most, need.options().getFirst().maxStackSize() / need.count());
        }
        return Math.max(1, most);
    }

    /** Brings home what the steps begun here still have to bring, as far as it lies ready. */
    private Wait collect(ServerLevel level, Streams streams, Target target, Web.Way<BlockPos> way, List<Task<ItemKey, BlockPos>> begun) {
        Map<ItemKey, Long> due = new LinkedHashMap<>();
        for (Task<ItemKey, BlockPos> task : begun) {
            boolean made = !task.due().containsKey(task.craft().result());
            task.due().forEach((key, count) -> {
                // What goes in and comes out again is only known to have come out once the rest has.
                if (made || target.engine() != null || task.craft().needs().stream().noneMatch(need -> need.options().contains(key))) {
                    due.merge(key, count, Long::sum);
                }
            });
        }
        Map<ItemKey, Integer> coming = streams.comingHome(target.pos());
        Wait wait = Wait.NOTHING;
        for (Map.Entry<ItemKey, Long> entry : due.entrySet()) {
            ItemKey key = entry.getKey();
            long missing = entry.getValue() - coming.getOrDefault(key, 0);
            if (missing <= 0 || Room.count(target.items(), key) == 0) {
                continue;
            }
            Vault<ItemKey> vault = streams.vault();
            int room = (int) vault.expect(key, Math.min(missing, key.maxStackSize()));
            if (room == 0) {
                wait = vault.roomForKind(key) ? Wait.STORM_AMOUNT : Wait.STORM_KINDS;
                continue;
            }
            int got = take(streams, target, way, key, room, 0);
            vault.settle(key, room - got);
            if (got > 0) {
                streams.fetch(key, got, way, target.pos());
            }
        }
        return wait;
    }

    /** Gets back what a step that was called off has brought here, as far as the target lets go of it. */
    private void recall(Streams streams, Target target, Web.Way<BlockPos> way, Task<ItemKey, BlockPos> task) {
        for (Need<ItemKey> need : task.craft().needs()) {
            long within = task.within(need);
            for (ItemKey key : need.options()) {
                within -= task.travelling().getOrDefault(key, 0L);
            }
            for (ItemKey key : need.options()) {
                int most = (int) Math.min(within, Integer.MAX_VALUE);
                if (most <= 0) {
                    break;
                }
                int got = target.engine() != null ? target.engine().recall(key.toStack(1), most) : take(streams, target, way, key, most, 0);
                within -= got;
                streams.vault().depart(key, got);
                for (int left = got; left > 0; left -= key.maxStackSize()) {
                    streams.fetch(key, Math.min(left, key.maxStackSize()), way, target.pos(), task.errand());
                }
            }
        }
    }

    /** Asks for more by itself if the storm has less than it shall always have. */
    private void restock(ServerLevel level, Making making, List<Craft<ItemKey, BlockPos>> crafts) {
        if (spout.stock() == 0 || crafts.isEmpty() || spout.keeper() == null || level.getGameTime() < planAgain) {
            return;
        }
        ItemKey key = spout.gives().isEmpty() ? crafts.size() == 1 ? crafts.getFirst().result() : null : spout.gives().getFirst().item();
        long missing = key == null ? 0 : spout.stock() - making.inHand(key);
        if (missing <= 0 || making.tooBusy()) {
            return;
        }
        planAgain = level.getGameTime() + BACK_OFF_TICKS;
        making.plan(level, key, missing, plan -> {
            if (!spout.isRemoved() && plan.outcome() == Plan.Outcome.READY && spout.keeper() != null && making.inHand(key) < spout.stock()
                    && making.begin(plan, spout.keeper(), spout.getBlockPos().immutable()) != null) {
                planAgain = 0;
            }
        });
    }

    // ---- Keep and Welcome ----

    private Wait keep(Streams streams, Target target, Web.Way<BlockPos> way) {
        ItemKey key = spout.choices().getFirst().item();
        if (key == null) {
            return Wait.UNNAMED;
        }
        if (hidden) {
            return Wait.HIDDEN;
        }
        Map<ItemKey, Integer> coming = streams.coming(target.pos());
        int missing = spout.amount() - Room.count(target.items(), key) - coming.getOrDefault(key, 0);
        if (missing <= 0) {
            return Wait.NOTHING;
        }
        if (streams.vault().entry(key) == null) {
            return Wait.LACKS;
        }
        if (streams.vault().free(key) == 0) {
            return Wait.PROMISED;
        }
        if (target.smeltsOnly() && !streams.traits(key).smelts()) {
            return Wait.BURNS;
        }
        return offer(streams, target, way, key, missing, room(target, coming)) ? Wait.NOTHING : target.full();
    }

    private Wait welcome(Streams streams, Target target, Web.Way<BlockPos> way) {
        Vault<ItemKey> vault = streams.vault();
        if (candidatesRevision != vault.kindsRevision()) {
            candidatesRevision = vault.kindsRevision();
            candidates = new ArrayList<>();
            for (Vault.Entry<ItemKey> entry : vault.entries()) {
                if (spout.names(entry.key(), streams)) {
                    candidates.add(entry.key());
                }
            }
        }
        List<ItemKey> wanted = target.smeltsOnly() ? candidates.stream().filter(key -> streams.traits(key).smelts()).toList() : candidates;
        if (wanted.isEmpty()) {
            return Wait.NONE;
        }
        Room room = room(target, streams.coming(target.pos()));
        for (int i = 0; i < Math.min(MAX_TRIES, wanted.size()); i++) {
            ItemKey key = wanted.get(Math.floorMod(nextCandidate++, wanted.size()));
            if (offer(streams, target, way, key, key.maxStackSize(), room)) {
                return Wait.NOTHING;
            }
        }
        return target.full();
    }

    private static Room room(Target target, Map<ItemKey, Integer> coming) {
        Room room = new Room(target.items());
        coming.forEach(room::reserve);
        return room;
    }

    private boolean offer(Streams streams, Target target, Web.Way<BlockPos> way, ItemKey key, int most, Room room) {
        Vault.Entry<ItemKey> entry = streams.vault().entry(key);
        if (entry == null || balked.getOrDefault(key, 0L) > streams.clock()) {
            return false;
        }
        int amount = room.reserve(key, (int) Math.min(streams.vault().free(key), Math.min(most, key.maxStackSize())));
        return amount > 0 && streams.send(key, amount, way, target.pos());
    }

    /** Puts into the target what has come for it, and returns how many it took. */
    int receive(ServerLevel level, Streams streams, ItemKey key, int count, BlockPos meantFor, int errand) {
        Target target = spout.target();
        Sigil sigil = spout.sigil();
        if (errand != 0) {
            return sigil == Sigil.MAKE && target != null && target.pos().equals(meantFor) && spout.mayOpen(level, target, streams.clock())
                    && streams.making().serves(spout.getBlockPos(), errand) ? Room.insert(target.items(), key, count) : 0;
        }
        if (target == null || !target.pos().equals(meantFor) || sigil == null || !sigil.brings() || !spout.names(key, streams)
                || target.smeltsOnly() && !streams.traits(key).smelts() || !spout.mayOpen(level, target, streams.clock())) {
            return 0;
        }
        int before = sigil == Sigil.KEEP ? Room.count(target.items(), key) : 0;
        int amount = sigil == Sigil.KEEP ? Math.min(count, spout.amount() - before) : count;
        if (amount <= 0) {
            return 0;
        }
        int taken = Room.insert(target.items(), key, amount);
        if (taken < amount) {
            balked.put(key, streams.clock() + BACK_OFF_TICKS);
        }
        if (sigil == Sigil.KEEP && taken > 0 && Room.count(target.items(), key) <= before) {
            hidden = true;
        }
        return taken;
    }

    // ---- two Spouts that undo each other's work ----

    /** True if another Spout would bring back what this one is about to draw. */
    private boolean dispute(ServerLevel level, Streams streams, Target target, ItemKey key) {
        for (SpoutBlockEntity other : streams.spouts(level)) {
            if (other.work().brings(key, target.pos(), streams)) {
                rival = other.getBlockPos();
                disputed = key;
                other.work().rival = spout.getBlockPos();
                other.work().disputed = key;
                other.setWait(Wait.CLASH);
                return true;
            }
        }
        return false;
    }

    private boolean stillDisputed(ServerLevel level, Streams streams, Target target) {
        if (rival == null) {
            return false;
        }
        boolean still;
        if (!level.isLoaded(rival)) {
            still = true;
        } else {
            SpoutBlockEntity other = streams.spout(level, rival);
            still = other != null && disputed.equals(other.work().disputed) && spout.getBlockPos().equals(other.work().rival)
                    && (spout.sigil() == null || spout.sigil().brings() || other.work().brings(disputed, target.pos(), streams));
        }
        if (!still) {
            rival = null;
            disputed = null;
        }
        return still;
    }

    private boolean brings(ItemKey key, BlockPos to, Streams streams) {
        if (spout.sigil() == null || !spout.sigil().brings() || !spout.names(key, streams)) {
            return false;
        }
        Target target = spout.target();
        return target != null && target.pos().equals(to);
    }
}
