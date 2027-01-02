package thaumation.making;

import java.util.List;
import java.util.Map;

/**
 * How to make something out of what there is.
 *
 * @param steps   in an order in which each finds what it needs
 * @param used    what it takes of what there is
 * @param missing what there is not enough of, and nobody can make
 */
public record Plan<K, M>(K wanted, long amount, Outcome outcome, List<Step<K, M>> steps, Map<K, Long> used, Map<K, Long> missing) {
    public enum Outcome {
        READY, MISSING,
        /** Nobody makes it. */
        NO_WAY,
        /** More steps than are allowed, or too many ways to try. */
        TOO_LARGE
    }

    /** @param inputs for each need of the craft, what to take for all runs together */
    public record Step<K, M>(Craft<K, M> craft, long runs, List<Map<K, Long>> inputs) {
    }
}
