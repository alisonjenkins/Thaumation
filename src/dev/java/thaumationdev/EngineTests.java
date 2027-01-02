package thaumationdev;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneRecipe;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.block.EssentiaEngineBlock;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineOwner;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;

@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class EngineTests {
    private static final BlockPos AT = new BlockPos(2, 4, 2);
    static final int FULL = 64;

    private EngineTests() {
    }

    @GameTest(template = "empty")
    public static void standInKnowsOnlyTheRecipeInHand(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        List<IArcaneRecipe> gated = h.getLevel().getRecipeManager().getRecipes().stream()
                .filter(held -> held.value() instanceof IArcaneRecipe recipe && recipe.researchGate().isPresent())
                .map(held -> (IArcaneRecipe) held.value()).toList();
        h.assertTrue(gated.size() > 20, "only " + gated.size() + " recipes need research");
        IArcaneRecipe last = null;
        for (IArcaneRecipe recipe : gated) {
            ServerPlayer hand = EngineOwner.standIn(h.getLevel(), owner, recipe);
            h.assertTrue(recipe.doesPassGate(hand), "the stand-in cannot make what it was hired for: " + recipe.researchGate());
            h.assertFalse(hand.getUUID().equals(owner), "the stand-in must never be the owner");
            if (last != null && !last.researchGate().get().entry().equals(recipe.researchGate().get().entry())) {
                h.assertFalse(last.doesPassGate(hand), "the stand-in remembers its last recipe: " + last.researchGate());
            }
            last = recipe;
        }
        h.succeed();
    }

    /** Milk leaves its buckets behind, and both they and the cake come out at the bottom. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "engine_plain")
    public static void craftsAndGivesBackWhatIsLeft(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        ItemStack milk = new ItemStack(Items.MILK_BUCKET), sugar = new ItemStack(Items.SUGAR), wheat = new ItemStack(Items.WHEAT);
        show(h, engine, milk, milk, milk, sugar, new ItemStack(Items.EGG), sugar, wheat, wheat, wheat);
        for (ItemStack in : List.of(milk, milk, milk, sugar.copyWithCount(2), new ItemStack(Items.EGG), wheat.copyWithCount(3))) {
            StorageTests.equal(h, 0, engine.handler().insertItem(0, in.copy(), false).getCount());
        }
        StorageTests.equal(h, 1, engine.handler().insertItem(0, new ItemStack(Items.DIRT), false).getCount());
        h.startSequence().thenExecuteAfter(20, () -> {
            StorageTests.equal(h, EngineState.WORKING, engine.state());
            StorageTests.equal(h, 9, total(engine, "cells"));
            StorageTests.equal(h, FULL, engine.amount());
        }).thenWaitUntil(() -> StorageTests.equal(h, 1, count(engine, Items.CAKE))).thenExecute(() -> {
            StorageTests.equal(h, 3, count(engine, Items.BUCKET));
            StorageTests.equal(h, 0, total(engine, "cells"));
            StorageTests.equal(h, FULL - Config.ENGINE_COST.get(), engine.amount());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "engine_plain")
    public static void makesUpTheDifferenceAndStops(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        show(h, engine, nine(Items.IRON_INGOT));
        keep(h, engine, 2);
        engine.handler().insertItem(0, new ItemStack(Items.IRON_INGOT, 64), false);
        h.startSequence().thenWaitUntil(() -> StorageTests.equal(h, 2, count(engine, Items.IRON_BLOCK)))
                .thenExecuteAfter(100, () -> {
                    StorageTests.equal(h, EngineState.ENOUGH, engine.state());
                    StorageTests.equal(h, 2, count(engine, Items.IRON_BLOCK));
                    StorageTests.equal(h, 64 - 18, total(engine, "cells"));
                    StorageTests.equal(h, 1, engine.handler().extractItem(1, 1, false).getCount());
                }).thenWaitUntil(() -> StorageTests.equal(h, 64 - 27, total(engine, "cells")))
                .thenExecuteAfter(60, () -> StorageTests.equal(h, 2, count(engine, Items.IRON_BLOCK))).thenSucceed();
    }

    /** With exactly one piece of work in the hopper, nothing may be left stuck in a single cell. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "engine_plain")
    public static void hoppersServeIt(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        show(h, engine, nine(Items.GOLD_INGOT));
        h.setBlock(AT.offset(1, 3, 1), Blocks.HOPPER);
        h.setBlock(AT.offset(0, -1, 1), Blocks.HOPPER);
        HopperBlockEntity above = h.getBlockEntity(AT.offset(1, 3, 1));
        HopperBlockEntity below = h.getBlockEntity(AT.offset(0, -1, 1));
        above.setItem(0, new ItemStack(Items.GOLD_INGOT, 9));
        above.setItem(1, new ItemStack(Items.DIRT, 3));
        h.startSequence().thenWaitUntil(() -> StorageTests.equal(h, 1, below.countItem(Items.GOLD_BLOCK))).thenExecute(() -> {
            StorageTests.equal(h, 0, above.countItem(Items.GOLD_INGOT));
            StorageTests.equal(h, 3, above.countItem(Items.DIRT));
            StorageTests.equal(h, 0, total(engine, "cells"));
        }).thenSucceed();
    }

    /** What golems reach through: every part takes ingredients, and gives finished things only. */
    @GameTest(template = "empty", batch = "engine_plain")
    public static void everyPartServesGolemsAndTubes(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        show(h, engine, nine(Items.IRON_INGOT));
        int sockets = 0;
        for (int i = 0; i < EssentiaEngineBlock.PARTS; i++) {
            BlockPos part = h.absolutePos(EssentiaEngineBlock.part(AT, i));
            IItemHandler items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, part, Direction.NORTH);
            StorageTests.equal(h, 0, items.insertItem(0, new ItemStack(Items.IRON_INGOT), false).getCount());
            StorageTests.equal(h, i + 1, total(engine, "cells"));
            for (int slot = 0; slot < items.getSlots(); slot++) {
                h.assertTrue(items.extractItem(slot, 64, false).isEmpty(), "gave an ingredient back");
            }
            for (Direction side : Direction.values()) {
                IEssentiaConduit conduit = EssentiaAccess.conduit(h.getLevel(), part, side);
                sockets += conduit != null && conduit.connectsOn(side) ? 1 : 0;
            }
        }
        StorageTests.equal(h, 8, sockets);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 800, batch = "engine_plain")
    public static void pausesWhenFull(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        ItemStack plank = new ItemStack(Items.OAK_PLANKS);
        show(h, engine, plank, ItemStack.EMPTY, ItemStack.EMPTY, plank, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.STICK));
        keep(h, engine, 20);
        engine.handler().insertItem(0, plank.copyWithCount(24), false);
        engine.handler().insertItem(0, new ItemStack(Items.STICK, 12), false);
        h.startSequence().thenWaitUntil(() -> StorageTests.equal(h, EngineState.FULL, engine.state())).thenExecuteAfter(60, () -> {
            StorageTests.equal(h, 9, count(engine, Items.WOODEN_SWORD));
            StorageTests.equal(h, 9, total(engine, "cells"));
            StorageTests.equal(h, FULL - 9 * Config.ENGINE_COST.get(), engine.amount());
            engine.handler().extractItem(4, 1, false);
        }).thenWaitUntil(() -> StorageTests.equal(h, 6, total(engine, "cells")))
                .thenExecute(() -> StorageTests.equal(h, 9, count(engine, Items.WOODEN_SWORD))).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "engine_plain")
    public static void otherEssentiaOnlyMakesItHum(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.IGNIS);
        show(h, engine, nine(Items.IRON_INGOT));
        StorageTests.equal(h, 9, engine.handler().insertItem(0, new ItemStack(Items.IRON_INGOT, 9), false).getCount());
        IEssentiaConduit socket = EssentiaAccess.conduit(h.getLevel(), h.absolutePos(AT), Direction.DOWN);
        StorageTests.equal(h, 0, socket.insert(MooringTests.aspect(h, TTAspects.FABRICO), 1, Direction.DOWN, false));
        h.startSequence().thenExecuteAfter(100, () -> {
            StorageTests.equal(h, EngineState.WRONG_ESSENTIA, engine.state());
            StorageTests.equal(h, 0, total(engine, "cells"));
            StorageTests.equal(h, 0, total(engine, "results"));
            StorageTests.equal(h, FULL, engine.amount());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1000, batch = "engine_plain")
    public static void drinksThroughATube(GameTestHelper h) {
        BlockPos at = AT.above(2);
        EssentiaEngineBlockEntity engine = place(h, at, StorageTests.player(h, GameType.SURVIVAL));
        h.setBlock(at.below(), TTBlocks.TUBE.get());
        IEssentiaConduit jar = MooringTests.jar(h, at.below(2), TTAspects.FABRICO);
        h.startSequence().thenWaitUntil(() -> StorageTests.equal(h, FULL, engine.amount())).thenExecuteAfter(40, () -> {
            int onTheWay = 250 - FULL - jar.heldAmount(Direction.UP);
            h.assertTrue(onTheWay >= 0 && onTheWay <= 1, onTheWay + " essentia lost or made");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "engine_plain")
    public static void phialsPourInAndFill(GameTestHelper h) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        EssentiaEngineBlockEntity engine = place(h, AT, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ResearchTests.phial(h, TTAspects.FABRICO));
        MooringTests.use(h, player, AT.offset(1, 2, 1));
        StorageTests.equal(h, 10, engine.amount());
        h.assertTrue(player.getMainHandItem().is(TTItems.PHIAL.get()), "the phial is gone");
        MooringTests.use(h, player, AT);
        StorageTests.equal(h, 0, engine.amount());
        StorageTests.equal(h, 10, player.getMainHandItem().getCapability(EssentiaCapabilities.ITEM_STORAGE).contents().totalAmount());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        fill(h, engine, TTAspects.AQUA);
        player.setShiftKeyDown(true);
        MooringTests.use(h, player, AT);
        StorageTests.equal(h, 0, engine.amount());
        AuraHelper.drainFlux(h.getLevel(), h.absolutePos(AT), 1000, false);
        h.succeed();
    }

    /** Shown something else, it hands the ingredients back; recipes that change what they make are refused. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "engine_plain")
    public static void newRecipesGiveIngredientsBack(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        show(h, engine, nine(Items.IRON_INGOT));
        engine.handler().insertItem(0, new ItemStack(Items.IRON_INGOT, 30), false);
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        player.getInventory().clearContent();
        EngineMenu menu = new EngineMenu(0, player.getInventory(), h.absolutePos(AT));
        menu.setCarried(new ItemStack(Items.GOLD_INGOT, 5));
        menu.clickMenuButton(player, 0);
        StorageTests.equal(h, 30, player.getInventory().countItem(Items.IRON_INGOT));
        StorageTests.equal(h, 0, total(engine, "cells"));
        StorageTests.equal(h, 5, menu.getCarried().getCount());
        show(h, engine, new ItemStack(Items.SHULKER_BOX), new ItemStack(Items.RED_DYE));
        StorageTests.equal(h, 1, engine.handler().insertItem(0, new ItemStack(Items.SHULKER_BOX), false).getCount());
        h.startSequence().thenExecuteAfter(15, () -> StorageTests.equal(h, EngineState.SPECIAL_RECIPE, engine.state())).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "engine_plain")
    public static void remembersItsWorkWhenSaved(GameTestHelper h) {
        EssentiaEngineBlockEntity before = ready(h, AT, TTAspects.FABRICO);
        show(h, before, nine(Items.IRON_INGOT));
        keep(h, before, 5);
        before.handler().insertItem(0, new ItemStack(Items.IRON_INGOT, 20), false);
        h.startSequence().thenExecuteAfter(25, () -> {
            StorageTests.equal(h, EngineState.WORKING, before.state());
            MooringTests.reload(h, AT);
            EssentiaEngineBlockEntity after = h.getBlockEntity(AT);
            h.assertTrue(after != before, "not reloaded");
            StorageTests.equal(h, 5, after.kept());
            StorageTests.equal(h, 20, total(after, "cells"));
            StorageTests.equal(h, FULL, after.amount());
            StorageTests.equal(h, before.owner(), after.owner());
            h.assertTrue((int) read(after, "progress") > 5, "it forgot how far it was");
        }).thenWaitUntil(() -> {
            EssentiaEngineBlockEntity after = h.getBlockEntity(AT);
            StorageTests.equal(h, 2, count(after, Items.IRON_BLOCK));
            StorageTests.equal(h, 2, total(after, "cells"));
        }).thenSucceed();
    }

    /** Every part, in every way, lets go of everything exactly once. */
    @GameTest(template = "empty", batch = "engine_break")
    public static void everyWayToBreakDropsOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Map<String, Consumer<BlockPos>> ways = Map.of(
                "survival", pos -> MooringTests.breaks(h, pos, GameType.SURVIVAL),
                "creative", pos -> MooringTests.breaks(h, pos, GameType.CREATIVE),
                "explosion", pos -> h.getBlockState(pos).onExplosionHit(level, h.absolutePos(pos),
                        new Explosion(level, null, 0, 0, 0, 4, false, Explosion.BlockInteraction.DESTROY),
                        (stack, at) -> Block.popResource(level, at, stack)),
                "replaced", pos -> h.setBlock(pos, Blocks.STONE),
                "destroyed without drops", pos -> level.destroyBlock(h.absolutePos(pos), false));
        ways.forEach((name, way) -> {
            for (int part = 0; part < EssentiaEngineBlock.PARTS; part++) {
                h.killAllEntities();
                EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
                show(h, engine, nine(Items.EMERALD));
                engine.handler().insertItem(0, new ItemStack(Items.EMERALD, 64), false);
                BlockPos pos = EssentiaEngineBlock.part(AT, part);
                way.accept(pos);
                int engines = 0;
                int emeralds = 0;
                for (ItemEntity drop : h.getEntities(EntityType.ITEM, AT, 12)) {
                    engines += drop.getItem().is(Thaumation.ESSENTIA_ENGINE_ITEM.get()) ? drop.getItem().getCount() : 0;
                    emeralds += drop.getItem().is(Items.EMERALD) ? drop.getItem().getCount() : 0;
                }
                String where = name + " at part " + part;
                h.assertTrue(emeralds == 64, where + " dropped " + emeralds + " of 64 emeralds");
                h.assertTrue(engines == (name.equals("survival") || name.equals("explosion") ? 1 : 0), where + " dropped " + engines + " Engines");
                for (int i = 0; i < EssentiaEngineBlock.PARTS; i++) {
                    h.assertFalse(h.getBlockState(EssentiaEngineBlock.part(AT, i)).is(Thaumation.ESSENTIA_ENGINE.get()), where + " left part " + i);
                }
                h.setBlock(pos, Blocks.AIR);
            }
        });
        h.killAllEntities();
        AuraHelper.drainFlux(level, h.absolutePos(AT), 100000, false);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "engine_break")
    public static void aPartLeftBehindIsWorthNothing(GameTestHelper h) {
        for (Runnable way : List.<Runnable>of(() -> MooringTests.breaks(h, AT, GameType.SURVIVAL),
                () -> h.getLevel().destroyBlock(h.absolutePos(AT), true))) {
            h.killAllEntities();
            h.setBlock(AT, Thaumation.ESSENTIA_ENGINE.get().defaultBlockState().setValue(EssentiaEngineBlock.PART, 5));
            way.run();
            h.assertBlockPresent(Blocks.AIR, AT);
            h.assertTrue(h.getEntities(EntityType.ITEM, AT, 8).isEmpty(), "a part left behind dropped something");
        }
        h.succeed();
    }

    /** High up, as barriers close the test in from above. */
    @GameTest(template = "empty", batch = "engine_break")
    public static void needsRoomAndTakesAnyFreeCorner(GameTestHelper h) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        BlockPos at = AT.above(20);
        BlockPos floor = at.below();
        h.setBlock(floor, Blocks.STONE);
        h.setBlock(at.offset(1, 0, 0), Blocks.STONE);
        h.setBlock(at.offset(-1, 2, 0), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Thaumation.ESSENTIA_ENGINE_ITEM.get()));
        useTop(h, player, floor);
        StorageTests.equal(h, 1, player.getMainHandItem().getCount());
        h.assertBlockPresent(Blocks.AIR, at);
        h.setBlock(at.offset(-1, 2, 0), Blocks.AIR);
        useTop(h, player, floor);
        h.assertTrue(h.getBlockState(at).is(Thaumation.ESSENTIA_ENGINE.get()), "it found no room where there is some");
        h.assertBlockPresent(Blocks.STONE, at.offset(1, 0, 0));
        EssentiaEngineBlockEntity engine = EssentiaEngineBlock.engine(h.getLevel(), h.absolutePos(at), h.getBlockState(at));
        h.assertTrue(EssentiaEngineBlock.whole(h.getLevel(), engine.getBlockPos()), "parts are missing");
        StorageTests.equal(h, player.getUUID(), engine.owner());
        h.succeed();
    }

    /** An Engine builds an Engine: research, crystals and vis as at the arcane workbench. */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "engine_arcane")
    public static void arcaneWorkNeedsItsOwnersResearch(GameTestHelper h) {
        BlockPos at = h.absolutePos(AT);
        ServerLevel level = h.getLevel();
        calm(h, 400);
        ServerPlayer owner = StorageTests.player(h, GameType.SURVIVAL);
        EssentiaEngineBlockEntity engine = place(h, AT, owner);
        fill(h, engine, TTAspects.FABRICO);
        ItemStack brass = ResearchTests.tagged("c:plates/brass"), tube = new ItemStack(TTBlocks.TUBE.get());
        ItemStack wood = ResearchTests.tagged("c:planks/greatwood");
        ItemStack[] recipe = {brass, new ItemStack(TTItems.MECHANISM_COMPLEX.get()), brass, tube, new ItemStack(TTBlocks.JAR_NORMAL.get()), tube,
                wood, new ItemStack(TTBlocks.STONE_ARCANE.get()), wood};
        show(h, engine, recipe);
        keep(h, engine, 2);
        for (ItemStack part : recipe) {
            h.assertTrue(engine.handler().insertItem(0, part.copyWithCount(2), false).isEmpty(), "no room for " + part + " beside " + total(engine, "cells") + ", result " + engine.result() + " " + Arrays.toString(recipe));
        }
        for (var aspect : List.of(TTAspects.IGNIS, TTAspects.AER, TTAspects.ORDO)) {
            ItemStack crystals = EssentiaCrystalAccess.create(MooringTests.aspect(h, aspect), 2);
            StorageTests.equal(h, 0, engine.handler().insertItem(0, crystals, false).getCount());
        }
        float[] vis = {0};
        h.startSequence().thenExecuteAfter(15, () -> {
            StorageTests.equal(h, EngineState.OWNER_AWAY, engine.state());
            present(h, owner, true);
        }).thenExecuteAfter(15, () -> {
            StorageTests.equal(h, EngineState.RESEARCH, engine.state());
            ResourceLocation entry = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "essentia_engine");
            PlayerResearchAccess.of(owner).learn(entry);
            ResearchManager.complete(owner, entry);
        }).thenExecuteAfter(20, () -> {
            StorageTests.equal(h, EngineState.WORKING, engine.state());
            vis[0] = AuraHelper.getVis(level, at);
            AuraHelper.drainVis(level, at, vis[0] - 50, false);
        }).thenWaitUntil(() -> StorageTests.equal(h, EngineState.VIS, engine.state())).thenExecuteAfter(50, () -> {
            StorageTests.equal(h, 24, total(engine, "cells") + total(engine, "crystals"));
            StorageTests.equal(h, 0, total(engine, "results"));
            StorageTests.equal(h, FULL, engine.amount());
            h.assertTrue(AuraHelper.getVis(level, at) >= 50, "vis was taken for work that was not done");
            calm(h, 400);
            vis[0] = AuraHelper.getVis(level, at);
        }).thenWaitUntil(() -> StorageTests.equal(h, 1, count(engine, Thaumation.ESSENTIA_ENGINE_ITEM.get()))).thenExecute(() -> {
            StorageTests.equal(h, 9, total(engine, "cells"));
            StorageTests.equal(h, 3, total(engine, "crystals"));
            float paid = vis[0] - AuraHelper.getVis(level, at);
            h.assertTrue(paid > 120 && paid < 130, "it paid " + paid + " vis");
            present(h, owner, false);
            SimpleContainer results = (SimpleContainer) read(engine, "results");
            for (int i = 1; i < 9; i++) {
                results.setItem(i, new ItemStack(Items.DIRT, 64));
            }
            results.setItem(0, new ItemStack(Items.DIRT, 64));
            float before = AuraHelper.getVis(level, at);
            StorageTests.equal(h, EngineState.FULL, finish(engine));
            StorageTests.equal(h, before, AuraHelper.getVis(level, at));
            StorageTests.equal(h, 12, total(engine, "cells") + total(engine, "crystals"));
            StorageTests.equal(h, 9 * 64, total(engine, "results"));
            results.clearContent();
        }).thenWaitUntil(() -> StorageTests.equal(h, 1, count(engine, Thaumation.ESSENTIA_ENGINE_ITEM.get())))
                .thenExecute(() -> StorageTests.equal(h, 0, total(engine, "cells") + total(engine, "crystals")))
                .thenSucceed();
    }

    /** It ends the work in hand, rests, and only starts again well below where it stopped. */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "engine_governor")
    public static void governorRestsInBadAir(GameTestHelper h) {
        calm(h, 400);
        EssentiaEngineBlockEntity engine = ready(h, AT, TTAspects.FABRICO);
        show(h, engine, nine(Items.IRON_INGOT));
        keep(h, engine, 10);
        engine.handler().insertItem(0, new ItemStack(Items.IRON_INGOT, 64), false);
        double stop = Config.ENGINE_FLUX_STOP.get(), start = Config.ENGINE_FLUX_START.get();
        h.startSequence().thenExecuteAfter(20, () -> {
            StorageTests.equal(h, EngineState.WORKING, engine.state());
            flux(h, stop + .05);
        }).thenWaitUntil(() -> StorageTests.equal(h, 1, count(engine, Items.IRON_BLOCK))).thenExecuteAfter(60, () -> {
            StorageTests.equal(h, EngineState.FLUX, engine.state());
            StorageTests.equal(h, 1, count(engine, Items.IRON_BLOCK));
            flux(h, (stop + start) / 2);
        }).thenExecuteAfter(60, () -> {
            StorageTests.equal(h, EngineState.FLUX, engine.state());
            MooringTests.reload(h, AT);
        }).thenExecuteAfter(30, () -> {
            StorageTests.equal(h, EngineState.FLUX, h.<EssentiaEngineBlockEntity>getBlockEntity(AT).state());
            flux(h, start / 2);
        }).thenWaitUntil(() -> StorageTests.equal(h, 2, count(h.getBlockEntity(AT), Items.IRON_BLOCK))).thenExecute(() -> {
            BlockPos at = h.absolutePos(AT);
            AuraHelper.drainVis(h.getLevel(), at, AuraHelper.getVis(h.getLevel(), at), false);
        }).thenWaitUntil(() -> StorageTests.equal(h, EngineState.VIS, h.<EssentiaEngineBlockEntity>getBlockEntity(AT).state())).thenExecute(() -> {
            int made = count(h.getBlockEntity(AT), Items.IRON_BLOCK);
            h.assertTrue(made <= 3, "it did not stop: " + made);
            calm(h, 400);
        }).thenWaitUntil(() -> StorageTests.equal(h, EngineState.WORKING, h.<EssentiaEngineBlockEntity>getBlockEntity(AT).state()))
                .thenExecute(() -> calm(h, 400)).thenSucceed();
    }

    static EssentiaEngineBlockEntity place(GameTestHelper h, BlockPos at, ServerPlayer player) {
        EssentiaEngineBlock block = Thaumation.ESSENTIA_ENGINE.get();
        h.setBlock(at, block);
        block.setPlacedBy(h.getLevel(), h.absolutePos(at), h.getBlockState(at), player, new ItemStack(block));
        return h.getBlockEntity(at);
    }

    static EssentiaEngineBlockEntity ready(GameTestHelper h, BlockPos at, ResourceKey<IAspect> aspect) {
        calm(h, 400);
        EssentiaEngineBlockEntity engine = place(h, at, StorageTests.player(h, GameType.SURVIVAL));
        fill(h, engine, aspect);
        return engine;
    }

    static void fill(GameTestHelper h, EssentiaEngineBlockEntity engine, ResourceKey<IAspect> aspect) {
        IEssentiaConduit socket = EssentiaAccess.conduit(h.getLevel(), engine.getBlockPos(), Direction.DOWN);
        StorageTests.equal(h, FULL, socket.insert(MooringTests.aspect(h, aspect), 1000, Direction.DOWN, false));
    }

    /** Through the same buttons as the screen. */
    static void show(GameTestHelper h, EssentiaEngineBlockEntity engine, ItemStack... items) {
        show(h, StorageTests.player(h, GameType.SURVIVAL), engine, items);
    }

    /** The player gets back what no longer fits. */
    static void show(GameTestHelper h, ServerPlayer player, EssentiaEngineBlockEntity engine, ItemStack... items) {
        EngineMenu menu = new EngineMenu(0, player.getInventory(), engine.getBlockPos());
        for (int i = 0; i < 9; i++) {
            menu.setCarried(i < items.length ? items[i].copy() : ItemStack.EMPTY);
            h.assertTrue(menu.clickMenuButton(player, i), "no button " + i);
        }
    }

    static void keep(GameTestHelper h, EssentiaEngineBlockEntity engine, int amount) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        EngineMenu menu = new EngineMenu(0, player.getInventory(), engine.getBlockPos());
        while (engine.kept() < amount) {
            menu.clickMenuButton(player, EngineMenu.FIRST_STEP + 2);
        }
        StorageTests.equal(h, amount, engine.kept());
    }

    private static void useTop(GameTestHelper h, ServerPlayer player, BlockPos pos) {
        BlockPos at = h.absolutePos(pos);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, .5, 0), Direction.UP, at, false));
    }

    private static ItemStack[] nine(Item item) {
        ItemStack[] all = new ItemStack[9];
        Arrays.fill(all, new ItemStack(item));
        return all;
    }

    static void calm(GameTestHelper h, float vis) {
        calm(h, AT, vis);
    }

    static void calm(GameTestHelper h, BlockPos pos, float vis) {
        BlockPos at = h.absolutePos(pos);
        AuraHelper.drainFlux(h.getLevel(), at, AuraHelper.getFlux(h.getLevel(), at), false);
        AuraHelper.addVis(h.getLevel(), at, Math.max(0, vis - AuraHelper.getVis(h.getLevel(), at)));
    }

    private static void flux(GameTestHelper h, double saturation) {
        flux(h, AT, saturation);
    }

    static void flux(GameTestHelper h, BlockPos pos, double saturation) {
        BlockPos at = h.absolutePos(pos);
        calm(h, pos, 400);
        for (int i = 0; i < 100000 && AuraHelper.getFluxSaturation(h.getLevel(), at) < saturation; i++) {
            AuraHelper.addFlux(h.getLevel(), at, .25F);
        }
    }

    private static int count(EssentiaEngineBlockEntity engine, Item item) {
        return ((SimpleContainer) read(engine, "results")).countItem(item);
    }

    private static int total(EssentiaEngineBlockEntity engine, String container) {
        return ((SimpleContainer) read(engine, container)).getItems().stream().mapToInt(ItemStack::getCount).sum();
    }

    static Object read(Object from, String field) {
        try {
            Field found = (from instanceof PlayerList ? PlayerList.class : from.getClass()).getDeclaredField(field);
            found.setAccessible(true);
            return found.get(from);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot read " + field, e);
        }
    }

    static void write(EssentiaEngineBlockEntity engine, String field, Object value) {
        try {
            Field found = EssentiaEngineBlockEntity.class.getDeclaredField(field);
            found.setAccessible(true);
            found.set(engine, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot write " + field, e);
        }
    }

    private static Object finish(EssentiaEngineBlockEntity engine) {
        try {
            Method finish = EssentiaEngineBlockEntity.class.getDeclaredMethod("finish", ServerLevel.class);
            finish.setAccessible(true);
            return finish.invoke(engine, engine.getLevel());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot finish the work", e);
        }
    }

    /** Test players have no connection, so the server has to be told that one is here. */
    @SuppressWarnings("unchecked")
    static void present(GameTestHelper h, ServerPlayer player, boolean here) {
        Map<UUID, ServerPlayer> players = (Map<UUID, ServerPlayer>) read(h.getLevel().getServer().getPlayerList(), "playersByUUID");
        if (here) {
            players.put(player.getUUID(), player);
        } else {
            players.remove(player.getUUID());
        }
    }
}
