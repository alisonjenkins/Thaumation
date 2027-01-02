package thaumation.calling;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;

/** When a storm pulls at a Mooring, what it wants there, and how often nobody came. Knows nothing of the world. */
public final class Pulls<M, W> {
    /** Ticks before the first pull. */
    private static final int LULL = 80;
    /** A touch that was in time for the player can be a little late for the server. */
    static final int GRACE = 8;

    /** {@code length} is how long it all takes, and it is longer if the pulls would otherwise crowd each other. */
    public record Rules(int count, int window, int length, int forgiven) {
    }

    /** {@code until} is the age at which the Mooring slips. */
    public record Pull<M, W>(M mooring, W want, int until) {
    }

    public record Step<M, W>(List<Pull<M, W>> slipped, @Nullable Pull<M, W> begun) {
    }

    private final Rules rules;
    private final List<W> plan;
    private final Random random;
    private final int[] starts;
    private final List<Pull<M, W>> open = new ArrayList<>();
    private int age;
    private int begun;
    private int slips;

    public Pulls(Rules rules, List<W> plan, Random random) {
        this.rules = rules;
        this.plan = List.copyOf(plan);
        this.random = random;
        starts = starts(rules, plan.size());
    }

    /** One want for each pull, as evenly as the {@code supply} allows. Shorter than {@code count} if it does not reach. */
    public static <W> List<W> plan(Map<W, Integer> supply, int count, Random random) {
        Map<W, Integer> left = new LinkedHashMap<>(supply);
        List<W> plan = new ArrayList<>();
        while (plan.size() < count) {
            left.values().removeIf(n -> n <= 0);
            if (left.isEmpty()) {
                break;
            }
            List<W> round = new ArrayList<>(left.keySet());
            Collections.shuffle(round, random);
            for (W want : round.subList(0, Math.min(round.size(), count - plan.size()))) {
                plan.add(want);
                left.merge(want, -1, Integer::sum);
            }
        }
        return plan;
    }

    /** They come faster and faster, but never three at once. */
    static int[] starts(Rules rules, int count) {
        int[] starts = new int[count];
        double usual = count < 2 ? 0 : (double) (rules.length - LULL - rules.window) / (count - 1);
        int least = (rules.window + GRACE + 1) / 2;
        for (int i = 0; i < count; i++) {
            double hurry = count < 3 ? 1 : 1.4 - 0.8 * (i - 1) / (count - 2);
            starts[i] = i == 0 ? LULL : starts[i - 1] + Math.max(least, (int) Math.round(usual * hurry));
        }
        return starts;
    }

    /** Lets a tick pass. A Mooring is never pulled at twice at once, so with too few {@code moorings} a pull waits. */
    public Step<M, W> tick(List<M> moorings) {
        age++;
        List<Pull<M, W>> slipped = open.stream().filter(p -> age >= p.until + GRACE).toList();
        open.removeAll(slipped);
        slips += slipped.size();
        Pull<M, W> next = null;
        if (begun < starts.length && age >= starts[begun]) {
            List<M> free = new ArrayList<>(moorings);
            free.removeIf(m -> at(m) != null);
            if (!free.isEmpty()) {
                next = new Pull<>(free.get(random.nextInt(free.size())), plan.get(begun++), age + rules.window);
                open.add(next);
            }
        }
        return new Step<>(slipped, next);
    }

    @Nullable
    public Pull<M, W> at(M mooring) {
        for (Pull<M, W> pull : open) {
            if (pull.mooring.equals(mooring)) {
                return pull;
            }
        }
        return null;
    }

    public void answer(Pull<M, W> pull) {
        open.remove(pull);
    }

    /** How many times each thing may still be wanted. */
    public Map<W, Integer> needs() {
        Map<W, Integer> needs = new LinkedHashMap<>();
        open.forEach(p -> needs.merge(p.want, 1, Integer::sum));
        plan.subList(begun, plan.size()).forEach(w -> needs.merge(w, 1, Integer::sum));
        return needs;
    }

    public List<Pull<M, W>> open() {
        return Collections.unmodifiableList(open);
    }

    public int age() {
        return age;
    }

    public int slips() {
        return slips;
    }

    /** From 0 to 1. */
    public float progress() {
        return plan.isEmpty() ? 1 : (float) (begun - open.size()) / plan.size();
    }

    public boolean lost() {
        return slips > rules.forgiven;
    }

    public boolean won() {
        return !lost() && begun == plan.size() && open.isEmpty();
    }
}
