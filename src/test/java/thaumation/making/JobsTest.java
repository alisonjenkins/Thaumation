package thaumation.making;

import static thaumation.UnitTests.check;
import static thaumation.UnitTests.equal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import thaumation.making.Craft.Need;
import thaumation.making.Job.Task;
import thaumation.making.Plan.Outcome;
import thaumation.storage.Vault;

public final class JobsTest {
    private static final UUID ANYONE = new UUID(1, 2);
    private static final Planner.Limits LIMITS = new Planner.Limits(16, 256, 20_000);
    private static final List<Craft<String, String>> CRAFTS = List.of(
            craft("press", "sugar", 1, Map.of(), Map.of("cane", 1)),
            craft("oven", "cake", 1, Map.of("bucket", 3), Map.of("milk", 3, "sugar", 2, "egg", 1, "wheat", 3)),
            craft("saw", "plank", 4, Map.of(), Map.of("log", 1)),
            craft("bench", "stick", 4, Map.of(), Map.of("plank", 2)),
            craft("joiner", "crate", 1, Map.of(), Map.of("plank", 6, "stick", 3)));
    /** So chosen that no craft makes or destroys any of it. */
    private static final Map<String, Long> WORTH = Map.of("cane", 1L, "sugar", 1L, "milk", 5L, "bucket", 3L, "egg", 2L, "wheat", 1L,
            "cake", 13L, "log", 8L, "plank", 2L, "stick", 1L);

    private JobsTest() {
    }

    private static Craft<String, String> craft(String maker, String result, int makes, Map<String, Integer> leftovers, Map<String, Integer> needs) {
        return new Craft<>(maker, needs.entrySet().stream().map(e -> new Need<>(List.of(e.getKey()), e.getValue())).toList(), result, makes, leftovers, 0);
    }

    private static long worth(String item) {
        return item.equals("crate") ? 15 : WORTH.get(item);
    }

    /** A world of makers, and streams that take a while. */
    private static final class World {
        final Vault<String> vault = new Vault<>(() -> new Vault.Limits(1000, 1_000_000));
        final Jobs<String, String> jobs = new Jobs<>(vault);
        final Map<String, Map<String, Long>> inside = new HashMap<>();
        final Random random;
        long clock;
        /** One that never gives anything back. */
        String dead = "";

        private record Trip(int errand, String item, int count, String to, boolean home, long due) {
        }

        List<Trip> trips = new ArrayList<>();

        World(long seed) {
            random = new Random(seed);
        }

        long worthOfAll() {
            long sum = 0;
            for (var entry : vault.entries()) {
                sum += entry.count() * worth(entry.key());
            }
            for (Trip trip : trips) {
                sum += trip.count * worth(trip.item);
            }
            for (Map<String, Long> things : inside.values()) {
                for (var e : things.entrySet()) {
                    sum += e.getValue() * worth(e.getKey());
                }
            }
            return sum;
        }

        Job<String, String> ask(String item, long amount) {
            Map<String, Long> stock = new HashMap<>();
            vault.entries().forEach(e -> stock.put(e.key(), vault.free(e.key())));
            stock.values().removeIf(count -> count == 0);
            return jobs.start(Planner.plan(CRAFTS, stock, item, amount, LIMITS), Map.of(), ANYONE, null, clock);
        }

        void tick() {
            clock++;
            for (Trip trip : List.copyOf(trips)) {
                if (trip.due <= clock) {
                    trips.remove(trip);
                    land(trip);
                }
            }
            for (String maker : List.of("press", "oven", "saw", "bench", "joiner")) {
                work(maker);
                Task<String, String> task = jobs.at(maker);
                if (task == null || task.retryAt > clock) {
                    continue;
                }
                Job<String, String> job = jobs.all().stream().filter(j -> j.tasks().contains(task)).findFirst().orElseThrow();
                jobs.begin(job, task, jobs.roomFor(task, craft -> 2), clock);
                for (String item : List.copyOf(task.owed.keySet())) {
                    int sent = jobs.ship(job, task, item, 1 + random.nextInt(4));
                    if (sent > 0) {
                        trips.add(new Trip(task.errand(), item, sent, maker, false, clock + 1 + random.nextInt(9)));
                    }
                }
            }
            jobs.all().forEach(jobs::supply);
            jobs.finish(clock, 60);
            for (var entry : vault.entries()) {
                check(vault.promised(entry.key()) <= entry.count(), "promised more " + entry.key() + " than there is");
            }
        }

        private void land(Trip trip) {
            if (trip.home) {
                vault.arrive(trip.item, trip.count);
                if (trip.errand == 0) {
                    jobs.arrived(0, trip.item, trip.count, clock);
                } else {
                    jobs.returned(trip.errand, trip.item, trip.count, clock + 5);
                }
                return;
            }
            int taken = random.nextInt(4) == 0 ? random.nextInt(trip.count + 1) : trip.count;
            if (taken > 0) {
                vault.settle(trip.item, taken);
                jobs.delivered(trip.errand, trip.item, taken, clock);
                inside.computeIfAbsent(trip.to, k -> new HashMap<>()).merge(trip.item, (long) taken, Long::sum);
            }
            if (taken < trip.count) {
                trips.add(new Trip(trip.errand, trip.item, trip.count - taken, trip.to, true, clock + 3));
            }
        }

