package thaumationdev;

import static thaumationdev.StorageTests.equal;
import static thaumationdev.StorageTests.player;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneCraftingTransaction;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneWorkbenchContext;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipeMatcher;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNoteData;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;

/** The research and recipe data, read by Thaumaturge itself. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class ResearchTests {
    private static final ResourceLocation UNLOCK = id("unlock_thaumation");
    private static final ResourceLocation BASE = id("base_thaumation");
    private static final ResourceLocation HEART = id("eddy_heart");
    private static final ResourceLocation MOORING = id("brass_mooring");
    private static final ResourceLocation ENGINE = id("essentia_engine");
    private static final ResourceLocation RUNED = id("runed_moorings");
    private static final ResourceLocation SIGILS = id("greater_sigils");

    private ResearchTests() {
    }

    @GameTest(template = "empty")
    public static void everyEntryNamesRecipesThatExist(GameTestHelper h) {
        var entries = h.getLevel().registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY);
        for (ResourceLocation id : List.of(UNLOCK, BASE, HEART, MOORING, ENGINE, RUNED, SIGILS)) {
            IResearchEntry entry = entries.get(id);
            h.assertTrue(entry != null, id + " did not load");
            for (var stage : entry.stages()) {
                for (ResourceLocation recipe : stage.recipes()) {
                    h.assertTrue(h.getLevel().getRecipeManager().byKey(recipe).isPresent(), id + " shows missing " + recipe);
                }
            }
        }
        h.succeed();
    }

    /** As an ordinary player would: earn what each stage asks for, and get no further without it. */
    @GameTest(template = "empty")
    public static void canBeEarnedStepByStep(GameTestHelper h) {
        ServerPlayer player = player(h, GameType.SURVIVAL);
        learned(player, "unlock_artifice", "warded_jars", "infusion", "hungry_chest");

        h.assertTrue(!ResearchManager.unlock(player, HEART), "the Heart opened before its category");
        h.assertTrue(ResearchManager.unlock(player, UNLOCK), "could not start " + UNLOCK);
        stuck(h, player, UNLOCK);
        for (var aspect : List.of(TTAspects.MOTUS, TTAspects.VACUOS, TTAspects.MACHINA)) {
            discover(h, player, aspect);
        }
        advance(h, player, UNLOCK);
        done(h, player, UNLOCK);
        done(h, player, BASE);

        h.assertTrue(ResearchManager.unlock(player, HEART), "could not start " + HEART);
        h.assertTrue(!ResearchManager.unlock(player, MOORING), "the Mooring opened before the Heart");
        discover(h, player, TTAspects.DESIDERIUM);
        stuck(h, player, HEART);
        player.getInventory().add(new ItemStack(TTBlocks.HUNGRY_CHEST.get()));
        stuck(h, player, HEART);
        player.getInventory().add(phial(h, TTAspects.MOTUS));
        stuck(h, player, HEART);
        equal(h, id("infusion/eddy_heart"), infuse(h, player).holder().id());
        h.assertTrue(infuse(h, player).locked(), "the altar makes a Heart before its research");
        PlayerResearchAccess.of(player).learn(ResearchNoteData.learnKey(HEART, 0));
        advance(h, player, HEART);
        equal(h, 1, PlayerResearchAccess.of(player).stageOf(HEART));
        h.assertTrue(player.getInventory().isEmpty(), "the chest and the phial were not used up");
        h.assertTrue(!infuse(h, player).locked(), "no Heart at stage 1");

        stuck(h, player, HEART);
        player.getInventory().add(new ItemStack(Thaumation.EDDY_HEART_ITEM.get()));
        advance(h, player, HEART);
        done(h, player, HEART);

        h.assertTrue(ResearchManager.unlock(player, MOORING), "could not start " + MOORING);
        for (var aspect : List.of(TTAspects.ORDO, TTAspects.METALLUM, TTAspects.VINCULUM)) {
            discover(h, player, aspect);
        }
        stuck(h, player, MOORING);
        player.getInventory().add(phial(h, TTAspects.ORDO));
        stuck(h, player, MOORING);
        player.getInventory().add(phial(h, TTAspects.VACUOS));
        equal(h, ArcaneCraftingTransaction.Failure.RESEARCH_LOCKED, craft(player).failure());
        advance(h, player, MOORING);
        done(h, player, MOORING);
        h.assertTrue(craft(player).output().is(Thaumation.BRASS_MOORING_ITEM.get()), "no Mooring after its research");
        h.succeed();
    }

    /** What a player who has a Gyre can learn and make, from things that exist. */
    @GameTest(template = "empty")
    public static void aGyreLeadsToRunesAndGreaterSigils(GameTestHelper h) {
        ServerPlayer player = player(h, GameType.SURVIVAL);
        for (ResourceLocation entry : List.of(RUNED, SIGILS)) {
            h.assertTrue(!ResearchManager.unlock(player, entry), entry + " opened before the Gyre");
        }
        for (String parent : List.of("unlock_thaumation", "base_thaumation", "eddy_heart", "brass_mooring", "essentia_engine", "streams", "spouts", "the_calling", "gyre")) {
            PlayerResearchAccess.of(player).learn(id(parent));
            ResearchManager.complete(player, id(parent));
        }
        for (var aspect : List.of(TTAspects.ORDO, TTAspects.PRAECANTATIO, TTAspects.VINCULUM, TTAspects.COGNITIO, TTAspects.FABRICO, TTAspects.PERMUTATIO)) {
            discover(h, player, aspect);
        }
        for (var entry : Map.of(RUNED, new ItemStack(TTItems.INGOT_THAUMIUM.get()), SIGILS, phial(h, TTAspects.COGNITIO)).entrySet()) {
            h.assertTrue(ResearchManager.unlock(player, entry.getKey()), "could not start " + entry.getKey());
            for (int theory = 0; theory < 2; theory++) {
                PlayerResearchAccess.of(player).learn(ResearchNoteData.learnKey(entry.getKey(), theory));
            }
            stuck(h, player, entry.getKey());
            player.getInventory().add(entry.getValue());
            advance(h, player, entry.getKey());
            done(h, player, entry.getKey());
        }
        ItemStack thaumium = tagged("c:plates/thaumium"), quicksilver = tagged("c:gems/quicksilver"), salis = new ItemStack(TTItems.SALIS_MUNDUS.get());
        var runed = InfusionRecipeMatcher.find(h.getLevel(), player, new InfusionInput(new ItemStack(Thaumation.BRASS_MOORING_ITEM.get()),
                List.of(thaumium, salis, quicksilver, salis, thaumium, salis, quicksilver, salis)));
        equal(h, id("infusion/runed_mooring"), runed.holder().id());
        h.assertTrue(!runed.locked(), "no runes after their research");
        for (var sigil : Map.of(Items.ITEM_FRAME, Thaumation.SIGIL_OFFER.get(), TTItems.MECHANISM_SIMPLE.get(), Thaumation.SIGIL_MAKE.get()).entrySet()) {
            List<ItemStack> grid = List.of(tagged("c:nuggets/thaumium"), new ItemStack(sigil.getKey()), tagged("c:plates/brass"));
            h.assertTrue(ArcaneCraftingTransaction.inspect(ArcaneWorkbenchContext.virtual(player, UUID.randomUUID(), null), player,
                    ArcaneCraftingInput.of(1, 3, grid)).output().is(sigil.getValue()), "no " + sigil.getValue());
        }
        h.succeed();
    }

    private static ArcaneCraftingTransaction.Inspection craft(ServerPlayer player) {
        ItemStack brass = tagged("c:plates/brass");
        ItemStack wood = tagged("c:planks/greatwood");
        List<ItemStack> grid = List.of(
                ItemStack.EMPTY, brass, ItemStack.EMPTY,
                brass, new ItemStack(TTBlocks.JAR_NORMAL.get()), brass,
                wood, new ItemStack(TTBlocks.STONE_ARCANE.get()), wood);
        return ArcaneCraftingTransaction.inspect(ArcaneWorkbenchContext.virtual(player, UUID.randomUUID(), null), player,
                ArcaneCraftingInput.of(3, 3, grid));
    }

    /** What the altar would find for this player; null when nothing fits. */
    private static InfusionRecipeMatcher.Match infuse(GameTestHelper h, ServerPlayer player) {
        ItemStack brass = tagged("c:plates/brass");
        ItemStack nitor = tagged("thaumaturge:nitors");
        ItemStack quicksilver = tagged("c:gems/quicksilver");
        return InfusionRecipeMatcher.find(h.getLevel(), player, new InfusionInput(new ItemStack(TTBlocks.HUNGRY_CHEST.get()),
                List.of(brass, nitor, brass, quicksilver, brass, nitor, brass, quicksilver)));
    }

    static ItemStack tagged(String tag) {
        return new ItemStack(BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(tag)))
                .orElseThrow(() -> new IllegalStateException("nothing is tagged " + tag)).get(0));
    }

    static ItemStack phial(GameTestHelper h, ResourceKey<IAspect> aspect) {
        ItemStack phial = new ItemStack(TTItems.PHIAL.get()).getCapability(EssentiaCapabilities.ITEM_STORAGE)
                .insert(Aspects.resolve(h.getLevel(), aspect), 10).resultingStack();
        h.assertTrue(!phial.isEmpty(), "the phial would not fill");
        return phial;
    }

    private static void learned(ServerPlayer player, String... entries) {
        for (String entry : entries) {
            PlayerResearchAccess.of(player).learn(ResourceLocation.fromNamespaceAndPath("thaumaturge", entry));
            ResearchManager.complete(player, ResourceLocation.fromNamespaceAndPath("thaumaturge", entry));
        }
    }

    private static void discover(GameTestHelper h, ServerPlayer player, ResourceKey<IAspect> aspect) {
        AspectPoolAccess.grant(player, Aspects.resolve(h.getLevel(), aspect), 50);
    }

    private static void stuck(GameTestHelper h, ServerPlayer player, ResourceLocation entry) {
        h.assertTrue(!ResearchManager.advanceStage(player, entry), entry + " went on without what it asks for");
    }

    private static void advance(GameTestHelper h, ServerPlayer player, ResourceLocation entry) {
        h.assertTrue(ResearchManager.advanceStage(player, entry), entry + " did not go on");
    }

    private static void done(GameTestHelper h, ServerPlayer player, ResourceLocation entry) {
        h.assertTrue(PlayerResearchAccess.of(player).hasCompleted(entry), entry + " is not complete");
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Thaumation.ID, path);
    }
}
