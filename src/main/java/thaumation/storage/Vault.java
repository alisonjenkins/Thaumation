package thaumation.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Counts of distinct kinds, in the order they arrived. Nothing is ever dropped silently: every call
 * says how much it moved, and the caller keeps the rest. A vault may hold more than its limits, as
 * they can shrink under it: it then accepts nothing that would take it further over.
 *
 * <p>Amounts on their way in or out are away: not here to be taken, but their room is kept, so
 * they can always come back.
 *
 * <p>Promised amounts are here, but only whoever set them aside can take them.
 */
public final class Vault<K> {
    public record Limits(int kinds, long items) {
    }

    public static final class Entry<K> {
        private final int id;
        private final K key;
        private long count;

        private Entry(int id, K key) {
            this.id = id;
            this.key = key;
        }

        /** Never used again for another kind, so a late request can't take the wrong thing. */
        public int id() {
            return id;
        }

        public K key() {
            return key;
        }

        public long count() {
            return count;
        }
    }

    /** Kinds that appeared and ids that vanished since the last {@link #drainChanges}. */
    public record Changes<K>(List<Entry<K>> added, List<Integer> removed) {
        public boolean isEmpty() {
            return added.isEmpty() && removed.isEmpty();
        }
    }

    private final Supplier<Limits> limits;
    private final Map<Integer, Entry<K>> byId = new LinkedHashMap<>();
    private final Map<K, Entry<K>> byKey = new HashMap<>();
    private final Map<Integer, Entry<K>> added = new LinkedHashMap<>();
    private final List<Integer> removed = new ArrayList<>();
    private final Map<K, Long> away = new HashMap<>();
    private final Map<K, Long> promised = new HashMap<>();
    private long total;
    private long awayTotal;
    private int kindsRevision;
    private int nextId;
    private int revision;

    public Vault(Supplier<Limits> limits) {
        this.limits = limits;
    }

    public Limits limits() {
        return limits.get();
    }

    public int kinds() {
        return byId.size();
    }

    public boolean isEmpty() {
        return byId.isEmpty();
    }

    public List<Entry<K>> entries() {
        return List.copyOf(byId.values());
    }

    /** Changes whenever any amount does. */
    public int revision() {
        return revision;
    }

    /** Changes only when a kind appears or vanishes. */
    public int kindsRevision() {
        return kindsRevision;
    }

    /** What is here of that kind, or null. */
    public Entry<K> entry(K key) {
        return byKey.get(key);
    }

    public boolean contains(K key) {
        return byKey.containsKey(key);
    }

    /** Sum of all counts, held at Long.MAX_VALUE if it would overflow. */
    public long total() {
        return total;
    }

    /** The items here and away. */
    public long usedItems() {
        return saturatedAdd(total, awayTotal);
    }

    /** The kinds here and away. */
    public int usedKinds() {
        int kinds = byId.size();
        for (K key : away.keySet()) {
            if (!byKey.containsKey(key)) {
                kinds++;
            }
        }
        return kinds;
    }

    public boolean roomForKind(K key) {
        if (byKey.containsKey(key) || away.containsKey(key)) {
            return true;
        }
        int most = limits.get().kinds;
        return byId.size() + away.size() < most || usedKinds() < most;
    }

    private long room(K key, long amount) {
        long left = limits.get().items - usedItems();
        return amount <= 0 || left <= 0 || !roomForKind(key) ? 0 : Math.min(amount, left);
    }

    /** Returns how many were (or would be) accepted. */
    public long insert(K key, long amount, boolean simulate) {
        long accepted = room(key, amount);
        if (!simulate && accepted > 0) {
            add(key, accepted);
        }
        return accepted;
    }

    /** Puts back saved contents. Ignores the limits, so lowering them never destroys items. */
    public void restore(K key, long amount) {
        if (amount > 0) {
            add(key, amount);
        }
    }

    /** Keeps room for some on their way in. Returns for how many. */
    public long expect(K key, long amount) {
        long accepted = room(key, amount);
        depart(key, accepted);
        return accepted;
    }

    /** Takes some that may yet come back. Returns how many. */
    public long send(int id, long amount) {
        K key = key(id);
        long taken = extract(id, amount, false);
        depart(key, taken);
        return taken;
    }

