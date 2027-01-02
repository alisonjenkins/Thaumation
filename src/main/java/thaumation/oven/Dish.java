package thaumation.oven;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import thaumation.Thaumation;
import thaumation.engine.EngineCrafts;
import thaumation.making.Craft;
import thaumation.storage.ItemKey;

/**
 * One way to bake a dish.
 *
 * @param places what belongs in each of the nine, empty where nothing does
 */
record Dish(RecipeHolder<CraftingRecipe> recipe, List<Ingredient> places) {
    static final int SIDE = 3;
    static final int PLACES = SIDE * SIDE;
    private static final TagKey<Item> KNOWN = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "oven_dishes"));
    private static final Comparator<Dish> RICHEST_FIRST = Comparator.comparingLong(Dish::different).reversed().thenComparing(dish -> dish.recipe.id());

    static boolean known(ItemStack stack) {
        return stack.is(KNOWN);
    }

    /** Every way to bake this. If it can be had just as it is, ways that give something a little different are left out. */
    static List<Dish> waysTo(Level level, ItemStack dish) {
        List<Dish> ways = new ArrayList<>();
        List<Dish> exact = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack result = recipe.value().getResultItem(level.registryAccess());
            Dish way = result.is(dish.getItem()) ? of(recipe) : null;
            if (way != null) {
                (ItemStack.isSameItemSameComponents(result, dish) ? exact : ways).add(way);
            }
        }
        List<Dish> found = exact.isEmpty() ? ways : exact;
        found.sort(RICHEST_FIRST);
        return List.copyOf(found);
    }

    @Nullable
    private static Dish of(RecipeHolder<CraftingRecipe> recipe) {
        List<Ingredient> needs = recipe.value().getIngredients();
        if (recipe.value().isSpecial() || !recipe.value().canCraftInDimensions(SIDE, SIDE) || needs.stream().allMatch(Ingredient::isEmpty)) {
            return null;
        }
        int width = recipe.value() instanceof ShapedRecipe shaped ? shaped.getWidth() : SIDE;
        List<Ingredient> places = new ArrayList<>(Collections.nCopies(PLACES, Ingredient.EMPTY));
        for (int i = 0; i < needs.size(); i++) {
            places.set(i / width * SIDE + i % width, needs.get(i));
        }
        return new Dish(recipe, List.copyOf(places));
    }

    private long different() {
        return places.stream().filter(place -> !place.isEmpty()).distinct().count();
    }

    boolean belongs(int place, ItemStack stack) {
        Ingredient wanted = places.get(place);
        return !wanted.isEmpty() && wanted.test(stack);
    }

    /** What these become, or nothing if they are not what this needs. */
    ItemStack bake(Level level, List<ItemStack> laid) {
        CraftingInput input = input(laid);
        return recipe.value().matches(input, level) ? recipe.value().assemble(input, level.registryAccess()) : ItemStack.EMPTY;
    }

    List<ItemStack> leftovers(List<ItemStack> laid) {
        return recipe.value().getRemainingItems(input(laid)).stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
    }

    /** One batch, for whoever brings the ingredients. Null if nothing comes of what the recipe itself names. */
    @Nullable
    Craft<ItemKey, BlockPos> craft(Level level) {
        List<ItemStack> laid = new ArrayList<>(places.stream().map(Dish::first).toList());
        ItemStack result = bake(level, laid);
        if (result.isEmpty()) {
            return null;
        }
        List<ItemStack> leftovers = leftovers(laid);
        Map<List<ItemKey>, Integer> needs = new LinkedHashMap<>();
        for (int place = 0; place < PLACES; place++) {
            ItemStack shown = laid.get(place);
            if (shown.isEmpty()) {
                continue;
            }
            Set<ItemKey> options = new LinkedHashSet<>();
            for (ItemStack other : places.get(place).getItems()) {
                laid.set(place, other);
                if (ItemStack.matches(result, bake(level, laid)) && ItemStack.listMatches(leftovers, leftovers(laid))) {
                    options.add(ItemKey.of(other));
                }
            }
            laid.set(place, shown);
            needs.merge(List.copyOf(options), 1, Integer::sum);
        }
        return EngineCrafts.craft(needs, result, leftovers);
    }

    private static ItemStack first(Ingredient ingredient) {
        return ingredient.isEmpty() || ingredient.getItems().length == 0 ? ItemStack.EMPTY : ingredient.getItems()[0];
    }

    private static CraftingInput input(List<ItemStack> laid) {
        return CraftingInput.of(SIDE, SIDE, laid.stream().map(stack -> stack.copyWithCount(Math.min(1, stack.getCount()))).toList());
    }
}
