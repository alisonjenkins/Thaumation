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
    }

    /** Returns after how many ticks to ask again. */
    int poll(ServerLevel level, Streams streams) {
        int before = streams.traffic().size();
        int shown = streams.offers().revision();
        Wait wait = work(level, streams);
        spout.setWait(wait);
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
    Traffic.Journey<ItemKey, BlockPos> bring(ServerLevel level, Streams streams, ItemKey key, int amount) {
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
        Traffic.Journey<ItemKey, BlockPos> journey = got == 0 ? null : streams.fetch(key, got, way, target.pos());
        show(streams, target);
        return journey;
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
    int receive(ServerLevel level, Streams streams, ItemKey key, int count, BlockPos meantFor) {
        Target target = spout.target();
        Sigil sigil = spout.sigil();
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
