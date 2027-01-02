package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;

/**
 * What is in a storm, sorted by item, and shared by every mind that asks. It is sorted again only when a kind comes or
 * goes, so that programs which count over and over cost next to nothing.
 */
final class Tally {
    /** Aspects of things not seen before can take long to work out. */
    private static final int STUDIED_PER_TICK = 64;
    private static final Map<Vault<ItemKey>, Tally> ALL = new WeakHashMap<>();

    private final Map<ItemKey, AspectList> aspects = new HashMap<>();
    private RecipeManager recipes;
    private int revision;
    private List<Vault.Entry<ItemKey>> entries;
    private Map<Item, List<Vault.Entry<ItemKey>>> byItem;
    private long tick;
    private int studied;

    private Tally() {
    }

    static Tally of(Vault<ItemKey> vault) {
        Tally tally = ALL.computeIfAbsent(vault, v -> new Tally());
        if (tally.entries == null || tally.revision != vault.kindsRevision()) {
            tally.sort(vault);
        }
        return tally;
    }

    static void forget() {
        ALL.clear();
    }

    private void sort(Vault<ItemKey> vault) {
        revision = vault.kindsRevision();
        entries = vault.entries();
        byItem = new HashMap<>();
        entries.forEach(entry -> byItem.computeIfAbsent(entry.key().item(), item -> new ArrayList<>(1)).add(entry));
        if (aspects.size() > 2 * entries.size()) {
            aspects.keySet().retainAll(entries.stream().map(Vault.Entry::key).collect(Collectors.toSet()));
        }
    }

    List<Vault.Entry<ItemKey>> entries() {
        return entries;
    }

    long count(Item item) {
        long sum = 0;
        for (Vault.Entry<ItemKey> entry : byItem.getOrDefault(item, List.of())) {
            sum += entry.count();
        }
        return sum;
    }

    /** The kind of that item of which there is most that nobody has been promised, or null. */
    ItemKey most(Vault<ItemKey> vault, Item item) {
        return byItem.getOrDefault(item, List.of()).stream().map(Vault.Entry::key).filter(key -> vault.free(key) > 0)
                .max(Comparator.comparingLong(vault::free)).orElse(null);
    }

    /** Null if no more can be worked out in this tick. */
    AspectList aspects(ServerLevel level, ItemKey key) {
        if (recipes != level.getRecipeManager()) {
            recipes = level.getRecipeManager();
            aspects.clear();
        }
        AspectList known = aspects.get(key);
        if (known == null) {
            long now = level.getServer().getTickCount();
            if (now != tick) {
                tick = now;
                studied = 0;
            }
            if (studied >= STUDIED_PER_TICK) {
                return null;
            }
            studied++;
            known = AspectIndexAccess.of(key.toStack(1));
            aspects.put(key, known);
        }
        return known;
    }
}
