package thaumation.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Counts of distinct kinds, in slot order. Nothing is ever dropped silently: every call says how
 * much it moved, and the caller keeps the rest.
 */
public final class Vault<K> {
    public static final class Entry<K> {
        private final int id;
        private final K key;
        private long count;
        private int slot;

        private Entry(int id, K key, int slot) {
            this.id = id;
            this.key = key;
            this.slot = slot;
        }

        /** Stable while the kind stays stored, unlike its slot. */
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

    private final int maxKinds;
    private final List<Entry<K>> slots = new ArrayList<>();
    private final Map<K, Entry<K>> byKey = new HashMap<>();
    private final Map<Integer, Entry<K>> added = new LinkedHashMap<>();
    private final List<Integer> removed = new ArrayList<>();
    private int nextId;

    public Vault(int maxKinds) {
        this.maxKinds = maxKinds;
    }

    public int kinds() {
        return slots.size();
    }

    public boolean isEmpty() {
        return slots.isEmpty();
    }

    public Entry<K> entry(int slot) {
        return slots.get(slot);
    }

    public List<Entry<K>> entries() {
        return List.copyOf(slots);
    }

    public boolean contains(K key) {
        return byKey.containsKey(key);
    }

    /** Sum of all counts, held at Long.MAX_VALUE if it would overflow. */
    public long total() {
        long sum = 0;
        for (Entry<K> e : slots) {
            sum = saturatedAdd(sum, e.count);
        }
        return sum;
    }

    /** Returns how many were (or would be) accepted. */
    public long insert(K key, long amount, boolean simulate) {
        Entry<K> e = byKey.get(key);
        if (amount <= 0 || (e == null && slots.size() >= maxKinds)) {
            return 0;
        }
        long accepted = e == null ? amount : Math.min(amount, Long.MAX_VALUE - e.count);
        if (!simulate && accepted > 0) {
            add(key, accepted);
        }
        return accepted;
    }

    /** Puts back saved contents. Ignores the kind limit, so lowering it never destroys items. */
    public void restore(K key, long amount) {
        if (amount > 0) {
            add(key, amount);
        }
    }

    /** Returns how many were (or would be) taken. The last kind moves into a slot that empties. */
    public long extract(int slot, long amount, boolean simulate) {
        if (slot < 0 || slot >= slots.size() || amount <= 0) {
            return 0;
        }
        Entry<K> e = slots.get(slot);
        long taken = Math.min(amount, e.count);
        if (!simulate) {
            e.count -= taken;
            if (e.count == 0) {
                remove(e);
            }
        }
        return taken;
    }

    public void clear() {
        for (Entry<K> e : slots) {
            noteRemoved(e);
        }
        slots.clear();
        byKey.clear();
    }

    public Changes<K> drainChanges() {
        Changes<K> changes = new Changes<>(List.copyOf(added.values()), List.copyOf(removed));
        added.clear();
        removed.clear();
        return changes;
    }

    private void add(K key, long amount) {
        Entry<K> e = byKey.get(key);
        if (e == null) {
            e = new Entry<>(nextId++, key, slots.size());
            slots.add(e);
            byKey.put(key, e);
            added.put(e.id, e);
        }
        e.count = saturatedAdd(e.count, amount);
    }

    private void remove(Entry<K> e) {
        Entry<K> last = slots.remove(slots.size() - 1);
        if (last != e) {
            slots.set(e.slot, last);
            last.slot = e.slot;
        }
        byKey.remove(e.key);
        noteRemoved(e);
    }

    private void noteRemoved(Entry<K> e) {
        if (added.remove(e.id) == null) {
            removed.add(e.id);
        }
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }
}
