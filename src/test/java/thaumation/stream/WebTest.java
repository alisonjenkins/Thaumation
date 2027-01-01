package thaumation.stream;

import static thaumation.UnitTests.check;
import static thaumation.UnitTests.equal;

import java.util.List;
import java.util.Map;
import java.util.Random;

/** Places are points on a line, and the root is at 0. */
public final class WebTest {
    private static Web<Integer> web(int... joins) {
        Web<Integer> w = new Web<>(0, (a, b) -> Math.abs(a - b));
        for (int i = 0; i < joins.length; i += 2) {
            w.join(joins[i], false, joins[i + 1], false);
        }
        return w;
    }

    public static void theShortestWayIsTaken() {
        Web<Integer> w = web(0, 9, 9, 5, 0, 2, 2, 5);
        equal(List.of(0, 2, 5), w.way(5).path());
        equal(5.0, w.way(5).length());
        w.part(2, 0);
        equal(List.of(0, 9, 5), w.way(5).path());
        equal(13.0, w.way(5).length());
    }

    public static void noWayLeadsThroughAnEnd() {
        Web<Integer> w = web(0, 1);
        w.join(1, false, 2, true);
        w.join(2, true, 3, false);
        equal(List.of(0, 1, 2), w.way(2).path());
        equal(null, w.way(3));
        w.join(0, false, 3, false);
        equal(List.of(0, 3), w.way(3).path());
    }

    public static void endsAreNeverJoinedToEachOther() {
        Web<Integer> w = web();
        try {
            w.join(1, true, 2, true);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("two ends were joined");
    }

    public static void aClosedJoinIsKeptButNotUsed() {
        Web<Integer> w = web(0, 1, 1, 2);
        check(w.setOpen(1, 2, false), "news");
        check(!w.setOpen(2, 1, false), "no news the second time");
        equal(null, w.way(2));
        check(w.joined(2, 1), "still joined");
        w.setOpen(2, 1, true);
        equal(List.of(0, 1, 2), w.way(2).path());
    }

    public static void whatIsJoinedToNothingIsForgotten() {
        Web<Integer> w = web(0, 1, 1, 2, 2, 3);
        equal(List.of(1, 0), w.remove(1));
        equal(null, w.way(3));
        check(w.contains(3) && w.contains(2), "an island is kept");
        equal(2, w.size());
        equal(List.of(2, 3), w.part(2, 3));
        equal(0, w.size());
    }

    public static void everyJoinIsListedOnce() {
        Web<Integer> w = web(0, 1, 1, 2, 2, 0);
        equal(List.of(Map.entry(0, 1), Map.entry(0, 2), Map.entry(1, 2)), w.joins());
    }

    public static void waysAreAlwaysOpenAndEndWhereTheyShould() {
        Random random = new Random(7);
        Web<Integer> w = web();
        for (int i = 0; i < 20_000; i++) {
            int a = random.nextInt(12);
            int b = random.nextInt(12);
            switch (random.nextInt(5)) {
                case 0, 1 -> {
                    if (a != b && !(a > 8 && b > 8)) {
                        w.join(a, a > 8, b, b > 8);
                    }
                }
                case 2 -> w.part(a, b);
                case 3 -> w.setOpen(a, b, random.nextBoolean());
                default -> {
                    if (random.nextInt(4) == 0) {
                        w.remove(a);
                    }
                }
            }
            for (int place : w.places()) {
                check(!w.neighbours(place).isEmpty(), "a place joined to nothing");
                Web.Way<Integer> way = w.way(place);
                if (way == null) {
                    continue;
                }
                double length = 0;
                for (int s = 1; s < way.path().size(); s++) {
                    int from = way.path().get(s - 1);
                    check(w.open(from, way.path().get(s)), "a closed join was used");
                    check(!w.isEnd(from), "went through an end");
                    length += Math.abs(from - way.path().get(s));
                }
                equal(0, way.path().getFirst());
                equal(place, way.path().getLast());
                equal(length, way.length());
            }
        }
    }
}
