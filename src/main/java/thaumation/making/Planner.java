package thaumation.making;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import thaumation.making.Plan.Outcome;
import thaumation.making.Plan.Step;

/** Works out how to make something. It touches nothing but what it was given, so any thread can run it. */
public final class Planner<K, M> {
    /**
     * @param depth how many things may be made one from the other
     * @param steps how many pieces of work a plan may have
     * @param tries how many times it may look for a thing before it settles for the first way that it finds
     */
    public record Limits(int depth, int steps, int tries) {
    }

    private static final class TooLarge extends RuntimeException {
        TooLarge() {
            super(null, null, false, false);
        }
    }

    private final Map<K, List<Craft<K, M>>> ways = new HashMap<>();
    private final Limits limits;

    /** What is left of what there was. */
    private final Map<K, Long> stock = new HashMap<>();
    /** What steps make beyond what is needed of them. */
    private final Map<K, Long> spare = new HashMap<>();
    private final Map<K, Long> used = new LinkedHashMap<>();
    private final Map<K, Long> missing = new LinkedHashMap<>();
    private long missingTotal;
    private final List<Step<K, M>> steps = new ArrayList<>();
    /** How to take back everything done so far, the last first. */
    private final List<Runnable> undo = new ArrayList<>();
    /** What is being made just now, each for the sake of the one before. */
    private final Set<K> path = new HashSet<>();
    private final Set<K> attainable = new HashSet<>();
    /** What was found missing for its own sake, until the search is back where it began to make that. */
    private K circle;
    private int tries;
    private boolean firstWayOnly;

    private Planner(List<Craft<K, M>> crafts, Limits limits) {
        this.limits = limits;
        crafts.forEach(craft -> ways.computeIfAbsent(craft.result(), k -> new ArrayList<>()).add(craft));
    }

    /** Makes all of {@code amount} anew, whatever there is of it already. */
    public static <K, M> Plan<K, M> plan(List<Craft<K, M>> crafts, Map<K, Long> stock, K wanted, long amount, Limits limits) {
        Planner<K, M> planner = new Planner<>(crafts, limits);
        if (amount < 1 || !planner.ways.containsKey(wanted)) {
            return new Plan<>(wanted, amount, Outcome.NO_WAY, List.of(), Map.of(), Map.of());
        }
        planner.findAttainable(crafts, stock.keySet());
        for (boolean firstWayOnly : new boolean[] {!planner.attainable.contains(wanted), true}) {
            planner.begin(stock, firstWayOnly);
            try {
                planner.make(wanted, amount, 0);
                return new Plan<>(wanted, amount, planner.missing.isEmpty() ? Outcome.READY : Outcome.MISSING,
                        List.copyOf(planner.steps), new LinkedHashMap<>(planner.used), new LinkedHashMap<>(planner.missing));
            } catch (TooLarge e) {
                // The first way that it finds may still be short enough.
            }
        }
        return new Plan<>(wanted, amount, Outcome.TOO_LARGE, List.of(), Map.of(), Map.of());
    }

    private void begin(Map<K, Long> stock, boolean firstWayOnly) {
        this.stock.clear();
        this.stock.putAll(stock);
        spare.clear();
        used.clear();
        missing.clear();
        missingTotal = 0;
        steps.clear();
        undo.clear();
        path.clear();
        circle = null;
        tries = 0;
        this.firstWayOnly = firstWayOnly;
    }

    /** Everything that could be had if there were enough of each kind that there is. Spares a search that cannot succeed. */
    private void findAttainable(List<Craft<K, M>> crafts, Set<K> stocked) {
        attainable.addAll(stocked);
        List<Craft<K, M>> open = new ArrayList<>(crafts);
        boolean more = true;
        while (more) {
            more = open.removeIf(craft -> {
                boolean can = craft.needs().stream().allMatch(need -> need.options().stream().anyMatch(attainable::contains));
                if (can) {
                    attainable.add(craft.result());
                    attainable.addAll(craft.leftovers().keySet());
                }
                return can;
            });
        }
    }

    // ---- searching ----

    private void obtain(K key, long amount, int depth) {
        long rest = amount - take(key, amount);
        if (rest > 0) {
            if (canMake(key, depth)) {
                make(key, rest, depth);
            } else {
                miss(key, rest);
            }
        }
    }

    private boolean canMake(K key, int depth) {
        return depth < limits.depth && ways.containsKey(key) && !path.contains(key) && (firstWayOnly || attainable.contains(key));
    }

    private void make(K key, long amount, int depth) {
        if (++tries > limits.tries) {
            throw new TooLarge();
        }
        List<Craft<K, M>> crafts = ordered(ways.get(key), amount);
        int mark = undo.size();
        best(crafts.size(), i -> run(crafts.get(i), amount, depth));
        if (circle != null) {
            // It would take the thing itself to make it, so it helps nobody to hear what else that takes.
            rollBack(mark);
            K end = circle;
            miss(key, amount);
            circle = end.equals(key) ? null : end;
        }
    }

    private interface Attempt {
        void at(int i);
    }

