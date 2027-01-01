package thaumation.menu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import thaumation.storage.ItemKey;

/** What to lay in each place of the grid for one recipe, or what there is too little of. */
public record Layout(List<ItemStack> places, List<Ingredient> missing) {
    private static final int SIZE = Workbench.WIDTH * Workbench.WIDTH;
    static final Layout UNKNOWN = new Layout(List.of(), List.of());
    private static final int NONE = -1;

    /** False for a recipe that does not say what goes where. */
    public boolean known() {
        return !places.isEmpty() || !missing.isEmpty();
    }

    public boolean complete() {
        return !places.isEmpty();
    }

    static Layout of(CraftingRecipe recipe, Map<ItemKey, Long> have, Level level) {
        List<Ingredient> needed = spread(recipe);
        if (needed.stream().allMatch(Ingredient::isEmpty)) {
            return UNKNOWN;
        }
        Choice choice = new Choice(needed, have);
        List<Ingredient> missing = choice.missing();
        if (!missing.isEmpty()) {
            return new Layout(List.of(), missing);
        }
        List<ItemStack> places = choice.places();
        return recipe.matches(CraftingInput.of(Workbench.WIDTH, Workbench.WIDTH, places), level) ? new Layout(places, List.of()) : UNKNOWN;
    }

    private static List<Ingredient> spread(CraftingRecipe recipe) {
        List<Ingredient> ingredients = recipe.getIngredients();
        List<Ingredient> spread = new ArrayList<>(Collections.nCopies(SIZE, Ingredient.EMPTY));
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : Workbench.WIDTH;
        if (recipe.canCraftInDimensions(Workbench.WIDTH, Workbench.WIDTH) && ingredients.size() <= SIZE) {
            for (int i = 0; i < ingredients.size(); i++) {
                spread.set(i / width * Workbench.WIDTH + i % width, ingredients.get(i));
            }
        }
        return spread;
    }

    /**
     * Gives each place a kind. When the last of a kind is already given away, the place that has it
     * moves to another kind if it can, so a complete layout is found whenever there is one.
     */
    private static final class Choice {
        private final List<Ingredient> needed;
        private final List<ItemStack> kinds = new ArrayList<>();
        private final long[] left;
        private final int[] chosen = new int[SIZE];
        private final List<List<Integer>> fitting = new ArrayList<>();

        /** Plain items come first, then the most plentiful, so nothing named or enchanted goes without need. */
        Choice(List<Ingredient> needed, Map<ItemKey, Long> have) {
            this.needed = needed;
            List<Map.Entry<ItemStack, Long>> sorted = new ArrayList<>();
            have.forEach((key, amount) -> sorted.add(Map.entry(key.toStack(1), amount)));
            sorted.sort(Comparator.<Map.Entry<ItemStack, Long>, Boolean>comparing(e -> !e.getKey().isComponentsPatchEmpty())
                    .thenComparing(Map.Entry::getValue, Comparator.reverseOrder()));
            left = sorted.stream().mapToLong(Map.Entry::getValue).toArray();
            sorted.forEach(e -> kinds.add(e.getKey()));
            Arrays.fill(chosen, NONE);
            for (Ingredient ingredient : needed) {
                List<Integer> fits = new ArrayList<>();
                for (int kind = 0; !ingredient.isEmpty() && kind < kinds.size(); kind++) {
                    if (ingredient.test(kinds.get(kind))) {
                        fits.add(kind);
                    }
                }
                fitting.add(fits);
            }
        }

        List<Ingredient> missing() {
            List<Ingredient> missing = new ArrayList<>();
            for (int place = 0; place < SIZE; place++) {
                if (!needed.get(place).isEmpty() && !choose(place, new BitSet())) {
                    missing.add(needed.get(place));
                }
            }
            return missing;
        }

        private boolean choose(int place, BitSet tried) {
            for (int kind : fitting.get(place)) {
                if (tried.get(kind)) {
                    continue;
                }
                tried.set(kind);
                if (left[kind] > 0) {
                    left[kind]--;
                    chosen[place] = kind;
                    return true;
                }
                for (int other = 0; other < SIZE; other++) {
                    if (chosen[other] == kind && choose(other, tried)) {
                        chosen[place] = kind;
                        return true;
                    }
                }
            }
            return false;
        }

        List<ItemStack> places() {
            return Arrays.stream(chosen).mapToObj(kind -> kind == NONE ? ItemStack.EMPTY : kinds.get(kind).copy()).toList();
        }
    }
}
