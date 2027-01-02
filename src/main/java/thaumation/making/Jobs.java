package thaumation.making;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import thaumation.making.Job.Task;
import thaumation.storage.Vault;

/**
 * Keeps account of everything that is being made: what is set aside, what is on its way to a maker and what
 * the makers owe. It moves nothing itself. What it loses track of is still in the storm, on its way or with a
 * maker, and never counted twice.
 */
public final class Jobs<K, M> {
    private final Vault<K> vault;
    /** Those that a player asked for come first, and then the oldest. */
    private final List<Job<K, M>> jobs = new ArrayList<>();
    private int nextId = 1;
    private int nextErrand = 1;
    private int revision;

    public Jobs(Vault<K> vault) {
        this.vault = vault;
    }

    public List<Job<K, M>> all() {
        return jobs;
    }

    public boolean isEmpty() {
        return jobs.isEmpty();
    }

    /** Changes whenever any job does. */
    public int revision() {
        return revision;
    }

    @Nullable
    public Job<K, M> job(int id) {
        return jobs.stream().filter(job -> job.id == id).findFirst().orElse(null);
    }

    private record Found<K, M>(Job<K, M> job, @Nullable Task<K, M> task) {
    }

    @Nullable
    private Found<K, M> find(int errand) {
        for (Job<K, M> job : jobs) {
            if (job.errand == errand) {
                return new Found<>(job, null);
            }
            for (Task<K, M> task : job.tasks) {
                if (task.errand == errand) {
                    return new Found<>(job, task);
                }
            }
        }
        return null;
    }

    // ---- beginning and ending ----

    /** Sets everything aside and begins. Null, with nothing changed, if what the plan counts on is no longer there. */
    @Nullable
    public Job<K, M> start(Plan<K, M> plan, Map<K, Long> offered, UUID owner, @Nullable M keeper, long now) {
        if (plan.outcome() != Plan.Outcome.READY) {
            return null;
        }
        for (Map.Entry<K, Long> used : plan.used().entrySet()) {
            if (vault.free(used.getKey()) + offered.getOrDefault(used.getKey(), 0L) < used.getValue()) {
                return null;
            }
        }
        Job<K, M> job = new Job<>(nextId++, nextErrand++, plan.wanted(), plan.amount(), owner, keeper);
        plan.steps().forEach(step -> job.tasks.add(new Task<>(nextErrand++, step.craft().burdened(0), step.runs(), step.inputs(), now)));
        supply(job);
        enter(job);
        return job;
    }

    private void enter(Job<K, M> job) {
        jobs.add(job);
        jobs.sort(Comparator.<Job<K, M>, Boolean>comparing(j -> j.keeper != null).thenComparingInt(j -> j.id));
        revision++;
    }

    /** Frees what was set aside. The job stays, as {@link Job#ending}, while anything of it is with a maker. */
    public void cancel(Job<K, M> job, long now) {
        job.pot.forEach(vault::release);
        job.pot.clear();
        job.lacks.clear();
        job.ending = true;
        job.tasks.removeIf(task -> {
            task.inputs.forEach(Map::clear);
            task.owed.clear();
            task.runs = task.begun;
            task.lastNews = now;
            return task.finished();
        });
        if (job.tasks.isEmpty()) {
            jobs.remove(job);
        }
        revision++;
    }

    /** True once, when the maker shall give back what a step that was called off has brought there. */
    public boolean askBack(Task<K, M> task) {
        boolean first = !task.askedBack;
        task.askedBack = true;
        revision += first ? 1 : 0;
        return first;
    }

    /** Nobody can tell what goes on there just now, so that does not count as silence. */
    public void outOfSight(Task<K, M> task, long now) {
        task.lastNews = now;
    }

    /** For when the storm itself has been emptied. */
    public void forget() {
        jobs.clear();
        revision++;
    }

    /** Ends them all, for when the Heart goes. What was set aside is free. */
    public void clear() {
        for (Job<K, M> job : jobs) {
            job.pot.forEach(vault::release);
        }
        jobs.clear();
        revision++;
    }

