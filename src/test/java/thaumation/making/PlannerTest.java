package thaumation.making;

import static thaumation.UnitTests.check;
import static thaumation.UnitTests.equal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import thaumation.making.Craft.Need;
import thaumation.making.Plan.Outcome;
import thaumation.making.Plan.Step;

public final class PlannerTest {
    private static final Planner.Limits LIMITS = new Planner.Limits(16, 256, 20_000);

    private PlannerTest() {
    }

    /** "3 milk|cream" is three that may each be either. */
    private static Craft<String, String> craft(String maker, String result, int makes, String... needs) {
        return craft(maker, result, makes, Map.of(), 0, needs);
    }

    private static Craft<String, String> craft(String maker, String result, int makes, Map<String, Integer> leftovers, int burden, String... needs) {
        List<Need<String>> all = new ArrayList<>();
        for (String need : needs) {
            String[] parts = need.split(" ");
            all.add(new Need<>(List.of(parts[1].split("\\|")), Integer.parseInt(parts[0])));
        }
        return new Craft<>(maker, all, result, makes, leftovers, burden);
    }

    private static Plan<String, String> plan(List<Craft<String, String>> crafts, Map<String, Long> stock, String wanted, long amount) {
        Plan<String, String> plan = Planner.plan(crafts, stock, wanted, amount, LIMITS);
        if (plan.outcome() == Outcome.READY) {
            carryOut(plan, stock);
        }
        return plan;
    }

    /** Does every step in turn, and fails if one lacks anything or the plan used more than it says. */
    private static void carryOut(Plan<String, String> plan, Map<String, Long> stock) {
        Map<String, Long> have = new HashMap<>(plan.used());
        plan.used().forEach((key, count) -> check(count <= stock.getOrDefault(key, 0L), "used more " + key + " than there is"));
        for (Step<String, String> step : plan.steps()) {
            for (int i = 0; i < step.inputs().size(); i++) {
                Need<String> need = step.craft().needs().get(i);
                equal(need.count() * step.runs(), step.inputs().get(i).values().stream().mapToLong(Long::longValue).sum());
                step.inputs().get(i).forEach((key, count) -> {
                    check(need.options().contains(key), key + " is no option");
                    check(have.merge(key, -count, Long::sum) >= 0, "not enough " + key + " for " + step);
                });
            }
            have.merge(step.craft().result(), step.runs() * step.craft().makes(), Long::sum);
            step.craft().leftovers().forEach((key, count) -> have.merge(key, count * step.runs(), Long::sum));
        }
        check(have.getOrDefault(plan.wanted(), 0L) >= plan.amount(), "made too little");
    }

    private static List<String> makers(Plan<String, String> plan) {
        return plan.steps().stream().map(step -> step.craft().maker() + " " + step.runs()).toList();
    }

    private static final List<Craft<String, String>> CAKE = List.of(
            craft("oven", "cake", 1, Map.of("bucket", 3), 0, "3 milk", "2 sugar", "1 egg", "3 wheat"),
            craft("press", "sugar", 1, "1 cane"));

    public static void worksThroughSeveralSteps() {
        Plan<String, String> plan = plan(CAKE, Map.of("milk", 6L, "cane", 9L, "sugar", 1L, "egg", 2L, "wheat", 6L), "cake", 2);
        equal(Outcome.READY, plan.outcome());
        equal(List.of("press 3", "oven 2"), makers(plan));
        equal(Map.of("milk", 6L, "cane", 3L, "sugar", 1L, "egg", 2L, "wheat", 6L), plan.used());
    }

    public static void tellsWhatIsMissing() {
        Plan<String, String> plan = plan(CAKE, Map.of("milk", 6L, "cane", 2L, "egg", 1L, "wheat", 6L), "cake", 2);
        equal(Outcome.MISSING, plan.outcome());
        equal(Map.of("cane", 2L, "egg", 1L), plan.missing());
    }

    public static void makesAnewWhatThereIsAlready() {
        Plan<String, String> plan = plan(CAKE, Map.of("sugar", 64L, "cane", 5L), "sugar", 5);
        equal(List.of("press 5"), makers(plan));
        equal(Map.of("cane", 5L), plan.used());
    }

    public static void nobodyMakesIt() {
        equal(Outcome.NO_WAY, plan(CAKE, Map.of("egg", 5L), "egg", 1).outcome());
    }

    public static void usesWhatABatchLeavesOver() {
        List<Craft<String, String>> crafts = List.of(craft("a", "stick", 4, "2 plank"), craft("b", "plank", 4, "1 log"),
                craft("c", "ladder", 3, "7 stick"), craft("d", "tool", 1, "2 stick", "3 plank"));
        Plan<String, String> plan = plan(crafts, Map.of("log", 64L), "tool", 1);
        equal(Outcome.READY, plan.outcome());
        // Five planks: two for a batch of sticks, whose other two sticks stay over, and three more.
        equal(Map.of("log", 2L), plan.used());
    }

    public static void goesRoundInNoCircle() {
        List<Craft<String, String>> crafts = List.of(craft("pack", "block", 1, "9 ingot"), craft("split", "ingot", 9, "1 block"),
                craft("melt", "ingot", 1, "9 nugget"), craft("chip", "nugget", 9, "1 ingot"), craft("smith", "sword", 1, "2 ingot"));
        equal(Map.of("ingot", 2L), plan(crafts, Map.of("stick", 1L), "sword", 1).missing());
        equal(Map.of("block", 1L), plan(crafts, Map.of("block", 3L), "sword", 1).used());
        equal(Outcome.MISSING, plan(crafts, Map.of("nugget", 17L), "sword", 1).outcome());
        equal(Map.of("nugget", 18L), plan(crafts, Map.of("nugget", 18L), "sword", 1).used());
    }

