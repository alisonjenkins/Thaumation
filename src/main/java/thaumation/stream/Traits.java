package thaumation.stream;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import thaumation.storage.ItemKey;
import thaumation.zephyr.Drift;

/** What streams have to know of each kind of thing again and again. */
final class Traits {
    /** An idle stream's. */
    static final int PALE = 0x8FF0DA;

    record Trait(AspectList aspects, int colour, boolean smelts, ItemKey look) {
    }

    private final Map<ItemKey, Trait> known = new HashMap<>();

    Trait of(ItemKey key, Level level) {
        return known.computeIfAbsent(key, k -> {
            ItemStack one = k.toStack(1);
            AspectList aspects = AspectIndexAccess.of(one);
            int colour = aspects.isEmpty() ? PALE : aspects.sortedByAmount().getFirst().aspect().value().color() & 0xFFFFFF;
            boolean smelts = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(one), level).isPresent();
            return new Trait(aspects, colour, smelts, Drift.look(one));
        });
    }

    /** Recipes and aspects can be loaded anew. */
    void forget() {
        known.clear();
    }
}
