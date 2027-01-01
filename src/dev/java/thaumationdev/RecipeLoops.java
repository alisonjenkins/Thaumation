package thaumationdev;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import thaumation.recipe.UnmakingRecipe;

/**
 * Looks for ways to gain an item by going round: unmaking it, and making it again from what came of it. Every other
 * ingredient counts as free, so that turning one cheap thing into another shows up too.
 */
public final class RecipeLoops {
    private static final int MOST_STEPS = 12;
    private static final double ROUNDING = 1e-6;

    /** One item of the first kind, with others, gives this many of the second. */
    public record Step(Item from, Item to, double gain, String by) {
        @Override
        public String toString() {
            return from + " to " + Math.round(gain * 100) / 100.0 + " " + to + " by " + by;
        }
    }

    private RecipeLoops() {
    }

    public static List<Step> steps(Collection<RecipeHolder<?>> recipes, boolean unmaking, HolderLookup.Provider registries) {
        List<Step> steps = new ArrayList<>();
        for (RecipeHolder<?> recipe : recipes) {
            if (recipe.value() instanceof UnmakingRecipe != unmaking) {
                continue;
            }
            ItemStack result = recipe.value().getResultItem(registries);
            if (result == null || result.isEmpty()) {
                continue;
            }
            Map<Item, Integer> needed = new HashMap<>();
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                List.of(ingredient.getItems()).stream().map(ItemStack::getItem).distinct().forEach(item -> needed.merge(item, 1, Integer::sum));
            }
            needed.forEach((item, count) -> {
                if (item != result.getItem()) {
                    steps.add(new Step(item, result.getItem(), (double) result.getCount() / count, recipe.id().toString()));
                }
            });
        }
        return steps;
    }

    /** One line for each recipe: its name, whether it is ours, what it gives, and for each ingredient all that will do. */
    public static void write(ServerLevel level, Path file) throws IOException {
        List<String> lines = new ArrayList<>();
        for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
            ItemStack result = recipe.value().getResultItem(level.registryAccess());
            if (result == null || result.isEmpty()) {
                continue;
            }
            JsonArray takes = new JsonArray();
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                JsonObject any = new JsonObject();
                for (ItemStack stack : ingredient.getItems()) {
                    any.addProperty(name(stack), name(stack.getCraftingRemainingItem()));
                }
                if (!any.isEmpty()) {
                    takes.add(any);
                }
            }
            JsonObject line = new JsonObject();
            line.addProperty("by", recipe.id().toString());
            line.addProperty("ours", recipe.value() instanceof UnmakingRecipe);
            line.addProperty("gives", name(result));
            line.addProperty("count", result.getCount());
            line.add("takes", takes);
            lines.add(line.toString());
        }
        Files.write(file, lines);
    }

    private static String name(ItemStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** The ways round that begin with one of these first steps and end with more than was put in. */
    public static List<List<Step>> gains(List<Step> first, List<Step> others) {
        Map<Item, List<Step>> from = new HashMap<>();
        for (List<Step> all : List.of(first, others)) {
            all.forEach(step -> from.computeIfAbsent(step.from, item -> new ArrayList<>()).add(step));
        }
        List<List<Step>> found = new ArrayList<>();
        for (Step start : first) {
            List<Step> way = wayBack(start, from);
            if (way != null) {
                found.add(way);
            }
        }
        return found;
    }

    private static List<Step> wayBack(Step start, Map<Item, List<Step>> from) {
        Map<Item, Double> best = new HashMap<>(Map.of(start.to, start.gain));
        Map<Item, List<Step>> ways = new HashMap<>(Map.of(start.to, List.of(start)));
        Deque<Item> next = new ArrayDeque<>(List.of(start.to));
        while (!next.isEmpty()) {
            Item at = next.poll();
            List<Step> way = ways.get(at);
            for (Step step : way.size() < MOST_STEPS ? from.getOrDefault(at, List.of()) : List.<Step>of()) {
                double gain = best.get(at) * step.gain;
                if (way.stream().anyMatch(before -> before.to == step.to) || gain <= best.getOrDefault(step.to, 0.0) + ROUNDING) {
                    continue;
                }
                List<Step> longer = new ArrayList<>(way);
                longer.add(step);
                if (step.to == start.from) {
                    if (gain > 1 + ROUNDING) {
                        return longer;
                    }
                    continue;
                }
                best.put(step.to, gain);
                ways.put(step.to, longer);
                next.add(step.to);
            }
        }
        return null;
    }
}
