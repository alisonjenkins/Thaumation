package thaumation.calling;

import static thaumation.UnitTests.check;
import static thaumation.UnitTests.equal;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import thaumation.calling.Pulls.Rules;

public final class PullsTest {
    private static final Rules USUAL = new Rules(7, 140, 1200, 2);
    private static final Map<String, Integer> PLENTY = Map.of("ordo", 31, "vacuos", 31, "motus", 31);

    private static Pulls<String, String> pulls(Rules rules, int seed) {
        Random random = new Random(seed);
        return new Pulls<>(rules, Pulls.plan(PLENTY, rules.count(), random), random);
    }

    public static void answeringEveryPullWins() {
        for (int moorings = 2; moorings <= 8; moorings++) {
            List<String> names = List.of("a", "b", "c", "d", "e", "f", "g", "h").subList(0, moorings);
            Pulls<String, String> pulls = pulls(USUAL, moorings);
            int most = 0;
            int begun = 0;
            while (!pulls.won()) {
                check(!pulls.lost() && pulls.age() < 1300, "not won at " + pulls.age());
                var step = pulls.tick(names);
                begun += step.begun() == null ? 0 : 1;
                most = Math.max(most, pulls.open().size());
                Set<String> pulled = new HashSet<>();
                pulls.open().forEach(p -> check(pulled.add(p.mooring()), "pulled twice at once"));
                // As late as a player can be.
                List.copyOf(pulls.open()).stream().filter(p -> pulls.age() == p.until()).forEach(pulls::answer);
            }
            equal(7, begun);
            equal(2, most);
            equal(0, pulls.slips());
            check(pulls.age() > 1100, "over at " + pulls.age());
        }
    }

    public static void theThirdSlipLoses() {
        Pulls<String, String> pulls = pulls(USUAL, 1);
        while (pulls.slips() < 2) {
            pulls.tick(List.of("a", "b"));
            check(!pulls.lost(), "lost too soon");
        }
        while (pulls.slips() < 3) {
            check(!pulls.won() && !pulls.lost(), "over too soon");
            pulls.tick(List.of("a", "b"));
        }
        check(pulls.lost() && !pulls.won(), "not lost");
    }

    public static void twoSlipsAtTheEndStillWin() {
        Pulls<String, String> pulls = pulls(USUAL, 2);
        int[] answered = {0};
        while (!pulls.won()) {
            check(!pulls.lost(), "lost");
            pulls.tick(List.of("a", "b"));
            if (answered[0] < 5 && !pulls.open().isEmpty()) {
                pulls.answer(pulls.open().get(0));
                answered[0]++;
            }
        }
        equal(2, pulls.slips());
    }

    public static void neverThreeAtOnce() {
        for (int window : new int[] {1, 20, 140, 600}) {
            for (int length : new int[] {20, 200, 1200, 5000}) {
                for (int count : new int[] {1, 2, 3, 7, 30}) {
                    Pulls<String, String> pulls = pulls(new Rules(count, window, length, 1000), 3);
                    while (!pulls.won()) {
                        pulls.tick(List.of("a", "b", "c", "d"));
                        check(pulls.open().size() <= 2, "three at once");
                    }
                }
            }
        }
    }

    public static void planAsksOnlyForWhatIsThere() {
        for (int seed = 0; seed < 200; seed++) {
            List<String> plan = Pulls.plan(Map.of("ordo", 1, "vacuos", 2, "motus", 9), 7, new Random(seed));
            equal(7, plan.size());
            equal(1L, plan.stream().filter("ordo"::equals).count());
            equal(2L, plan.stream().filter("vacuos"::equals).count());
            equal(3, new HashSet<>(plan.subList(0, 3)).size());
        }
        equal(4, Pulls.plan(Map.of("ordo", 1, "vacuos", 3, "motus", 0), 7, new Random(1)).size());
    }

    public static void needsShrinkAsPullsAreMet() {
        Pulls<String, String> pulls = pulls(USUAL, 4);
        int need = 7;
        equal(need, pulls.needs().values().stream().mapToInt(i -> i).sum());
        while (!pulls.won()) {
            pulls.tick(List.of("a", "b"));
            if (!pulls.open().isEmpty()) {
                pulls.answer(pulls.open().get(0));
                equal(--need, pulls.needs().values().stream().mapToInt(i -> i).sum());
            }
        }
        equal(0, need);
    }
}