        private void work(String maker) {
            Map<String, Long> things = inside.get(maker);
            if (things == null || maker.equals(dead) || random.nextInt(3) > 0) {
                return;
            }
            for (Craft<String, String> craft : CRAFTS) {
                if (!craft.maker().equals(maker)
                        || !craft.needs().stream().allMatch(need -> things.getOrDefault(need.options().getFirst(), 0L) >= need.count())) {
                    continue;
                }
                craft.needs().forEach(need -> Job.add(things, need.options().getFirst(), -need.count()));
                bringHome(craft.result(), craft.makes());
                craft.leftovers().forEach(this::bringHome);
                return;
            }
        }

        private void bringHome(String item, int count) {
            vault.depart(item, count);
            trips.add(new Trip(0, item, count, "", true, clock + 1 + random.nextInt(9)));
        }

        /** As if the world were saved and opened again. */
        void reopen() {
            List<Jobs.Saved<String, String>> saved = List.copyOf(jobs.save());
            Map<Integer, Map<String, Long>> onTheWay = new HashMap<>();
            trips.forEach(trip -> onTheWay.computeIfAbsent(trip.errand, k -> new HashMap<>()).merge(trip.item, (long) trip.count, Long::sum));
            jobs.clear();
            jobs.load(saved, onTheWay, clock);
        }

        void until(int ticks, java.util.function.BooleanSupplier done) {
            for (int i = 0; i < ticks && !done.getAsBoolean(); i++) {
                tick();
            }
            check(done.getAsBoolean(), "still not done: " + jobs.save());
        }

        long has(String item) {
            return vault.entry(item) == null ? 0 : vault.entry(item).count();
        }
    }

    private static World stocked(long seed) {
        World w = new World(seed);
        Map.of("cane", 12L, "milk", 18L, "egg", 6L, "wheat", 18L, "log", 20L).forEach(w.vault::restore);
        return w;
    }

    public static void threeStepsAndBucketsHome() {
        World w = stocked(1);
        check(w.ask("cake", 4) != null, "no job");
        w.until(3000, w.jobs::isEmpty);
        equal(4L, w.has("cake"));
        equal(12L, w.has("bucket"));
        equal(4L, w.has("cane"));
        equal(0L, w.vault.promised("cane"));
    }

    public static void whatIsNeededLaterStaysSetAside() {
        World w = stocked(2);
        w.ask("crate", 2);
        w.until(3000, () -> {
            check(w.vault.free("plank") <= 3, "planks that are needed can be taken");
            return w.jobs.isEmpty();
        });
        equal(2L, w.has("crate"));
    }

    public static void theSecondJobCannotHaveWhatIsPromised() {
        World w = stocked(3);
        check(w.ask("sugar", 7) != null, "no first job");
        check(w.ask("sugar", 6) == null, "promised twice");
        check(w.ask("sugar", 5) != null, "no second job");
        w.until(3000, w.jobs::isEmpty);
        equal(12L, w.has("sugar"));
    }

    public static void aPlanThatNoLongerHolds() {
        World w = stocked(4);
        Plan<String, String> plan = Planner.plan(CRAFTS, Map.of("cane", 12L), "sugar", 12, LIMITS);
        w.vault.extract(w.vault.entry("cane").id(), 1, false);
        check(w.jobs.start(plan, Map.of(), ANYONE, null, 0) == null, "began without cane");
        equal(0L, w.vault.promised("cane"));
    }

    public static void aMakerThatNeverDelivers() {
        World w = stocked(5);
        w.dead = "oven";
        Job<String, String> job = w.ask("cake", 2);
        long worth = w.worthOfAll();
        for (int i = 0; i < 2000; i++) {
            w.tick();
        }
        equal(1, w.jobs.all().size());
        equal(0L, job.made());
        w.jobs.cancel(job, w.clock);
        w.until(200, w.jobs::isEmpty);
        equal(worth, w.worthOfAll());
        equal(12L, w.vault.free("milk") + w.inside.get("oven").get("milk") - 6);
    }

    public static void cancelledBeforeAnythingWasSent() {
        World w = stocked(6);
        w.jobs.cancel(w.ask("cake", 2), 0);
        check(w.jobs.isEmpty(), "still there");
        equal(18L, w.vault.free("milk"));
    }

    /** Anything at any time: asking, calling off, saving and loading. Nothing may be lost or doubled. */
    public static void nothingIsLostWhateverHappens() {
        List<String> wishes = List.of("cake", "sugar", "crate", "stick", "plank");
        for (int seed = 0; seed < 300; seed++) {
            World w = stocked(seed);
            long worth = w.worthOfAll();
            for (int i = 0; i < 400; i++) {
                int dice = w.random.nextInt(60);
                if (dice < 2) {
                    w.ask(wishes.get(w.random.nextInt(wishes.size())), 1 + w.random.nextInt(5));
                } else if (dice == 2 && !w.jobs.isEmpty()) {
                    w.jobs.cancel(w.jobs.all().get(w.random.nextInt(w.jobs.all().size())), w.clock);
                } else if (dice == 3) {
                    w.reopen();
                }
                w.tick();
                equal(worth, w.worthOfAll());
            }
            w.until(6000, () -> w.jobs.isEmpty() && w.trips.isEmpty());
            equal(worth, w.worthOfAll());
            for (var entry : w.vault.entries()) {
                equal(0L, w.vault.promised(entry.key()));
            }
        }
        equal(Outcome.NO_WAY, Planner.plan(CRAFTS, Map.of(), "milk", 1, LIMITS).outcome());
    }
}