    public static void prefersWhatLiesReady() {
        List<Craft<String, String>> crafts = List.of(craft("far", "glue", 1, "1 resin"), craft("near", "glue", 1, "1 slime"),
                craft("tap", "resin", 1, "1 log"));
        equal(List.of("near 2"), makers(plan(crafts, Map.of("log", 9L, "slime", 2L), "glue", 2)));
        equal(List.of("tap 3", "far 3"), makers(plan(crafts, Map.of("log", 9L, "slime", 2L), "glue", 3)));
    }

    public static void prefersTheIdleMaker() {
        List<Craft<String, String>> crafts = List.of(craft("busy", "dust", 1, Map.of(), 5, "1 stone"), craft("idle", "dust", 1, Map.of(), 0, "1 stone"));
        equal(List.of("idle 1"), makers(plan(crafts, Map.of("stone", 9L), "dust", 1)));
    }

    public static void mixesOptionsOnlyIfItMust() {
        List<Craft<String, String>> crafts = List.of(craft("saw", "chest", 1, "8 oak|birch|ash"), craft("mill", "ash", 4, "1 trunk"));
        equal(Map.of("birch", 8L), plan(crafts, Map.of("oak", 5L, "birch", 8L), "chest", 1).used());
        equal(Map.of("oak", 5L, "birch", 3L), plan(crafts, Map.of("oak", 5L, "birch", 7L), "chest", 1).used());
        equal(Map.of("oak", 5L, "trunk", 1L), plan(crafts, Map.of("oak", 5L, "trunk", 7L), "chest", 1).used());
    }

    /** What the first way uses up may be all that a later need can have. */
    public static void takesAnotherWayWhenTheFirstFallsShort() {
        List<Craft<String, String>> crafts = List.of(craft("x", "gear", 1, "4 iron"), craft("y", "gear", 1, "3 stone", "1 tin"),
                craft("z", "clock", 1, "1 gear", "4 iron"));
        equal(List.of("y 1", "z 1"), makers(plan(crafts, Map.of("iron", 4L, "stone", 3L, "tin", 1L), "clock", 1)));
    }

    public static void staysWithinItsLimits() {
        List<Craft<String, String>> crafts = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            crafts.add(craft("m" + i, "t" + (i + 1), 1, "1 t" + i));
        }
        equal(Outcome.READY, plan(crafts, Map.of("t30", 1L), "t40", 1).outcome());
        equal(Outcome.MISSING, plan(crafts, Map.of("t0", 1L), "t40", 1).outcome());
        List<Craft<String, String>> wide = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            wide.add(craft("w" + i, "part" + i, 1, "1 ore"));
        }
        wide.add(new Craft<>("all", java.util.stream.IntStream.range(0, 300).mapToObj(i -> new Need<>(List.of("part" + i), 1)).toList(), "whole", 1, Map.of(), 0));
        equal(Outcome.TOO_LARGE, plan(wide, Map.of("ore", 999L), "whole", 1).outcome());
    }

    /** Random recipes: a plan that says it is ready can be carried out. */
    public static void everyReadyPlanWorks() {
        Random random = new Random(7);
        int ready = 0;
        for (int round = 0; round < 3000; round++) {
            List<Craft<String, String>> crafts = new ArrayList<>();
            for (int i = 0; i < 14; i++) {
                String[] needs = new String[1 + random.nextInt(3)];
                for (int n = 0; n < needs.length; n++) {
                    needs[n] = 1 + random.nextInt(4) + " k" + random.nextInt(12) + (random.nextBoolean() ? "|k" + random.nextInt(12) : "");
                }
                crafts.add(craft("m" + i, "k" + random.nextInt(12), 1 + random.nextInt(4),
                        random.nextInt(4) == 0 ? Map.of("k" + random.nextInt(12), 1) : Map.of(), random.nextInt(3), needs));
            }
            Map<String, Long> stock = new HashMap<>();
            for (int i = 0; i < 6; i++) {
                stock.put("k" + random.nextInt(12), 1L + random.nextInt(60));
            }
            if (plan(crafts, stock, "k" + random.nextInt(12), 1 + random.nextInt(9)).outcome() == Outcome.READY) {
                ready++;
            }
        }
        check(ready > 500, "only " + ready + " plans were ready");
    }

    /** Ten thousand recipes that hang together, most of which lead nowhere. */
    public static void isQuickWithManyRecipes() {
        Random random = new Random(3);
        List<Craft<String, String>> crafts = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) {
            String[] needs = new String[2 + random.nextInt(4)];
            for (int n = 0; n < needs.length; n++) {
                needs[n] = 1 + random.nextInt(4) + " i" + random.nextInt(Math.max(200, i / 3 + 1)) + "|i" + random.nextInt(Math.max(200, i / 3 + 1));
            }
            crafts.add(craft("m", "i" + (200 + i % 3300), 1 + random.nextInt(4), needs));
        }
        Map<String, Long> stock = new HashMap<>();
        for (int i = 0; i < 200; i++) {
            stock.put("i" + i, 4L + random.nextInt(40));
        }
        long start = System.nanoTime();
        for (int i = 0; i < 40; i++) {
            plan(crafts, stock, "i" + (3499 - i * 7), 3);
        }
        long each = (System.nanoTime() - start) / 40_000_000;
        System.out.println("planning among 10,000 recipes: " + each + " ms each");
        check(each < 500, each + " ms for a plan");
    }
}
