package thaumation.making;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

/** A plan that is being carried out. Only {@link Jobs} changes it. */
public final class Job<K, M> {
    /** One step of it, at one maker. */
    public static final class Task<K, M> {
        final int errand;
        final Craft<K, M> craft;
        long runs;
        /** Runs whose ingredients have been counted out. */
        long begun;
        /** For each need, what the runs not begun will take. */
        final List<Map<K, Long>> inputs;
        /** Counted out, and still in the storm. */
        final Map<K, Long> owed = new LinkedHashMap<>();
        final Map<K, Long> travelling = new LinkedHashMap<>();
        /** What the runs begun have still to bring. */
        final Map<K, Long> due = new LinkedHashMap<>();
        long lastNews;
        long retryAt;
        long recalledRuns;
        /** What keeps it, as a text's key, and what that is about. */
        String why = "";
        @Nullable
        K about;

        Task(int errand, Craft<K, M> craft, long runs, List<Map<K, Long>> inputs, long now) {
            this.errand = errand;
            this.craft = craft;
            this.runs = runs;
            this.inputs = new ArrayList<>();
            inputs.forEach(input -> this.inputs.add(new LinkedHashMap<>(input)));
            lastNews = now;
        }

        public int errand() {
            return errand;
        }

        public Craft<K, M> craft() {
            return craft;
        }

        public long runs() {
            return runs;
        }

        public long begun() {
            return begun;
        }

        /** Runs whose results are all home. */
        public long done() {
            return begun - Math.ceilDiv(due.getOrDefault(craft.result(), 0L), craft.makes());
        }

        public Map<K, Long> due() {
            return due;
        }

        public String why() {
            return why;
        }

        @Nullable
        public K about() {
            return about;
        }

        public boolean finished() {
            return begun >= runs && owed.isEmpty() && travelling.isEmpty() && due.isEmpty();
        }

        public void waitsFor(String why, @Nullable K about) {
            this.why = why;
            this.about = about;
        }

        long unsent(K key) {
            long sum = owed.getOrDefault(key, 0L);
            for (Map<K, Long> input : inputs) {
                sum += input.getOrDefault(key, 0L);
            }
            return sum;
        }

        /** What it has still to bring, its runs not begun included. */
        long willBring(K key) {
            long each = (key.equals(craft.result()) ? craft.makes() : 0) + craft.leftovers().getOrDefault(key, 0);
            return due.getOrDefault(key, 0L) + each * (runs - begun);
        }
    }

    final int id;
    final K wanted;
    final long amount;
    final UUID owner;
    /** The maker that keeps a number in stock and asked for this by itself, if none of the players did. */
    @Nullable
    final M keeper;
    final List<Task<K, M>> tasks = new ArrayList<>();
    /** What of the storm is set aside for it. */
    final Map<K, Long> pot = new LinkedHashMap<>();
    /** What it has still to send for, where it is offered. */
    final Map<K, Long> offered = new LinkedHashMap<>();
    final Map<K, Long> fetching = new LinkedHashMap<>();
    final int errand;
    long made;
    /** Called off. It only waits for what is under way. */
    boolean ending;

    Job(int id, int errand, K wanted, long amount, UUID owner, @Nullable M keeper) {
        this.id = id;
        this.errand = errand;
        this.wanted = wanted;
        this.amount = amount;
        this.owner = owner;
        this.keeper = keeper;
    }

    public int id() {
        return id;
    }

    public int errand() {
        return errand;
    }

    public K wanted() {
        return wanted;
    }

    public long amount() {
        return amount;
    }

    public UUID owner() {
        return owner;
    }

    @Nullable
    public M keeper() {
        return keeper;
    }

    public List<Task<K, M>> tasks() {
        return tasks;
    }

    public Map<K, Long> pot() {
        return pot;
    }

    public Map<K, Long> offered() {
        return offered;
    }

    /** How many of what was wanted have come home. */
    public long made() {
        return made;
    }

    public boolean ending() {
        return ending;
    }

    /** From 0 to 1, over all its steps. */
    public float progress() {
        long runs = 0;
        long done = 0;
        for (Task<K, M> task : tasks) {
            runs += task.runs;
            done += task.done();
        }
        return runs == 0 ? 0 : (float) done / runs;
    }

    long unsent(K key) {
        long sum = 0;
        for (Task<K, M> task : tasks) {
            sum += task.unsent(key);
        }
        return sum;
    }

    static <K> void add(Map<K, Long> account, K key, long by) {
        long now = account.getOrDefault(key, 0L) + by;
        if (now > 0) {
            account.put(key, now);
        } else {
            account.remove(key);
        }
    }
}