    /** Saved amounts that were away. Ignores the limits, as {@link #restore} does. */
    public void depart(K key, long amount) {
        if (amount > 0) {
            revision++;
            away.merge(key, amount, Vault::saturatedAdd);
            awayTotal = saturatedAdd(awayTotal, amount);
        }
    }

    /** They reached somewhere else, or will never come. Throws if they were not away. */
    public void settle(K key, long amount) {
        if (amount <= 0) {
            return;
        }
        long left = away.getOrDefault(key, 0L) - amount;
        if (left < 0) {
            throw new IllegalStateException(amount + " of " + key + " settled, but only " + (left + amount) + " away");
        }
        revision++;
        if (left == 0) {
            away.remove(key);
        } else {
            away.put(key, left);
        }
        awayTotal -= amount;
    }

    /** They came back, or came in. Always fits, as their room was kept. */
    public void arrive(K key, long amount) {
        settle(key, amount);
        restore(key, amount);
    }

    /** How many are promised to somebody. */
    public long promised(K key) {
        return promised.getOrDefault(key, 0L);
    }

    /** How many are here and promised to nobody. */
    public long free(K key) {
        Entry<K> e = byKey.get(key);
        return e == null ? 0 : e.count - promised(key);
    }

    /** Sets some aside. Returns how many. */
    public long promise(K key, long amount) {
        long kept = Math.max(0, Math.min(amount, free(key)));
        if (kept > 0) {
            revision++;
            promised.merge(key, kept, Long::sum);
        }
        return kept;
    }

    /** They are free for anybody again. Throws if they were not promised. */
    public void release(K key, long amount) {
        if (amount <= 0) {
            return;
        }
        long left = promised(key) - amount;
        if (left < 0) {
            throw new IllegalStateException(amount + " of " + key + " released, but only " + (left + amount) + " promised");
        }
        revision++;
        if (left == 0) {
            promised.remove(key);
        } else {
            promised.put(key, left);
        }
    }

    /** Takes some that were promised, and that may yet come back. */
    public void sendPromised(K key, long amount) {
        release(key, amount);
        if (send(byKey.get(key).id, amount) != amount) {
            throw new IllegalStateException(amount + " of " + key + " were promised and are not here");
        }
    }

    /** Returns how many were (or would be) taken; none if that kind has gone or is promised. */
    public long extract(int id, long amount, boolean simulate) {
        Entry<K> e = byId.get(id);
        if (e == null || amount <= 0) {
            return 0;
        }
        long taken = Math.min(amount, free(e.key));
        if (!simulate && taken > 0) {
            revision++;
            e.count -= taken;
            if (e.count == 0) {
                byId.remove(id);
                byKey.remove(e.key);
                kindsRevision++;
                noteRemoved(e);
            }
            total = total == Long.MAX_VALUE ? sum() : total - taken;
        }
        return taken;
    }

    public K key(int id) {
        Entry<K> e = byId.get(id);
        return e == null ? null : e.key;
    }

    public void clear() {
        revision++;
        kindsRevision++;
        byId.values().forEach(this::noteRemoved);
        byId.clear();
        byKey.clear();
        away.clear();
        promised.clear();
        total = 0;
        awayTotal = 0;
    }

    public Changes<K> drainChanges() {
        Changes<K> changes = new Changes<>(List.copyOf(added.values()), List.copyOf(removed));
        added.clear();
        removed.clear();
        return changes;
    }

    private void add(K key, long amount) {
        revision++;
        Entry<K> e = byKey.get(key);
        if (e == null) {
            e = new Entry<>(nextId++, key);
            byId.put(e.id, e);
            byKey.put(key, e);
            added.put(e.id, e);
            kindsRevision++;
        }
        e.count = saturatedAdd(e.count, amount);
        total = saturatedAdd(total, amount);
    }

    private void noteRemoved(Entry<K> e) {
        if (added.remove(e.id) == null) {
            removed.add(e.id);
        }
    }

    /** A total held at the maximum no longer says what is really there, so it is counted again. */
    private long sum() {
        long sum = 0;
        for (Entry<K> e : byId.values()) {
            sum = saturatedAdd(sum, e.count);
        }
        return sum;
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }
}