    /** Takes out what is done, and what was called off and has been silent for so long. Returns the jobs that are done. */
    public List<Job<K, M>> finish(long now, long patience) {
        List<Job<K, M>> done = new ArrayList<>();
        jobs.removeIf(job -> {
            boolean over = job.tasks.stream().allMatch(Task::finished);
            boolean silent = job.ending && job.tasks.stream().allMatch(task -> task.finished() || now - task.lastNews > patience);
            if (over && !job.ending) {
                done.add(job);
            }
            if (over || silent) {
                job.pot.forEach(vault::release);
                revision++;
            }
            return over || silent;
        });
        return done;
    }

    // ---- what goes out ----

    /** The step that a maker is at, or the first that it could begin. One at a time, so that they do not mix. */
    @Nullable
    public Task<K, M> at(M maker) {
        Task<K, M> first = null;
        for (Job<K, M> job : jobs) {
            for (Task<K, M> task : job.tasks) {
                if (!task.craft.maker().equals(maker) || task.finished()) {
                    continue;
                }
                if (task.begun > 0) {
                    return task;
                }
                if (first == null && !job.ending && runsReady(job, task, 1) > 0) {
                    first = task;
                }
            }
        }
        return first;
    }

    /** Everything that is being made at any maker, and how many runs are still to come there. */
    public Map<M, Integer> burdens() {
        Map<M, Integer> burdens = new HashMap<>();
        for (Job<K, M> job : jobs) {
            for (Task<K, M> task : job.tasks) {
                burdens.merge(task.craft.maker(), (int) Math.min(Integer.MAX_VALUE / 2, task.runs - task.done()), Math::addExact);
            }
        }
        return burdens;
    }

    /** What one run would take next, or null if all are begun. */
    @Nullable
    private static <K, M> Map<K, Long> nextRun(Task<K, M> task, List<Map<K, Long>> inputs) {
        Map<K, Long> run = new HashMap<>();
        for (int i = 0; i < inputs.size(); i++) {
            long left = task.craft.needs().get(i).count();
            Map<K, Long> input = inputs.get(i);
            while (left > 0 && !input.isEmpty()) {
                Map.Entry<K, Long> first = input.entrySet().iterator().next();
                long taken = Math.min(left, first.getValue());
                run.merge(first.getKey(), taken, Long::sum);
                left -= taken;
                Job.add(input, first.getKey(), -taken);
            }
            if (left > 0) {
                return null;
            }
        }
        return run;
    }

    /** For how many more runs, up to {@code most}, everything has been set aside. Earlier steps have the first claim. */
    public int runsReady(Job<K, M> job, Task<K, M> task, int most) {
        return begin(job, task, most, true);
    }

    /** Counts out the ingredients of as many more runs as it can, up to {@code most}. */
    public int begin(Job<K, M> job, Task<K, M> task, int most, long now) {
        int begun = begin(job, task, most, false);
        if (begun > 0) {
            task.lastNews = now;
            revision++;
        }
        return begun;
    }

    private int begin(Job<K, M> job, Task<K, M> task, int most, boolean simulate) {
        Map<K, Long> free = new HashMap<>();
        List<Map<K, Long>> inputs = simulate ? task.inputs.stream().<Map<K, Long>>map(LinkedHashMap::new).toList() : task.inputs;
        int begun = 0;
        while (begun < most && task.begun + begun < task.runs) {
            List<Map<K, Long>> before = simulate ? null : task.inputs.stream().<Map<K, Long>>map(LinkedHashMap::new).toList();
            Map<K, Long> run = nextRun(task, inputs);
            boolean all = run != null;
            if (all) {
                for (Map.Entry<K, Long> e : run.entrySet()) {
                    free.computeIfAbsent(e.getKey(), key -> claim(job, task, key));
                    all &= free.get(e.getKey()) >= e.getValue();
                }
            }
            if (!all) {
                if (!simulate) {
                    for (int i = 0; i < before.size(); i++) {
                        task.inputs.get(i).clear();
                        task.inputs.get(i).putAll(before.get(i));
                    }
                }
                break;
            }
            run.forEach((key, count) -> free.merge(key, -count, Long::sum));
            begun++;
            if (!simulate) {
                run.forEach((key, count) -> Job.add(task.owed, key, count));
            }
        }
        if (!simulate && begun > 0) {
            task.begun += begun;
            Job.add(task.due, task.craft.result(), (long) begun * task.craft.makes());
            for (Map.Entry<K, Integer> left : task.craft.leftovers().entrySet()) {
                Job.add(task.due, left.getKey(), (long) begun * left.getValue());
            }
        }
        return begun;
    }

