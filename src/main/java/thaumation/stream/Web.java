package thaumation.stream;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.function.ToDoubleBiFunction;
import javax.annotation.Nullable;

/**
 * What is joined to what. One place is the root. A place is known while it is joined to another, even
 * when no way leads from it to the root. Ways run from the root, and never through an end.
 */
public final class Web<P> {
    /** {@code path} starts at the root. {@code marks} says how far along the way each of its places is. */
    public record Way<P>(List<P> path, List<Double> marks) {
        /** Measures a path that was found before. */
        public static <P> Way<P> along(List<P> path, ToDoubleBiFunction<P, P> distance) {
            List<Double> marks = new ArrayList<>(List.of(0.0));
            for (int i = 1; i < path.size(); i++) {
                marks.add(marks.getLast() + distance.applyAsDouble(path.get(i - 1), path.get(i)));
            }
            return new Way<>(List.copyOf(path), List.copyOf(marks));
        }

        public double length() {
            return marks.getLast();
        }

        public P end() {
            return path.getLast();
        }
    }

    private static final class Place<P> {
        final boolean end;
        /** To each neighbour, and whether the light can reach it. */
        final Map<P, Boolean> joined = new LinkedHashMap<>();
        boolean seen;
        @Nullable
        P from;
        double distance;

        Place(boolean end) {
            this.end = end;
        }
    }

    private record Step<P>(P at, double distance) {
    }

    private final P root;
    private final ToDoubleBiFunction<P, P> distance;
    private final Map<P, Place<P>> places = new LinkedHashMap<>();
    private final Map<P, Way<P>> ways = new HashMap<>();
    private boolean measured;
    private int revision;

    public Web(P root, ToDoubleBiFunction<P, P> distance) {
        this.root = root;
        this.distance = distance;
    }

    public P root() {
        return root;
    }

    /** Without the root. */
    public int size() {
        return places.size() - (places.containsKey(root) ? 1 : 0);
    }

    public Set<P> places() {
        return Collections.unmodifiableSet(places.keySet());
    }

    public boolean contains(P place) {
        return places.containsKey(place);
    }

    public boolean isEnd(P place) {
        Place<P> there = places.get(place);
        return there != null && there.end;
    }

    public Collection<P> neighbours(P place) {
        Place<P> there = places.get(place);
        return there == null ? List.of() : Collections.unmodifiableSet(there.joined.keySet());
    }

    public boolean joined(P a, P b) {
        Place<P> there = places.get(a);
        return there != null && there.joined.containsKey(b);
    }

    public boolean open(P a, P b) {
        Place<P> there = places.get(a);
        return there != null && there.joined.getOrDefault(b, false);
    }

    /** Changes whenever anything here does. */
    public int revision() {
        return revision;
    }

    public void join(P a, boolean aIsEnd, P b, boolean bIsEnd) {
        if (a.equals(b) || aIsEnd && bIsEnd) {
            throw new IllegalArgumentException("cannot join " + a + " and " + b);
        }
        places.computeIfAbsent(a, p -> new Place<>(aIsEnd)).joined.put(b, true);
        places.computeIfAbsent(b, p -> new Place<>(bIsEnd)).joined.put(a, true);
        changed();
    }

    /** Returns those that are joined to nothing now, and so are known no longer. */
    public List<P> part(P a, P b) {
        if (!joined(a, b)) {
            return List.of();
        }
        places.get(a).joined.remove(b);
        places.get(b).joined.remove(a);
        changed();
        return forget(List.of(a, b));
    }

    public List<P> remove(P place) {
        Place<P> gone = places.remove(place);
        if (gone == null) {
            return List.of();
        }
        gone.joined.keySet().forEach(other -> places.get(other).joined.remove(place));
        changed();
        List<P> forgotten = new ArrayList<>(List.of(place));
        forgotten.addAll(forget(gone.joined.keySet()));
        return forgotten;
    }

    private List<P> forget(Collection<P> some) {
        List<P> forgotten = new ArrayList<>();
        for (P place : some) {
            if (places.get(place).joined.isEmpty()) {
                places.remove(place);
                forgotten.add(place);
            }
        }
        return forgotten;
    }

    public void clear() {
        places.clear();
        changed();
    }

    /** A join that the light cannot cross is kept, but no way uses it. Returns whether this is news. */
    public boolean setOpen(P a, P b, boolean open) {
        if (!joined(a, b) || open(a, b) == open) {
            return false;
        }
        places.get(a).joined.put(b, open);
        places.get(b).joined.put(a, open);
        changed();
        return true;
    }

    /** Each join once. */
    public List<Map.Entry<P, P>> joins() {
        List<Map.Entry<P, P>> found = new ArrayList<>();
        Set<P> done = new HashSet<>();
        places.forEach((a, place) -> {
            done.add(a);
            place.joined.keySet().stream().filter(b -> !done.contains(b)).forEach(b -> found.add(Map.entry(a, b)));
        });
        return found;
    }

    /** The shortest way from the root, or null if there is none. */
    @Nullable
    public Way<P> way(P to) {
        if (!measured) {
            measure();
        }
        Place<P> there = places.get(to);
        return there == null || !there.seen ? null : ways.computeIfAbsent(to, this::trace);
    }

    private Way<P> trace(P to) {
        ArrayDeque<P> path = new ArrayDeque<>();
        for (P at = to; at != null; at = places.get(at).from) {
            path.addFirst(at);
        }
        return new Way<>(List.copyOf(path), path.stream().map(at -> places.get(at).distance).toList());
    }

    private void measure() {
        measured = true;
        for (Place<P> place : places.values()) {
            place.seen = false;
            place.from = null;
            place.distance = Double.POSITIVE_INFINITY;
        }
        if (!places.containsKey(root)) {
            return;
        }
        Queue<Step<P>> next = new PriorityQueue<>(Comparator.comparingDouble(Step::distance));
        places.get(root).distance = 0;
        next.add(new Step<>(root, 0));
        while (!next.isEmpty()) {
            P at = next.remove().at;
            Place<P> here = places.get(at);
            if (here.seen) {
                continue;
            }
            here.seen = true;
            if (here.end) {
                continue;
            }
            here.joined.forEach((to, open) -> {
                Place<P> there = places.get(to);
                double far = here.distance + distance.applyAsDouble(at, to);
                if (open && far < there.distance) {
                    there.distance = far;
                    there.from = at;
                    next.add(new Step<>(to, far));
                }
            });
        }
    }

    private void changed() {
        revision++;
        measured = false;
        ways.clear();
    }
}
