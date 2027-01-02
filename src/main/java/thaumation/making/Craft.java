package thaumation.making;

import java.util.List;
import java.util.Map;

/**
 * One way to make something, as its maker does it once.
 *
 * @param makes     how many of the result
 * @param leftovers what comes back besides the result, such as empty buckets
 * @param burden    how much its maker already has to do
 */
public record Craft<K, M>(M maker, List<Need<K>> needs, K result, int makes, Map<K, Integer> leftovers, int burden) {
    public Craft {
        if (makes < 1) {
            throw new IllegalArgumentException("makes " + makes + " of " + result);
        }
        needs = List.copyOf(needs);
        leftovers = Map.copyOf(leftovers);
    }

    public Craft<K, M> burdened(int burden) {
        return burden == this.burden ? this : new Craft<>(maker, needs, result, makes, leftovers, burden);
    }

    public Craft<K, M> by(M maker) {
        return new Craft<>(maker, needs, result, makes, leftovers, burden);
    }

    /**
     * So many, each of which may be any of the options.
     *
     * @param options the one to take first comes first
     */
    public record Need<K>(List<K> options, int count) {
        public Need {
            if (options.isEmpty() || count < 1) {
                throw new IllegalArgumentException("needs " + count + " of " + options);
            }
            options = List.copyOf(options);
        }
    }
}