    /** What of the pot a step may count out: not what it has counted out already, nor what earlier steps still need. */
    private long claim(Job<K, M> job, Task<K, M> task, K key) {
        long left = job.pot.getOrDefault(key, 0L) - task.owed.getOrDefault(key, 0L);
        boolean earlier = true;
        for (Task<K, M> other : job.tasks) {
            if (other == task) {
                earlier = false;
            } else {
                left -= earlier ? other.unsent(key) : other.owed.getOrDefault(key, 0L);
            }
        }
        return left;
    }

    /** Takes up to {@code most} of what was counted out from the storm, to be sent to the maker. */
    public int ship(Job<K, M> job, Task<K, M> task, K key, int most) {
        int count = (int) Math.min(most, Math.min(task.owed.getOrDefault(key, 0L), job.pot.getOrDefault(key, 0L)));
        if (count > 0) {
            vault.sendPromised(key, count);
            Job.add(job.pot, key, -count);
            Job.add(task.owed, key, -count);
            Job.add(task.travelling, key, count);
            revision++;
        }
        return count;
    }

    /** Sets aside what it lacks, if the storm has come by it some other way, and finds out what it still lacks. */
    public void supply(Job<K, M> job) {
        job.lacks.clear();
        if (job.ending) {
            return;
        }
        Set<K> needed = new LinkedHashSet<>();
        for (Task<K, M> task : job.tasks) {
            needed.addAll(task.owed.keySet());
            task.inputs.forEach(input -> needed.addAll(input.keySet()));
        }
        for (K key : needed) {
            long lack = job.unsent(key) - job.pot.getOrDefault(key, 0L) - job.fetching.getOrDefault(key, 0L);
            for (Task<K, M> task : job.tasks) {
                lack -= task.willBring(key);
            }
            if (lack > 0) {
                long got = vault.promise(key, lack);
                Job.add(job.pot, key, got);
                Job.add(job.lacks, key, lack - got);
                revision += got > 0 ? 1 : 0;
            }
        }
    }

    /** What all of them together lack. */
    public Map<K, Long> lacks() {
        Map<K, Long> all = new HashMap<>();
        jobs.forEach(job -> job.lacks.forEach((key, count) -> all.merge(key, count, Long::sum)));
        return all;
    }

    // ---- what comes back ----

    /** The maker has taken so many. */
    public void delivered(int errand, K key, long count, long now) {
        Found<K, M> found = find(errand);
        if (found != null && found.task != null) {
            Job.add(found.task.travelling, key, -count);
            found.task.lastNews = now;
            revision++;
        }
    }

    /** So many came home again, and lie in the storm. They will be sent once more, but not before {@code retryAt}. */
    public void returned(int errand, K key, long count, long retryAt) {
        Found<K, M> found = find(errand);
        if (found == null || found.task == null) {
            return;
        }
        Job.add(found.task.travelling, key, -count);
        if (!found.job.ending) {
            long kept = vault.promise(key, count);
            Job.add(found.job.pot, key, kept);
            Job.add(found.task.owed, key, count);
            found.task.retryAt = Math.max(found.task.retryAt, retryAt);
        } else {
            found.task.recall(key, count);
            found.task.lastNews = Math.max(found.task.lastNews, retryAt);
        }
        revision++;
    }

    /** So many set out from where they were offered. */
    public void sentFor(Job<K, M> job, K key, long count) {
        Job.add(job.lacks, key, -count);
        Job.add(job.fetching, key, count);
        revision++;
    }