    /** Does the first that lacks nothing, or the one that lacks least. */
    private void best(int count, Attempt attempt) {
        int best = 0;
        long least = Long.MAX_VALUE;
        for (int i = 0; i < (firstWayOnly ? 1 : count); i++) {
            int mark = undo.size();
            long before = missingTotal;
            circle = null;
            attempt.at(i);
            long lacks = missingTotal - before;
            if (lacks == 0 || count == 1 || firstWayOnly) {
                return;
            }
            if (lacks < least) {
                least = lacks;
                best = i;
            }
            rollBack(mark);
        }
        circle = null;
        attempt.at(best);
    }

    /** Those whose ingredients lie ready come first, then those whose maker has least to do, then the thriftiest. */
    private List<Craft<K, M>> ordered(List<Craft<K, M>> crafts, long amount) {
        if (crafts.size() == 1) {
            return crafts;
        }
        Map<Craft<K, M>, Long> unready = new HashMap<>();
        for (Craft<K, M> craft : crafts) {
            long runs = Math.ceilDiv(amount, craft.makes());
            unready.put(craft, craft.needs().stream().filter(need -> !ready(need, need.count() * runs)).count());
        }
        List<Craft<K, M>> sorted = new ArrayList<>(crafts);
        sorted.sort(Comparator.<Craft<K, M>>comparingLong(unready::get).thenComparingInt(Craft::burden)
                .thenComparingDouble(craft -> craft.needs().stream().mapToInt(Craft.Need::count).sum() / (double) craft.makes()));
        return sorted;
    }

    private boolean ready(Craft.Need<K> need, long amount) {
        long there = 0;
        for (K option : need.options()) {
            there += there(option);
        }
        return there >= amount;
    }

    private void run(Craft<K, M> craft, long amount, int depth) {
        long runs = Math.ceilDiv(amount, craft.makes());
        path.add(craft.result());
        List<Craft.Need<K>> needs = craft.needs();
        List<Map<K, Long>> inputs = new ArrayList<>(Collections.nCopies(needs.size(), null));
        try {
            // What lies ready is taken first, before something else is made out of it.
            boolean[] ready = new boolean[needs.size()];
            for (boolean now : new boolean[] {true, false}) {
                for (int i = 0; i < ready.length; i++) {
                    long total = Math.multiplyExact(needs.get(i).count(), runs);
                    ready[i] = now ? ready(needs.get(i), total) : ready[i];
                    if (ready[i] == now) {
                        inputs.set(i, gather(needs.get(i), total, depth + 1));
                    }
                }
            }
        } finally {
            path.remove(craft.result());
        }
        if (steps.size() >= limits.steps) {
            throw new TooLarge();
        }
        steps.add(new Step<>(craft, runs, List.copyOf(inputs)));
        undo.add(steps::removeLast);
        change(spare, craft.result(), runs * craft.makes() - amount);
        craft.leftovers().forEach((key, count) -> change(spare, key, count * runs));
    }

    /** From one option if that is enough, else from all that there are, and the rest of whichever can be made. */
    private Map<K, Long> gather(Craft.Need<K> need, long amount, int depth) {
        Map<K, Long> taken = new LinkedHashMap<>();
        for (K option : need.options()) {
            if (there(option) >= amount) {
                taken.put(option, take(option, amount));
                return taken;
            }
        }
        long rest = amount;
        for (K option : need.options()) {
            long got = take(option, rest);
            if (got > 0) {
                taken.put(option, got);
                rest -= got;
            }
        }
        if (rest > 0) {
            long still = rest;
            List<K> makeable = need.options().stream().filter(option -> canMake(option, depth)).toList();
            if (makeable.isEmpty()) {
                K likeliest = taken.isEmpty() ? need.options().getFirst() : taken.keySet().iterator().next();
                miss(likeliest, rest);
                taken.merge(likeliest, rest, Long::sum);
            } else {
                int[] made = new int[1];
                best(makeable.size(), i -> {
                    made[0] = i;
                    obtain(makeable.get(i), still, depth);
                });
                taken.merge(makeable.get(made[0]), rest, Long::sum);
            }
        }
        return taken;
    }

    // ---- accounts that can be rolled back ----

    private long there(K key) {
        return spare.getOrDefault(key, 0L) + stock.getOrDefault(key, 0L);
    }

    private long take(K key, long amount) {
        long ofSpare = Math.min(amount, spare.getOrDefault(key, 0L));
        long ofStock = Math.min(amount - ofSpare, stock.getOrDefault(key, 0L));
        change(spare, key, -ofSpare);
        change(stock, key, -ofStock);
        change(used, key, ofStock);
        return ofSpare + ofStock;
    }

    private void miss(K key, long amount) {
        change(missing, key, amount);
        missingTotal += amount;
        undo.add(() -> missingTotal -= amount);
        circle = path.contains(key) ? key : circle;
    }

    private void change(Map<K, Long> account, K key, long by) {
        if (by != 0) {
            add(account, key, by);
            undo.add(() -> add(account, key, -by));
        }
    }

    private static <K> void add(Map<K, Long> account, K key, long by) {
        if (account.merge(key, by, Long::sum) == 0) {
            account.remove(key);
        }
    }

    private void rollBack(int mark) {
        while (undo.size() > mark) {
            undo.removeLast().run();
        }
    }
}
