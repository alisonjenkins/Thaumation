package thaumation.engine;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneRecipe;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import thaumation.Config;
import thaumation.making.Craft;
import thaumation.making.Craft.Need;
import thaumation.storage.ItemKey;

/** What an Engine could make as it is now set, for whoever wants to bring it the ingredients. */
public final class EngineCrafts {
    private static final int CRYSTAL_STACK = 64;
    /** What turns one item into another is the same at every Engine, and is found out once for each set of recipes. */
    private static final Map<EngineWork, List<Craft<ItemKey, BlockPos>>> TURNED = new HashMap<>();
    @Nullable
    private static RecipeManager turnedBy;

    private EngineCrafts() {
    }

    /** Equal as long as {@link #of} would give the same answer. */
    public static Object setting(ServerLevel level, EssentiaEngineBlockEntity engine) {
        EngineWork work = engine.engineWork();
        if (work != EngineWork.FABRICO) {
            return List.of(work, String.valueOf(engine.cut()), level.getRecipeManager());
        }
        RecipeHolder<?> shown = engine.shownRecipe(level);
        return List.of(work, shown == null ? "" : shown.id(), ItemStack.hashStackList(engine.shownItems()), shown != null && engine.mayMake(level), level.getRecipeManager());
    }

    public static List<Craft<ItemKey, BlockPos>> of(ServerLevel level, EssentiaEngineBlockEntity engine, BlockPos maker) {
        EngineWork work = engine.engineWork();
        List<Craft<ItemKey, BlockPos>> found = switch (work) {
            case FABRICO -> shown(level, engine);
            case PERDITIO, AQUA -> turned(level, work);
            case INSTRUMENTUM -> {
                var recipe = EngineWork.cut(level, engine.cut());
                Craft<ItemKey, BlockPos> cut = recipe == null ? null : turning(level, work, recipe, new HashSet<>());
                yield cut == null ? List.of() : List.of(cut);
            }
            case NONE -> List.of();
        };
        return found.stream().map(craft -> new Craft<>(maker, craft.needs(), craft.result(), craft.makes(), craft.leftovers(), 0)).toList();
    }

    /** How many runs may lie in the Engine at once without one ingredient keeping out another. */
    public static int mostInside(EssentiaEngineBlockEntity engine, Craft<ItemKey, BlockPos> craft) {
        int most = Config.MAKING_AHEAD.get();
        if (engine.engineWork() == EngineWork.FABRICO) {
            for (Need<ItemKey> need : craft.needs()) {
                for (ItemKey key : need.options()) {
                    int crystals = engine.crystalCost(key.toStack(1));
                    most = Math.min(most, crystals > 0 ? CRYSTAL_STACK / crystals : key.maxStackSize());
                }
            }
        }
        return Math.max(1, most);
    }

    // ---- by a pattern ----

    private static List<Craft<ItemKey, BlockPos>> shown(ServerLevel level, EssentiaEngineBlockEntity engine) {
        RecipeHolder<?> recipe = engine.shownRecipe(level);
        if (recipe == null || !engine.mayMake(level)) {
            return List.of();
        }
        List<ItemStack> pattern = engine.shownItems();
        ItemStack result = engine.result();
        List<ItemStack> leftovers = engine.leftoversOf(pattern);
        Map<List<ItemKey>, Integer> needs = new LinkedHashMap<>();
        for (int cell = 0; cell < pattern.size(); cell++) {
            ItemStack shown = pattern.get(cell);
            if (shown.isEmpty()) {
                continue;
            }
            Set<ItemKey> options = new LinkedHashSet<>();
            options.add(ItemKey.of(shown));
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                // Only the ingredient that this cell stands for can offer others in its place.
                if (!ingredient.test(shown)) {
                    continue;
                }
                for (ItemStack other : ingredient.getItems()) {
                    ItemKey key = ItemKey.of(other);
                    if (!options.contains(key) && engine.makesTheSame(level, cell, other, result, leftovers)) {
                        options.add(key);
                    }
                }
            }
            needs.merge(List.copyOf(options), 1, Integer::sum);
        }
        if (recipe.value() instanceof IArcaneRecipe arcane) {
            for (AspectInstance cost : arcane.crystalCost().entries()) {
                needs.merge(List.of(ItemKey.of(EssentiaEngineBlockEntity.crystal(cost.aspect()))), cost.amount(), Integer::sum);
            }
        }
        return List.of(craft(needs, result, leftovers));
    }

    private static Craft<ItemKey, BlockPos> craft(Map<List<ItemKey>, Integer> needs, ItemStack result, List<ItemStack> leftovers) {
        List<Need<ItemKey>> all = new ArrayList<>();
        needs.forEach((options, count) -> all.add(new Need<>(options, count)));
        Map<ItemKey, Integer> left = new HashMap<>();
        leftovers.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> left.merge(ItemKey.of(stack), stack.getCount(), Integer::sum));
        return new Craft<>(BlockPos.ZERO, all, ItemKey.of(result), result.getCount(), left, 0);
    }

    // ---- one item into another ----

    private static List<Craft<ItemKey, BlockPos>> turned(ServerLevel level, EngineWork work) {
        if (turnedBy != level.getRecipeManager()) {
            TURNED.clear();
            turnedBy = level.getRecipeManager();
        }
        return TURNED.computeIfAbsent(work, w -> {
            // In this order the game looks for a recipe, and the first that fits an item is the one it uses.
            Set<ItemKey> taken = new HashSet<>();
            return work.recipes(level).stream().map(recipe -> turning(level, work, recipe, taken)).filter(Objects::nonNull).toList();
        });
    }

    /** Null if it makes nothing, or nothing that another recipe has not {@code taken} before it. */
    @Nullable
    private static Craft<ItemKey, BlockPos> turning(ServerLevel level, EngineWork work, RecipeHolder<? extends Recipe<SingleRecipeInput>> recipe,
            Set<ItemKey> taken) {
        List<ItemKey> options = new ArrayList<>();
        ItemStack result = ItemStack.EMPTY;
        List<ItemStack> leftovers = List.of();
        for (Ingredient ingredient : recipe.value().getIngredients()) {
            for (ItemStack stack : ingredient.getItems()) {
                SingleRecipeInput one = new SingleRecipeInput(stack);
                if (stack.isEmpty() || !recipe.value().matches(one, level) || !taken.add(ItemKey.of(stack))) {
                    continue;
                }
                ItemStack makes = recipe.value().assemble(one, level.registryAccess());
                if (makes.isEmpty()) {
                    continue;
                }
                List<ItemStack> leaves = recipe.value().getRemainingItems(one);
                if (options.isEmpty()) {
                    result = makes;
                    leftovers = leaves;
                }
                if (ItemStack.matches(result, makes) && ItemStack.listMatches(leftovers, leaves) && !options.contains(ItemKey.of(stack))) {
                    options.add(ItemKey.of(stack));
                }
            }
        }
        return options.isEmpty() ? null : craft(Map.of(options, 1), result, leftovers);
    }
}
