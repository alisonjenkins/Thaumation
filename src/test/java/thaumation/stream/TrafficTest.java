package thaumation.stream;

import static thaumation.UnitTests.check;
import static thaumation.UnitTests.equal;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import thaumation.storage.Vault;

public final class TrafficTest {
    private static final Web.Way<Integer> WAY = new Web.Way<>(List.of(0, 10, 15), List.of(0.0, 10.0, 15.0));

    public static void itArrivesWhenTheWayIsDone() {
        Traffic<String, Integer> t = new Traffic<>();
        t.send("log", 5, WAY, 16, 0.5, 100);
        equal(null, t.arrived(129));
        equal(7.5, t.journeys().iterator().next().at(115));
        equal(5, t.arrived(130).count());
        check(t.isEmpty(), "nothing left");
    }

    public static void aFetchedThingTravelsToTheRoot() {
        Traffic<String, Integer> t = new Traffic<>();
        Traffic.Journey<String, Integer> j = t.fetch("log", 5, WAY, 16, 1, 0);
        equal(15.0, j.at(0));
        equal(11.0, j.at(4));
        check(t.arrived(15).home(), "home");
    }

    public static void aCutAheadTurnsItRound() {
        Traffic<String, Integer> t = new Traffic<>();
        t.send("log", 5, WAY, 16, 1, 0);
        t.cut(15, 10, 4);
        Traffic.Journey<String, Integer> j = t.arrived(8);
        check(j.home(), "home");
        equal(4.0, j.from());
    }

    public static void aCutBehindLetsItGoOn() {
        Traffic<String, Integer> t = new Traffic<>();
        t.send("log", 5, WAY, 16, 1, 0);
        t.cut(0, 10, 12);
        check(!t.arrived(15).home(), "went on");
    }

    public static void whatDoesNotFitTurnsHome() {
        Traffic<String, Integer> t = new Traffic<>();
        t.send("log", 5, WAY, 16, 1, 0);
        Traffic.Journey<String, Integer> j = t.arrived(15);
        t.turn(j, 2, 15);
        equal(null, t.arrived(29));
        equal(2, t.arrived(30).count());
    }

    public static void aSlowThingQuickensWhereItIs() {
        Traffic<Integer, Integer> t = new Traffic<>();
        t.send(1, 5, WAY, 16, 0.1, 0);
        t.send(2, 5, WAY, 16, 1, 0);
        t.quicken(1, 50);
        equal(null, t.arrived(14));
        equal(2, t.arrived(50).item());
        equal(null, t.arrived(59));
        Traffic.Journey<Integer, Integer> slow = t.arrived(60);
        equal(1, slow.item());
        equal(0, slow.id());
        equal(0, t.size());
    }

    public static void onlyWhatIsNewIsNews() {
        Traffic<String, Integer> t = new Traffic<>();
        t.send("log", 5, WAY, 16, 1, 0);
        equal(1, t.drainNews().size());
        equal(0, t.drainNews().size());
        t.cut(0, 10, 2);
        equal(1, t.drainNews().size());
    }

    public static void nothingIsLostOrMade() {
        Random random = new Random(5);
        for (int round = 0; round < 50; round++) {
            Vault<Integer> storm = new Vault<>(() -> new Vault.Limits(8, 2000));
            Traffic<Integer, Integer> t = new Traffic<>();
            Map<Integer, Integer> chest = new HashMap<>();
            for (int k = 0; k < 6; k++) {
                storm.insert(k, 200, false);
                chest.put(k, 200);
            }
            for (long now = 0; now < 600; now++) {
                int k = random.nextInt(6);
                switch (random.nextInt(8)) {
                    case 0, 1 -> {
                        Vault.Entry<Integer> entry = storm.entry(k);
                        int n = entry == null ? 0 : (int) storm.send(entry.id(), 1 + random.nextInt(64));
                        if (n > 0) {
                            t.send(k, n, WAY, 16, 0.5, now);
                        }
                    }
                    case 2, 3 -> {
                        int n = (int) storm.expect(k, Math.min(chest.get(k), 1 + random.nextInt(64)));
                        if (n > 0) {
                            chest.merge(k, -n, Integer::sum);
                            t.fetch(k, n, WAY, 16, 0.5, now);
                        }
                    }
                    case 4 -> t.cut(0, 10, now);
                    case 5 -> t.cut(10, 15, now);
                    default -> storm.insert(k, 0, false);
                }
                for (Traffic.Journey<Integer, Integer> j = t.arrived(now); j != null; j = t.arrived(now)) {
                    if (j.home()) {
                        storm.arrive(j.item(), j.count());
                    } else {
                        int fits = random.nextInt(j.count() + 1);
                        chest.merge(j.item(), fits, Integer::sum);
                        if (fits > 0) {
                            storm.settle(j.item(), fits);
                        }
                        if (fits < j.count()) {
                            t.turn(j, j.count() - fits, now);
                        }
                    }
                }
                int all = chest.values().stream().mapToInt(Integer::intValue).sum() + (int) storm.total()
                        + t.journeys().stream().mapToInt(Traffic.Journey::count).sum();
                equal(2400, all);
            }
            t.gather(j -> storm.arrive(j.item(), j.count()));
            equal(2400, chest.values().stream().mapToInt(Integer::intValue).sum() + (int) storm.total());
            equal(storm.total(), storm.usedItems());
        }
    }
}
