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

    private static Vault<String> vault(int kinds, long items) {
        return new Vault<>(() -> new Vault.Limits(kinds, items));
    }

    private static long count(Vault<String> v, String key) {
        return v.entries().stream().filter(e -> e.key().equals(key)).mapToLong(Vault.Entry::count).sum();
    }

    private static int id(Vault<String> v, String key) {
        return v.entries().stream().filter(e -> e.key().equals(key)).findFirst().orElseThrow().id();
    }

    public static void mergesSameKind() {
        Vault<String> v = vault(10, 100);
        v.insert("a", 5, false);
        v.insert("a", 7, false);
        equal(1, v.kinds());
        equal(12L, count(v, "a"));
    }

    public static void simulateChangesNothing() {
        Vault<String> v = vault(10, 100);
        equal(5L, v.insert("a", 5, true));
        check(v.isEmpty(), "simulated insert stored something");
        v.insert("a", 5, false);
        equal(5L, v.extract(id(v, "a"), 9, true));
        equal(5L, count(v, "a"));
        equal(5L, v.total());
    }

    public static void refusesNewKindWhenFull() {
        Vault<String> v = vault(2, 100);
        v.insert("a", 1, false);
        v.insert("b", 1, false);
        equal(0L, v.insert("c", 1, false));
        equal(3L, v.insert("a", 3, false));
        equal(2, v.kinds());
    }

    public static void fillsToTheLastItemAndNoFurther() {
        Vault<String> v = vault(2, 100);
        equal(99L, v.insert("a", 99, false));
        equal(1L, v.insert("b", 2, true));
        equal(1L, v.insert("b", 2, false));
        equal(0L, v.insert("a", 1, false));
        equal(0L, v.insert("b", 1, false));
        equal(100L, v.total());
        v.extract(id(v, "b"), 1, false);
        equal(1L, v.insert("a", 5, false));
    }

    public static void limitsThatShrinkKeepEverything() {
        Vault.Limits[] now = {new Vault.Limits(3, 300)};
        Vault<String> v = new Vault<>(() -> now[0]);
        for (String k : new String[] {"a", "b", "c"}) {
            v.insert(k, 100, false);
        }
        now[0] = new Vault.Limits(2, 150);
        equal(300L, v.total());
        equal(0L, v.insert("a", 1, false));
        equal(100L, v.extract(id(v, "a"), 500, false));
        equal(0L, v.insert("b", 1, false));
        equal(60L, v.extract(id(v, "b"), 60, false));
        equal(0L, v.insert("d", 1, false));
        equal(10L, v.insert("c", 50, false));
        equal(150L, v.total());
    }

    public static void restoreIgnoresTheLimits() {
        Vault<String> v = vault(1, 2);
        v.restore("a", 1);
        v.restore("b", 2);
        equal(2, v.kinds());
        equal(3L, v.total());
    }

    public static void hugeCountsNeverWrap() {
        Vault<String> v = vault(10, Long.MAX_VALUE);
        v.insert("a", Long.MAX_VALUE - 3, false);
        equal(3L, v.insert("a", 10, true));
        equal(3L, v.insert("a", 10, false));
        equal(0L, v.insert("b", 1, false));
        v.restore("b", 5);
        equal(Long.MAX_VALUE, v.total());
        v.extract(id(v, "a"), Long.MAX_VALUE - 1, false);
        equal(6L, v.total());
    }

    public static void badRequestsMoveNothing() {
        Vault<String> v = vault(10, 100);
        v.insert("a", 4, false);
        int a = id(v, "a");
        equal(0L, v.insert("a", 0, false));
        equal(0L, v.insert("a", -4, false));
        equal(0L, v.extract(a, -1, false));
        equal(0L, v.extract(a - 1, 1, false));
        equal(0L, v.extract(a + 1, 1, false));
        equal(4L, v.total());
    }

    public static void oldIdNeverTakesAnotherKind() {
        Vault<String> v = vault(10, 100);
        v.insert("a", 1, false);
        int a = id(v, "a");
        v.extract(a, 1, false);
        v.insert("b", 1, false);
        v.insert("a", 1, false);
        equal(0L, v.extract(a, 1, false));
        equal(2L, v.total());
    }

    public static void kindThatComesAndGoesIsNoChange() {
        Vault<String> v = vault(10, 100);
        v.insert("a", 1, false);
        v.extract(id(v, "a"), 1, false);
        check(v.drainChanges().isEmpty(), "reported a kind nobody saw");
    }

    /** Compares with a plain map over random calls, and rebuilds a viewer's copy from the changes alone. */
    public static void randomCallsNeverLoseOrCopy() {
        for (int seed = 0; seed < 200; seed++) {
            Random r = new Random(seed);
            Vault<Integer> v = new Vault<>(() -> new Vault.Limits(20, 400));
            Map<Integer, Long> model = new HashMap<>();
            Map<Integer, Integer> viewer = new HashMap<>();
            for (int step = 0; step < 2000; step++) {
                if (r.nextInt(100) < 55) {
                    int key = r.nextInt(30);
                    long amount = r.nextInt(64) + 1;
                    long got = v.insert(key, amount, false);
                    long room = 400 - model.values().stream().mapToLong(Long::longValue).sum();
                    equal(model.containsKey(key) || model.size() < 20 ? Math.min(amount, room) : 0L, got);
                    if (got > 0) {
                        model.merge(key, got, Long::sum);
                    }
                } else if (!v.isEmpty()) {
                    Vault.Entry<Integer> e = v.entries().get(r.nextInt(v.kinds()));
                    int key = e.key();
                    long want = r.nextInt(200) + 1;
                    long got = v.extract(e.id(), want, false);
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
            for (Vault.Entry<Integer> e : v.entries()) {
                check(seen.add(e.key()), "kind stored twice");
                equal(model.get(e.key()), e.count());
            }
            equal(model.values().stream().mapToLong(Long::longValue).sum(), v.total());
        }
    }

    public static void roomIsKeptForWhatIsAway() {
        Vault<String> v = new Vault<>(() -> new Vault.Limits(2, 10));
        v.insert("a", 6, false);
        equal(4L, v.send(v.entry("a").id(), 4));
        equal(2L, v.total());
        equal(6L, v.usedItems());
        equal(4L, v.insert("b", 100, false));
        equal(0L, v.insert("a", 1, true));
        v.arrive("a", 4);
        equal(6L, v.entry("a").count());
        equal(10L, v.usedItems());
    }

    public static void aKindThatIsAwayStillCounts() {
        Vault<String> v = new Vault<>(() -> new Vault.Limits(2, 100));
        v.insert("a", 3, false);
        v.insert("b", 3, false);
        v.send(v.entry("a").id(), 3);
        check(!v.contains("a"), "all of a has left");
        equal(2, v.usedKinds());
        equal(0L, v.insert("c", 1, false));
        equal(1L, v.insert("a", 1, false));
        equal(2, v.usedKinds());
        v.settle("a", 3);
        v.extract(v.entry("a").id(), 1, false);
        equal(1L, v.insert("c", 1, false));
    }

    public static void whatIsExpectedTakesRoom() {
        Vault<String> v = new Vault<>(() -> new Vault.Limits(1, 10));
        equal(8L, v.expect("a", 8));
        equal(2L, v.expect("a", 8));
        equal(0L, v.expect("a", 8));
        equal(0L, v.expect("b", 1));
        equal(0L, v.total());
        v.settle("a", 2);
        v.arrive("a", 8);
        equal(8L, v.total());
        equal(8L, v.usedItems());
    }

    public static void moreCannotSettleThanIsAway() {
        Vault<String> v = new Vault<>(() -> new Vault.Limits(1, 10));
        v.expect("a", 2);
        try {
            v.arrive("a", 3);
        } catch (IllegalStateException expected) {
            equal(0L, v.total());
            return;
        }
        throw new AssertionError("3 came back though only 2 were away");
    }

    public static void kindsRevisionFollowsKindsOnly() {
        Vault<String> v = new Vault<>(() -> new Vault.Limits(4, 100));
        v.insert("a", 3, false);
        int before = v.kindsRevision();
        v.insert("a", 3, false);
        v.extract(v.entry("a").id(), 2, false);
        equal(before, v.kindsRevision());
        v.extract(v.entry("a").id(), 4, false);
        check(before != v.kindsRevision(), "a has gone");
    }

    public static void whatIsPromisedStays() {
        Vault<String> v = vault(10, 100);
        v.insert("a", 10, false);
        equal(6L, v.promise("a", 6));
        equal(4L, v.promise("a", 6));
        equal(0L, v.extract(id(v, "a"), 5, false));
        v.release("a", 3);
        equal(3L, v.send(id(v, "a"), 5));
        v.sendPromised("a", 7);
        equal(0L, v.promised("a"));
        check(v.isEmpty(), "something is left");
        equal(10L, v.usedItems());
        v.arrive("a", 10);
        equal(10L, v.free("a"));
    }
}
