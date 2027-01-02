package thaumation.stream;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * Everything on its way between the root of a web and its ends. Nothing here moves step by step:
 * where a thing is follows from when it set out, so a journey costs nothing until it is over.
 */
public final class Traffic<K, P> {
    /**
     * @param target what the thing is for, beyond the end of the way
     * @param home   true if it travels to the root
     * @param from   how far from the root it was at the time {@code left}
     * @param speed  distance per tick
     * @param due    when to look whether it can arrive
     * @param errand whose it is, or 0 if nobody waits for it
     */
    public record Journey<K, P>(int id, K item, int count, Web.Way<P> way, P target, boolean home, double from, double speed, long left, long due,
            int errand) {
        public double at(long now) {
            double gone = Math.max(0, now - left) * speed;
            return home ? Math.max(0, from - gone) : Math.min(way.length(), from + gone);
        }
    }

    private record Turn(long due, int id) {
    }

    private final TreeMap<Turn, Journey<K, P>> journeys = new TreeMap<>(Comparator.comparingLong(Turn::due).thenComparingInt(Turn::id));
    private List<Journey<K, P>> news = new ArrayList<>();
    private int nextId;

    public int size() {
        return journeys.size();
    }

    public boolean isEmpty() {
        return journeys.isEmpty();
    }

    public Collection<Journey<K, P>> journeys() {
        return journeys.values();
    }

    public Journey<K, P> send(K item, int count, Web.Way<P> way, P target, double speed, long now) {
        return send(item, count, way, target, speed, now, 0);
    }

    public Journey<K, P> send(K item, int count, Web.Way<P> way, P target, double speed, long now, int errand) {
        return set(nextId++, item, count, way, target, false, 0, speed, now, errand);
    }

    public Journey<K, P> fetch(K item, int count, Web.Way<P> way, P target, double speed, long now) {
        return fetch(item, count, way, target, speed, now, 0);
    }

    public Journey<K, P> fetch(K item, int count, Web.Way<P> way, P target, double speed, long now, int errand) {
        return set(nextId++, item, count, way, target, true, way.length(), speed, now, errand);
    }

    /** Puts back a journey that was under way, {@code at} so far from the root. */
    public Journey<K, P> resume(K item, int count, Web.Way<P> way, P target, boolean home, double at, double speed, long now) {
        return resume(item, count, way, target, home, at, speed, now, 0);
    }

    public Journey<K, P> resume(K item, int count, Web.Way<P> way, P target, boolean home, double at, double speed, long now, int errand) {
        return set(nextId++, item, count, way, target, home, Math.clamp(at, 0, way.length()), speed, now, errand);
    }

    /** Takes out the next journey that is over, or returns null. */
    @Nullable
    public Journey<K, P> arrived(long now) {
        return journeys.isEmpty() || journeys.firstKey().due > now ? null : journeys.pollFirstEntry().getValue();
    }

    /** Sends {@code count} of what {@link #arrived} gave back to the root. */
    public void turn(Journey<K, P> j, int count, long now) {
        set(j.id, j.item, count, j.way, j.target, true, j.at(now), j.speed, now, j.errand);
    }

    /** Turns round everything that has still to pass from {@code a} to {@code b}, in either order, on its way out. */
    public void cut(P a, P b, long now) {
        turnBack(j -> stillPasses(j, a, b, now), now);
    }

    /** Turns round all of an errand that is on its way out. */
    public void callBack(int errand, long now) {
        turnBack(j -> j.errand == errand, now);
    }

    private void turnBack(Predicate<Journey<K, P>> which, long now) {
        List<Journey<K, P>> turned = new ArrayList<>();
        journeys.values().removeIf(j -> {
            boolean hit = !j.home && which.test(j);
            if (hit) {
                turned.add(j);
            }
            return hit;
        });
        turned.forEach(j -> turn(j, j.count, now));
    }

    /** Brings everything slower than {@code speed} up to it from where it now is. */
    public void quicken(double speed, long now) {
        List<Journey<K, P>> slow = journeys.values().stream().filter(j -> j.speed < speed).toList();
        slow.forEach(j -> {
            journeys.remove(new Turn(j.due, j.id));
            set(j.id, j.item, j.count, j.way, j.target, j.home, j.at(now), speed, now, j.errand);
        });
    }

    private static <K, P> boolean stillPasses(Journey<K, P> j, P a, P b, long now) {
        List<P> path = j.way.path();
        for (int i = 1; i < path.size(); i++) {
            P from = path.get(i - 1);
            P to = path.get(i);
            if (from.equals(a) && to.equals(b) || from.equals(b) && to.equals(a)) {
                return j.way.marks().get(i) > j.at(now);
            }
        }
        return false;
    }

    /** Takes everything off its way. */
    public void gather(Consumer<Journey<K, P>> taker) {
        List<Journey<K, P>> all = List.copyOf(journeys.values());
        journeys.clear();
        news.clear();
        all.forEach(taker);
    }

    /** What has set out or turned round since the last call. */
    public List<Journey<K, P>> drainNews() {
        List<Journey<K, P>> drained = news;
        news = new ArrayList<>();
        return drained;
    }

    private Journey<K, P> set(int id, K item, int count, Web.Way<P> way, P target, boolean home, double from, double speed, long now,
            int errand) {
        double ahead = home ? from : way.length() - from;
        long due = now + Math.max(1, (long) Math.ceil(ahead / speed));
        Journey<K, P> journey = new Journey<>(id, item, count, way, target, home, from, speed, now, due, errand);
        journeys.put(new Turn(due, id), journey);
        news.add(journey);
        return journey;
    }
}
