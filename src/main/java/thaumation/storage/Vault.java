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
    private long total;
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

    public boolean contains(K key) {
        return byKey.containsKey(key);
    }

    /** Sum of all counts, held at Long.MAX_VALUE if it would overflow. */
    public long total() {
        return total;
    }

    /** Returns how many were (or would be) accepted. */
    public long insert(K key, long amount, boolean simulate) {
        Limits now = limits.get();
        if (amount <= 0 || total >= now.items || (!byKey.containsKey(key) && byId.size() >= now.kinds)) {
            return 0;
        }
        long accepted = Math.min(amount, now.items - total);
        if (!simulate) {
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

    /** Returns how many were (or would be) taken; none if that kind has gone. */
    public long extract(int id, long amount, boolean simulate) {
        Entry<K> e = byId.get(id);
        if (e == null || amount <= 0) {
            return 0;
        }
        long taken = Math.min(amount, e.count);
        if (!simulate) {
            revision++;
            e.count -= taken;
            if (e.count == 0) {
                byId.remove(id);
                byKey.remove(e.key);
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
        byId.values().forEach(this::noteRemoved);
        byId.clear();
        byKey.clear();
        total = 0;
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
