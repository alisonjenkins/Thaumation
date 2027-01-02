package thaumation.stream;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import thaumation.menu.SearchActionPayload;
import thaumation.storage.ItemKey;

/** What Spouts offer: it lies where it lay, and the storm only knows of it. Not saved, as the Spouts look again. */
public final class Offers {
    private record Offer(BlockPos target, Map<ItemKey, Integer> items) {
    }

    private final Map<BlockPos, Offer> bySpout = new LinkedHashMap<>();
    /** Below zero, as those from zero up are the storm's own. Never used again for another kind. */
    private final Map<Integer, ItemKey> byId = new LinkedHashMap<>();
    private final Map<ItemKey, Integer> ids = new HashMap<>();
    private final Map<ItemKey, Long> amounts = new HashMap<>();
    private int nextId = SearchActionPayload.NO_KIND - 1;
    private int revision;

    void show(BlockPos spout, BlockPos target, Map<ItemKey, Integer> items) {
        Offer now = new Offer(target, items);
        if (items.isEmpty()) {
            drop(spout);
        } else if (!now.equals(bySpout.put(spout.immutable(), now))) {
            count();
        }
    }

    void drop(BlockPos spout) {
        if (bySpout.remove(spout) != null) {
            count();
        }
    }

    void clear() {
        bySpout.clear();
        count();
    }

    private void count() {
        revision++;
        amounts.clear();
        Map<BlockPos, Set<ItemKey>> seen = new HashMap<>();
        for (Offer offer : bySpout.values()) {
            // Two Spouts at one chest show the same things.
            Set<ItemKey> there = seen.computeIfAbsent(offer.target, t -> new HashSet<>());
            offer.items.forEach((key, count) -> {
                if (there.add(key)) {
                    amounts.merge(key, (long) count, Long::sum);
                }
            });
        }
        byId.values().removeIf(key -> !amounts.containsKey(key));
        ids.keySet().retainAll(amounts.keySet());
        for (ItemKey key : amounts.keySet()) {
            if (!ids.containsKey(key)) {
                ids.put(key, nextId);
                byId.put(nextId--, key);
            }
        }
    }

    /** Changes whenever anything offered does. */
    public int revision() {
        return revision;
    }

    public Map<Integer, Long> amounts() {
        Map<Integer, Long> all = new LinkedHashMap<>();
        byId.forEach((id, key) -> all.put(id, amounts.get(key)));
        return all;
    }

    @Nullable
    public ItemKey key(int id) {
        return byId.get(id);
    }

    List<BlockPos> spouts() {
        return List.copyOf(bySpout.keySet());
    }

    List<BlockPos> spoutsWith(ItemKey key) {
        List<BlockPos> found = new ArrayList<>();
        bySpout.forEach((spout, offer) -> {
            if (offer.items.containsKey(key)) {
                found.add(spout);
            }
        });
        return found;
    }
}
