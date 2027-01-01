package thaumationdev;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumationdev.RecipeLoops.Step;

@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class UnmakingTests {
    private UnmakingTests() {
    }

    @GameTest(template = "empty")
    public static void nothingIsGainedByGoingRound(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager().getRecipes();
        List<Step> ours = RecipeLoops.steps(recipes, true, h.getLevel().registryAccess());
        List<Step> others = RecipeLoops.steps(recipes, false, h.getLevel().registryAccess());
        h.assertTrue(ours.size() > 40, "only " + ours.size() + " ways to unmake");
        h.assertTrue(others.size() > 1000, "only " + others.size() + " ways to make");
        List<List<Step>> gains = RecipeLoops.gains(ours, others);
        h.assertTrue(gains.isEmpty(), gains.size() + " ways to gain by going round, such as " + gains.stream().limit(3).toList());

        gains(h, ours, others, new Step(Items.COARSE_DIRT, Items.GRAVEL, 1, "trial"));
        gains(h, ours, others, new Step(Items.SANDSTONE, Items.SAND, 5, "trial"));
        gains(h, ours, others, new Step(Items.SANDSTONE_SLAB, Items.SAND, 3, "trial"));
        h.succeed();
    }

    private static void gains(GameTestHelper h, List<Step> ours, List<Step> others, Step trial) {
        List<Step> more = new ArrayList<>(ours);
        more.add(trial);
        h.assertFalse(RecipeLoops.gains(more, others).isEmpty(), "did not see the gain in " + trial);
    }

    @GameTest(template = "empty")
    public static void readsItsRecipes(GameTestHelper h) {
        for (Item[] pair : new Item[][] {{Items.COBBLESTONE, Items.GRAVEL}, {Items.GRAVEL, Items.SAND}}) {
            var found = h.getLevel().getRecipeManager().getRecipeFor(Thaumation.CRUSHING.get(), new SingleRecipeInput(new ItemStack(pair[0])), h.getLevel());
            h.assertTrue(found.isPresent(), "nothing crushes " + pair[0]);
            StorageTests.equal(h, pair[1], found.get().value().getResultItem(h.getLevel().registryAccess()).getItem());
        }
        StorageTests.equal(h, 16 + 8, h.getLevel().getRecipeManager().getAllRecipesFor(Thaumation.WASHING.get()).size());
        h.succeed();
    }
}