    /** So many came home that were sent for, or that nobody expected. Whoever waits for them has them set aside. */
    public void arrived(int errand, K key, long count, long now) {
        Found<K, M> found = errand == 0 ? null : find(errand);
        if (found != null && found.task == null) {
            Job.add(found.job.fetching, key, -count);
            keep(found.job, key, count);
            revision++;
            return;
        }
        if (errand != 0) {
            return;
        }
        long left = count;
        for (Job<K, M> job : jobs) {
            for (Task<K, M> task : job.tasks) {
                long credited = Math.min(left, task.due.getOrDefault(key, 0L));
                if (credited > 0) {
                    Job.add(task.due, key, -credited);
                    task.lastNews = now;
                    left -= credited;
                    if (key.equals(job.wanted) && key.equals(task.craft.result())) {
                        job.made += credited;
                    }
                    keep(job, key, credited);
                    revision++;
                }
            }
        }
    }

    /** Only what later steps need. The rest is free for anybody at once. */
    private void keep(Job<K, M> job, K key, long count) {
        long more = Math.min(count, job.unsent(key) - job.pot.getOrDefault(key, 0L));
        if (!job.ending && more > 0) {
            Job.add(job.pot, key, vault.promise(key, more));
        }
    }

    /** How many more a maker may be asked for, as {@code mostInside} runs at most are there at once. */
    public int roomFor(Task<K, M> task, ToIntFunction<Craft<K, M>> mostInside) {
        return (int) Math.max(0, mostInside.applyAsInt(task.craft) - (task.begun - task.done()));
    }

    // ---- saving ----

    /** Everything about a job that has to be saved, in plain parts. */
    public record Saved<K, M>(int id, int errand, K wanted, long amount, UUID owner, @Nullable M keeper, long made, boolean ending,
            Map<K, Long> pot, Map<K, Long> fetching, List<SavedTask<K, M>> tasks) {
    }

    public record SavedTask<K, M>(int errand, Craft<K, M> craft, long runs, long begun, List<Map<K, Long>> inputs,
            Map<K, Long> owed, Map<K, Long> travelling, Map<K, Long> due, boolean askedBack) {
    }

    public List<Saved<K, M>> save() {
        return jobs.stream().map(job -> new Saved<>(job.id, job.errand, job.wanted, job.amount, job.owner, job.keeper, job.made, job.ending,
                job.pot, job.fetching, job.tasks.stream().map(task -> new SavedTask<>(task.errand, task.craft, task.runs, task.begun,
                        task.inputs, task.owed, task.travelling, task.due, task.askedBack)).toList())).toList();
    }

    /**
     * After the storm itself has been filled anew. Its promises are made again here.
     *
     * @param onTheWay what is on its way for each errand
     */
    public void load(List<Saved<K, M>> saved, Map<Integer, Map<K, Long>> onTheWay, long now) {
        forget();
        for (Saved<K, M> s : saved) {
            Job<K, M> job = new Job<>(s.id, s.errand, s.wanted, s.amount, s.owner, s.keeper);
            job.made = s.made;
            job.ending = s.ending;
            s.pot.forEach((key, count) -> Job.add(job.pot, key, vault.promise(key, count)));
            job.fetching.putAll(onTheWay.getOrDefault(s.errand, Map.of()));
            for (SavedTask<K, M> t : s.tasks) {
                Task<K, M> task = new Task<>(t.errand, t.craft, t.runs, t.inputs, now);
                task.begun = t.begun;
                task.owed.putAll(t.owed);
                task.travelling.putAll(onTheWay.getOrDefault(t.errand, Map.of()));
                // What set out and is no longer on its way is back in the storm.
                t.travelling.forEach((key, count) -> {
                    if (!s.ending) {
                        Job.add(task.owed, key, Math.max(0, count - task.travelling.getOrDefault(key, 0L)));
                    }
                });
                task.due.putAll(t.due);
                job.tasks.add(task);
                nextErrand = Math.max(nextErrand, t.errand + 1);
            }
            nextId = Math.max(nextId, s.id + 1);
            nextErrand = Math.max(nextErrand, s.errand + 1);
            enter(job);
        }
    }
}
