package thaumation.storage;

import static thaumation.UnitTests.check;
import static thaumation.UnitTests.equal;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class VaultTest {
    private VaultTest() {
    }

    public static void mergesSameKind() {
        Vault<String> v = new Vault<>(10);
        v.insert("a", 5, false);
        v.insert("a", 7, false);
        equal(1, v.kinds());
        equal(12L, v.entry(0).count());
    }

    public static void simulateChangesNothing() {
        Vault<String> v = new Vault<>(10);
        equal(5L, v.insert("a", 5, true));
        check(v.isEmpty(), "simulated insert stored something");
        v.insert("a", 5, false);
        equal(5L, v.extract(0, 9, true));
        equal(5L, v.entry(0).count());
    }

    public static void refusesNewKindWhenFull() {
        Vault<String> v = new Vault<>(2);
        v.insert("a", 1, false);
        v.insert("b", 1, false);
        equal(0L, v.insert("c", 1, false));
        equal(3L, v.insert("a", 3, false));
        equal(2, v.kinds());
    }

    public static void restoreIgnoresTheKindLimit() {
        Vault<String> v = new Vault<>(1);
        v.restore("a", 1);
        v.restore("b", 2);
        equal(2, v.kinds());
    }

    public static void countStopsAtLongMax() {
        Vault<String> v = new Vault<>(10);
        v.insert("a", Long.MAX_VALUE - 3, false);
        equal(3L, v.insert("a", 10, true));
        equal(3L, v.insert("a", 10, false));
        equal(0L, v.insert("a", 1, false));
        equal(Long.MAX_VALUE, v.entry(0).count());
        v.insert("b", 1, false);
        equal(Long.MAX_VALUE, v.total());
    }

    public static void badRequestsMoveNothing() {
        Vault<String> v = new Vault<>(10);
        v.insert("a", 4, false);
        equal(0L, v.insert("a", 0, false));
        equal(0L, v.insert("a", -4, false));
        equal(0L, v.extract(0, -1, false));
        equal(0L, v.extract(-1, 1, false));
        equal(0L, v.extract(1, 1, false));
        equal(4L, v.total());
    }

    public static void kindThatComesAndGoesIsNoChange() {
        Vault<String> v = new Vault<>(10);
        v.insert("a", 1, false);
        v.extract(0, 1, false);
        check(v.drainChanges().isEmpty(), "reported a kind nobody saw");
    }

    /** Compares with a plain map over random calls, and rebuilds a viewer's copy from the changes alone. */
    public static void randomCallsNeverLoseOrCopy() {
        for (int seed = 0; seed < 200; seed++) {
            Random r = new Random(seed);
            Vault<Integer> v = new Vault<>(20);
            Map<Integer, Long> model = new HashMap<>();
            Map<Integer, Integer> viewer = new HashMap<>();
            for (int step = 0; step < 2000; step++) {
                if (r.nextInt(100) < 55) {
                    int key = r.nextInt(30);
                    long amount = r.nextInt(64) + 1;
                    long got = v.insert(key, amount, false);
                    equal(model.containsKey(key) || model.size() < 20 ? amount : 0L, got);
                    if (got > 0) {
                        model.merge(key, got, Long::sum);
                    }
                } else if (!v.isEmpty()) {
                    int slot = r.nextInt(v.kinds());
                    int key = v.entry(slot).key();
                    long want = r.nextInt(200) + 1;
                    long got = v.extract(slot, want, false);
                    equal(Math.min(want, model.get(key)), got);
                    model.computeIfPresent(key, (k, n) -> n == got ? null : n - got);
                }
                if (r.nextInt(10) == 0) {
                    Vault.Changes<Integer> c = v.drainChanges();
                    c.removed().forEach(id -> check(viewer.remove(id) != null, "removed an id never sent"));
                    c.added().forEach(e -> check(viewer.put(e.id(), e.key()) == null, "id used twice"));
                    equal(model.keySet(), new HashSet<>(viewer.values()));
                    equal(model.size(), viewer.size());
                }
                equal(model.size(), v.kinds());
            }
            Set<Integer> seen = new HashSet<>();
            for (int i = 0; i < v.kinds(); i++) {
                check(seen.add(v.entry(i).key()), "kind in two slots");
                equal(model.get(v.entry(i).key()), v.entry(i).count());
            }
        }
    }
}
