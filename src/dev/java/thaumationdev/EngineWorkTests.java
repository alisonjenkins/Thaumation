package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import thaumation.Thaumation;
import thaumation.engine.CutPayload;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;

/** The work that turns one item into another: grinding, washing and cutting. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class EngineWorkTests {
    private static final BlockPos AT = new BlockPos(2, 4, 2);

    private EngineWorkTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "engine_plain")
    public static void grindsUntilAllIsGone(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, AT, TTAspects.PERDITIO);
        equal(h, 0, feed(h, engine, new ItemStack(Items.COBBLESTONE, 3)).getCount());
        equal(h, 1, used(engine, "cells"));
        equal(h, 1, feed(h, engine, new ItemStack(Items.APPLE)).getCount());
        h.startSequence().thenWaitUntil(() -> equal(h, 3, count(engine, "results", Items.GRAVEL))).thenExecuteAfter(30, () -> {
            equal(h, 0, used(engine, "cells"));
            equal(h, 0, count(engine, "results", Items.SAND));
            equal(h, EngineTests.FULL - 3, engine.amount());
            equal(h, EngineState.INGREDIENTS, engine.state());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "engine_plain")
    public static void washesWhatItCanAndSkipsTheRest(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, AT, TTAspects.AQUA);
        cells(engine).setItem(0, new ItemStack(Items.COBBLESTONE, 2));
        feed(h, engine, new ItemStack(Items.LIME_CONCRETE_POWDER, 2));
        feed(h, engine, new ItemStack(Items.MOSSY_COBBLESTONE));
        h.startSequence().thenWaitUntil(() -> {
            equal(h, 2, count(engine, "results", Items.LIME_CONCRETE));
            equal(h, 1, count(engine, "results", Items.COBBLESTONE));
        }).thenExecuteAfter(30, () -> {
            equal(h, 2, count(engine, "cells", Items.COBBLESTONE));
            equal(h, EngineState.UNFIT, engine.state());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "engine_plain")
    public static void cutsTheShapeThatItWasShown(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, AT, TTAspects.INSTRUMENTUM);
        equal(h, 2, feed(h, engine, new ItemStack(Items.STONE, 2)).getCount());
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        EngineMenu menu = new EngineMenu(7, player.getInventory(), engine.getBlockPos());
        player.containerMenu = menu;
        player.setPos(engine.getBlockPos().getCenter());
        player.getInventory().setItem(0, new ItemStack(Items.STONE, 2));
        int hotbar = menu.slots.stream().filter(slot -> slot.getItem().is(Items.STONE)).findFirst().orElseThrow().index;
        menu.quickMoveStack(player, hotbar);
        equal(h, 2, count(engine, "cells", Items.STONE));
        h.startSequence().thenExecuteAfter(20, () -> {
            equal(h, EngineState.NO_RECIPE, engine.state());
            new CutPayload(7, ResourceLocation.withDefaultNamespace("stone")).run(player);
            new CutPayload(8, ResourceLocation.withDefaultNamespace("stone_slab_from_stone_stonecutting")).run(player);
            equal(h, null, engine.cut());
            new CutPayload(7, ResourceLocation.withDefaultNamespace("stone_slab_from_stone_stonecutting")).run(player);
        }).thenWaitUntil(() -> equal(h, 4, count(engine, "results", Items.STONE_SLAB))).thenExecute(() -> {
            equal(h, 0, used(engine, "cells"));
            equal(h, 1, feed(h, engine, new ItemStack(Items.OAK_LOG)).getCount());
            equal(h, 0, feed(h, engine, new ItemStack(Items.STONE)).getCount());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "engine_plain")
    public static void stopsAtItsNumberOrWhenFull(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, AT, TTAspects.PERDITIO);
        equal(h, 0, engine.kept());
        EngineTests.keep(h, engine, 2);
        feed(h, engine, new ItemStack(Items.COBBLESTONE, 4));
        h.startSequence().thenWaitUntil(() -> equal(h, EngineState.ENOUGH, engine.state())).thenExecute(() -> {
            equal(h, 2, count(engine, "results", Items.GRAVEL));
            ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
            new EngineMenu(0, player.getInventory(), engine.getBlockPos()).clickMenuButton(player, EngineMenu.FIRST_STEP);
            equal(h, 0, engine.kept());
            SimpleContainer results = (SimpleContainer) EngineTests.read(engine, "results");
            for (int i = 1; i < 9; i++) {
                results.setItem(i, new ItemStack(Items.APPLE, 64));
            }
            results.setItem(0, new ItemStack(Items.GRAVEL, 63));
        }).thenWaitUntil(() -> equal(h, EngineState.FULL, engine.state())).thenExecuteAfter(40, () -> {
            equal(h, 64, count(engine, "results", Items.GRAVEL));
            equal(h, 1, count(engine, "cells", Items.COBBLESTONE));
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "engine_plain")
    public static void changingTheEssentiaChangesTheWorkAndLosesNothing(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, AT, TTAspects.FABRICO);
        EngineTests.show(h, engine, new ItemStack(Items.STONE), new ItemStack(Items.STONE), ItemStack.EMPTY, new ItemStack(Items.STONE),
                new ItemStack(Items.STONE));
        feed(h, engine, new ItemStack(Items.STONE, 3));
        drain(h, engine);
        EngineTests.fill(h, engine, TTAspects.AQUA);
        h.startSequence().thenExecuteAfter(20, () -> {
            equal(h, EngineState.UNFIT, engine.state());
            equal(h, 3, count(engine, "cells", Items.STONE));
            drain(h, engine);
            EngineTests.fill(h, engine, TTAspects.PERDITIO);
        }).thenWaitUntil(() -> {
            equal(h, 3, count(engine, "results", Items.COBBLESTONE));
            equal(h, 4L, engine.shownItems().stream().filter(stack -> stack.is(Items.STONE)).count());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "engine_plain")
    public static void remembersItsWorkWithoutEssentia(GameTestHelper h) {
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, AT, TTAspects.PERDITIO);
        feed(h, engine, new ItemStack(Items.COBBLESTONE, 2));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(progress(engine) > 3, "no progress")).thenExecute(() -> {
            CompoundTag saved = engine.saveWithoutMetadata(h.getLevel().registryAccess());
            EssentiaEngineBlockEntity loaded = new EssentiaEngineBlockEntity(engine.getBlockPos(), engine.getBlockState());
            loaded.loadWithComponents(saved, h.getLevel().registryAccess());
            equal(h, progress(engine), progress(loaded));
            h.assertTrue(loaded.input().is(Items.COBBLESTONE), "forgot what it grinds");
            saved.remove("held");
            loaded.loadWithComponents(saved, h.getLevel().registryAccess());
            equal(h, engine.engineWork(), loaded.engineWork());
            saved.remove("nature");
            loaded.loadWithComponents(saved, h.getLevel().registryAccess());
            equal(h, thaumation.engine.EngineWork.FABRICO, loaded.engineWork());
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "engine_grind_broken")
    public static void grindingSurvivesReloadsAndBreaking(GameTestHelper h) {
        survives(h, TTAspects.PERDITIO, Items.COBBLESTONE, Items.GRAVEL, 1, null);
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "engine_wash_broken")
    public static void washingSurvivesReloadsAndBreaking(GameTestHelper h) {
        survives(h, TTAspects.AQUA, Items.RED_CONCRETE_POWDER, Items.RED_CONCRETE, 1, null);
    }

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "engine_cut_broken")
    public static void cuttingSurvivesReloadsAndBreaking(GameTestHelper h) {
        survives(h, TTAspects.INSTRUMENTUM, Items.STONE, Items.STONE_SLAB, 2, "stone_slab_from_stone_stonecutting");
    }

    /** Reloads a working Engine at random, counts everything on every tick, then breaks it halfway through a piece. */
    private static void survives(GameTestHelper h, ResourceKey<IAspect> aspect, Item from, Item to, int each, String shape) {
        int fed = 40;
        int pieces = 5;
        Random random = new Random(11);
        EssentiaEngineBlockEntity first = EngineTests.ready(h, AT, aspect);
        if (shape != null) {
            cut(h, first, ResourceLocation.withDefaultNamespace(shape));
        }
        equal(h, 0, feed(h, first, new ItemStack(from, fed)).getCount());
        int[] reloads = new int[1];
        boolean[] broken = new boolean[1];
        h.onEachTick(() -> {
            if (broken[0]) {
                return;
            }
            if (random.nextInt(12) == 0) {
                MooringTests.reload(h, AT);
                reloads[0]++;
            }
            EssentiaEngineBlockEntity engine = h.getBlockEntity(AT);
            int left = count(engine, "cells", from);
            int made = count(engine, "results", to);
            equal(h, fed * each, left * each + made);
            equal(h, EngineTests.FULL - (fed - left), engine.amount());
            if (made >= pieces * each && progress(engine) > 3) {
                equal(h, EngineState.WORKING, engine.state());
                broken[0] = true;
                h.killAllEntities();
                MooringTests.breaks(h, AT, GameType.SURVIVAL);
                Map<Item, Integer> drops = new HashMap<>();
                h.getEntities(EntityType.ITEM, AT, 12).forEach(drop -> drops.merge(drop.getItem().getItem(), drop.getItem().getCount(), Integer::sum));
                equal(h, Map.of(from, left, to, made, Thaumation.ESSENTIA_ENGINE_ITEM.get(), 1), drops);
            }
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(broken[0], "not broken yet")).thenExecute(() -> {
            h.assertTrue(reloads[0] >= 5, "reloaded only " + reloads[0] + " times");
            h.killAllEntities();
        }).thenSucceed();
    }

    static void cut(GameTestHelper h, EssentiaEngineBlockEntity engine, ResourceLocation shape) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        player.containerMenu = new EngineMenu(7, player.getInventory(), engine.getBlockPos());
        player.setPos(engine.getBlockPos().getCenter());
        new CutPayload(7, shape).run(player);
        equal(h, shape, engine.cut());
    }

    /** As a phial would, but all at once and without spilling. */
    private static void drain(GameTestHelper h, EssentiaEngineBlockEntity engine) {
        EngineTests.write(engine, "held", null);
        EngineTests.write(engine, "nature", null);
    }

    private static ItemStack feed(GameTestHelper h, EssentiaEngineBlockEntity engine, ItemStack stack) {
        IItemHandler handler = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, engine.getBlockPos(), Direction.UP);
        return ItemHandlerHelper.insertItem(handler, stack, false);
    }

    private static int progress(EssentiaEngineBlockEntity engine) {
        return (int) EngineTests.read(engine, "progress");
    }

    private static SimpleContainer cells(EssentiaEngineBlockEntity engine) {
        return (SimpleContainer) EngineTests.read(engine, "cells");
    }

    private static int used(EssentiaEngineBlockEntity engine, String container) {
        return (int) ((SimpleContainer) EngineTests.read(engine, container)).getItems().stream().filter(stack -> !stack.isEmpty()).count();
    }

    private static int count(EssentiaEngineBlockEntity engine, String container, Item item) {
        return ((SimpleContainer) EngineTests.read(engine, container)).countItem(item);
    }
}
