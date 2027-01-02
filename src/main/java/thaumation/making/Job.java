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
        /** Whether the maker has been asked for the ingredients back, once it is called off. */
        boolean askedBack;
        /** Once it is called off: ingredients that came back. */
        final Map<K, Long> recalled = new LinkedHashMap<>();
        private long recalledRuns;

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

        public long lastNews() {
            return lastNews;
        }

        public long retryAt() {
            return retryAt;
        }

        /** Counted out, and not yet sent. */
        public Map<K, Long> owed() {
            return owed;
        }

        /** On its way there. */
        public Map<K, Long> travelling() {
            return travelling;
        }

        /** What of an ingredient may still lie with the maker, as it has not brought what it was for. */
        public long within(Craft.Need<K> need) {
            return (begun - done()) * need.count();
        }

        public boolean finished() {
            return begun >= runs && owed.isEmpty() && travelling.isEmpty() && due.isEmpty();
        }

        /** So many ingredients came back, so it will make that much less. */
        void recall(K key, long count) {
            Job.add(recalled, key, count);
            long runs = 0;
            for (Craft.Need<K> need : craft.needs()) {
                long back = need.options().stream().mapToLong(option -> recalled.getOrDefault(option, 0L)).sum();
                runs = Math.max(runs, Math.ceilDiv(back, need.count()));
            }
            long more = Math.min(runs - recalledRuns, begun - done());
            if (more > 0) {
                recalledRuns = runs;
                Job.add(due, craft.result(), -more * craft.makes());
                craft.leftovers().forEach((left, each) -> Job.add(due, left, -more * each));
            }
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
    /** What it lacks, and nothing under way will bring. */
    final Map<K, Long> lacks = new LinkedHashMap<>();
    /** What has been sent for where it is offered. */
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

    public Map<K, Long> lacks() {
        return lacks;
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
