package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.making.Job;
import thaumation.making.Plan;
import thaumation.menu.EddyMenu;
import thaumation.menu.MakingActionPayload;
import thaumation.menu.MakingActionPayload.Action;
import thaumation.menu.MakingView;
import thaumation.menu.PlanPayload;
import thaumation.menu.PlanPayload.Answer;
import thaumation.menu.PlanPayload.Part;
import thaumation.menu.SearchActionPayload;
import thaumation.storage.ItemKey;
import thaumation.stream.Choice;
import thaumation.stream.Making;
import thaumation.stream.Portion;
import thaumation.stream.Sigil;
import thaumation.stream.SpoutMenu;
import thaumation.stream.Wait;
import thaumationdev.StreamTests.Net;

/** What is asked for is made, and whatever happens on the way, nothing is lost and nothing is doubled. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class MakingTests {
    private static final String BATCH = "making";
    /** So chosen that nothing here that is made from something else is worth more or less than that. */
    private static final Map<Item, Integer> WORTH = Map.ofEntries(Map.entry(Items.HAY_BLOCK, 9), Map.entry(Items.WHEAT, 1),
            Map.entry(Items.SUGAR_CANE, 1), Map.entry(Items.SUGAR, 1), Map.entry(Items.MILK_BUCKET, 5), Map.entry(Items.BUCKET, 3),
            Map.entry(Items.EGG, 2), Map.entry(Items.CAKE, 13), Map.entry(Items.RAW_IRON, 1), Map.entry(Items.IRON_INGOT, 1),
            Map.entry(Items.COBBLESTONE, 1));

    private MakingTests() {
    }

    private static ItemKey key(Item item) {
        return ItemKey.of(new ItemStack(item));
    }

    private static Portion some(Item item, int count) {
        return new Portion(key(item), count);
    }

    /** A Gyre, its makers, and every place where things can lie. */
    static final class Shop {
        final GameTestHelper h;
        final Net net;
        final List<BlockPos> spouts = new ArrayList<>();
        final List<BlockPos> places = new ArrayList<>();
        final List<EssentiaEngineBlockEntity> engines = new ArrayList<>();

        Shop(GameTestHelper h, int height) {
            this(h, new BlockPos(2, height, 2));
        }

        Shop(GameTestHelper h, BlockPos heart) {
            this.h = h;
            net = new Net(h, heart).fuelled();
            net.storm().become(GyreTests.GYRE);
        }

        void when(BooleanSupplier ready, Runnable then) {
            net.when(ready, then);
        }

        void after(int ticks, Runnable then) {
            long at = h.getTick() + ticks;
            when(() -> h.getTick() >= at, then);
        }

        /** Succeeds as soon as all is as it should be, which has to be before so many ticks have gone by. */
        void soon(int ticks, Runnable check) {
            long last = h.getTick() + ticks;
            when(() -> {
                try {
                    check.run();
                    return true;
                } catch (GameTestAssertException e) {
                    if (h.getTick() >= last) {
                        throw e;
                    }
                    return false;
                }
            }, h::succeed);
        }

        Making making() {
            return net.storm().streams().making();
        }

        EssentiaEngineBlockEntity engine(int x, int y, int z, ResourceKey<IAspect> aspect, ItemStack... pattern) {
            BlockPos at = net.heart.offset(x, y, z);
            EssentiaEngineBlockEntity engine = EngineTests.ready(h, at, aspect);
            if (pattern.length > 0) {
                EngineTests.show(h, engine, pattern);
            }
            BlockPos beside = BlockPos.betweenClosedStream(at.offset(0, 0, -3), at.offset(0, 0, 3)).map(BlockPos::immutable)
                    .filter(pos -> h.getBlockState(pos).isAir() && h.getBlockState(pos.south()).is(Thaumation.ESSENTIA_ENGINE.get())).findFirst().orElseThrow();
            spouts.add(net.reach(beside, Direction.SOUTH, Sigil.MAKE));
            places.add(at);
            engines.add(engine);
            return engine;
        }

        /** Whatever stands there is shown to its Spout, which stands above it. */
        BlockPos device(BlockPos at, List<Portion> takes, List<Portion> gives) {
            BlockPos spout = net.reach(at.above(), Direction.DOWN, Sigil.MAKE);
            net.spoutAt(spout).setMaking(net.player, takes, gives, 0);
            spouts.add(spout);
            places.add(at);
            return spout;
        }

        /** Joins everything again after the Heart was moved. */
        void rejoin() {
            BlockPos ring = net.heart.above(2);
            net.afresh();
            net.touch(net.heart, ring);
            for (BlockPos spout : spouts) {
                net.afresh();
                net.touch(ring, spout);
            }
        }

        long worth() {
            long sum = 0;
            for (var entry : net.storm().contents().vault().entries()) {
                sum += entry.count() * worth(entry.key().toStack(1));
            }
            for (var j : net.storm().streams().traffic().journeys()) {
                sum += (long) j.count() * worth(j.item().toStack(1));
            }
            for (BlockPos place : places) {
                IItemHandler items = net.items(place);
                for (int i = 0; i < items.getSlots(); i++) {
                    sum += (long) items.getStackInSlot(i).getCount() * worth(items.getStackInSlot(i));
                }
            }
            for (var drop : h.getEntities(EntityType.ITEM, net.heart, 12)) {
                sum += (long) drop.getItem().getCount() * worth(drop.getItem());
            }
            return sum;
        }

        private static long worth(ItemStack stack) {
            return WORTH.getOrDefault(stack.getItem(), 0);
        }

        /** Plans and begins. {@code then} gets null if it could not be begun. */
        void ask(Item item, int amount, Consumer<Job<ItemKey, BlockPos>> then) {
            plan(item, amount, plan -> then.accept(plan.outcome() == Plan.Outcome.READY ? making().begin(plan, net.player.getUUID(), null) : null));
        }

        void plan(Item item, int amount, Consumer<Plan<ItemKey, BlockPos>> then) {
            List<Plan<ItemKey, BlockPos>> found = new ArrayList<>();
            making().plan(h.getLevel(), key(item), amount, found::add);
            when(() -> !found.isEmpty(), () -> then.accept(found.getFirst()));
        }

        void knows(int kinds, Runnable then) {
            when(() -> making().makeable().size() == kinds, then);
        }

        boolean quiet() {
            return making().jobs().isEmpty() && net.storm().streams().traffic().isEmpty();
        }

        void refuel() {
            engines.forEach(engine -> EssentiaAccess.conduit(h.getLevel(), engine.getBlockPos(), Direction.DOWN)
                    .insert(engine.aspect(), 1000, Direction.DOWN, false));
        }

        String told() {
            return making().jobs().save() + " " + net.storm().streams().traffic().size() + " under way, "
                    + spouts.stream().map(spout -> net.spoutAt(spout).waitsFor()).toList()
                    + engines.stream().map(e -> e.state() + " " + e.amount() + " " + IntStream.range(0, e.handler().getSlots()).mapToObj(i -> e.handler().getStackInSlot(i)).filter(x -> !x.isEmpty()).toList()).toList() + " worth " + worth();
        }
    }

    static Shop bakery(GameTestHelper h, int height) {
        return bakery(h, new BlockPos(2, height, 2));
    }

    static Shop bakery(GameTestHelper h, BlockPos heart) {
        Shop shop = new Shop(h, heart);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        shop.engine(-8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.HAY_BLOCK));
        ItemStack milk = new ItemStack(Items.MILK_BUCKET);
        ItemStack sugar = new ItemStack(Items.SUGAR);
        ItemStack wheat = new ItemStack(Items.WHEAT);
        shop.engine(8, 5, 0, TTAspects.FABRICO, milk, milk, milk, sugar, new ItemStack(Items.EGG), sugar, wheat, wheat, wheat);
        shop.net.store(Items.SUGAR_CANE, 20);
        shop.net.store(Items.HAY_BLOCK, 10);
        shop.net.store(Items.EGG, 16);
        for (int i = 0; i < 24; i++) {
            shop.net.store(Items.MILK_BUCKET, 1);
        }
        return shop;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3000)
    public static void threeStepsAndTheBucketsComeHome(GameTestHelper h) {
        Shop shop = bakery(h, 336);
        long worth = shop.worth();
        shop.knows(3, () -> shop.ask(Items.CAKE, 2, job -> {
            h.assertTrue(job != null, "no job");
            equal(h, 3, job.tasks().size());
            equal(h, 6L, shop.net.storm().contents().vault().promised(key(Items.MILK_BUCKET)));
            shop.when(() -> {
                equal(h, worth, shop.worth());
                return false;
            }, () -> {
            });
            shop.soon(1200, () -> {
                h.assertTrue(shop.quiet(), shop.told());
                equal(h, 2L, shop.net.stored(Items.CAKE));
                equal(h, 6L, shop.net.stored(Items.BUCKET));
                equal(h, 18L, shop.net.stored(Items.MILK_BUCKET));
                equal(h, 16L, shop.net.stored(Items.SUGAR_CANE));
                equal(h, 3L, shop.net.stored(Items.WHEAT));
                equal(h, 3L, shop.net.storm().contents().vault().free(key(Items.WHEAT)));
            });
        }));
    }

    private static final int[] STAGES = {1, 7, 15, 25, 40, 60, 85, 120, 160, 210, 270, 340};

    /** Begins a job over and over, and does something to it, each time a little later. */
    private static void atEveryStage(Shop shop, int stage, Consumer<Shop> what) {
        GameTestHelper h = shop.h;
        if (stage == STAGES.length) {
            h.succeed();
            return;
        }
        shop.refuel();
        shop.net.store(Items.SUGAR_CANE, 4);
        shop.net.store(Items.HAY_BLOCK, 1);
        shop.net.store(Items.EGG, 2);
        for (int i = 0; i < 6; i++) {
            shop.net.store(Items.MILK_BUCKET, 1);
        }
        long worth = shop.worth();
        shop.ask(Items.CAKE, 2, job -> {
            h.assertTrue(job != null, "no job at stage " + stage);
            shop.after(STAGES[stage], () -> {
                equal(h, worth, shop.worth());
                what.accept(shop);
                equal(h, worth, shop.worth());
                boolean[] on = new boolean[1];
                shop.when(() -> shop.quiet() && shop.making().makeable().size() == 3, () -> {
                    equal(h, worth, shop.worth());
                    for (var entry : shop.net.storm().contents().vault().entries()) {
                        equal(h, 0L, shop.net.storm().contents().vault().promised(entry.key()));
                    }
                    on[0] = true;
                    atEveryStage(shop, stage + 1, what);
                });
                shop.after(2500, () -> h.assertTrue(on[0], "stage " + stage + " never ends: " + shop.told()));
            });
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 30_000)
    public static void calledOffAtEveryStage(GameTestHelper h) {
        Shop shop = bakery(h, 20);
        shop.knows(3, () -> atEveryStage(shop, 0, s -> List.copyOf(s.making().jobs().all()).forEach(job -> s.making().cancel(h.getLevel(), job))));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 30_000)
    public static void savedAndOpenedAtEveryStage(GameTestHelper h) {
        Shop shop = bakery(h, 40);
        shop.knows(3, () -> atEveryStage(shop, 0, s -> {
            var registries = h.getLevel().registryAccess();
            s.net.storm().loadWithComponents(s.net.storm().saveWithFullMetadata(registries), registries);
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 30_000)
    public static void theHeartBrokenAtEveryStage(GameTestHelper h) {
        Shop shop = bakery(h, 60);
        shop.knows(3, () -> atEveryStage(shop, 0, s -> {
            s.net.packAndPlace();
            s.rejoin();
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 1500)
    public static void aFurnaceAnswersThroughAnotherSpout(GameTestHelper h) {
        Shop shop = new Shop(h, 82);
        BlockPos furnace = shop.net.heart.offset(6, 0, 0);
        h.setBlock(furnace, Blocks.FURNACE);
        shop.net.items(furnace).insertItem(1, new ItemStack(Items.COAL, 8), false);
        shop.device(furnace, List.of(some(Items.RAW_IRON, 1)), List.of(some(Items.IRON_INGOT, 1)));
        h.setBlock(furnace.below(), Blocks.HOPPER);
        BlockPos chest = shop.net.chest(6, -2, 0);
        shop.net.reach(chest.west(), Direction.EAST, Sigil.DRAW);
        shop.net.store(Items.RAW_IRON, 9);
        long worth = shop.worth();
        shop.knows(1, () -> shop.ask(Items.IRON_INGOT, 3, job -> {
            h.assertTrue(job != null, "no job");
            shop.soon(1200, () -> {
                h.assertTrue(shop.quiet(), shop.told());
                equal(h, 3L, shop.net.stored(Items.IRON_INGOT));
                equal(h, 6L, shop.net.stored(Items.RAW_IRON));
                equal(h, worth, shop.worth());
            });
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void aDeviceThatNeverDelivers(GameTestHelper h) {
        Shop shop = new Shop(h, 90);
        int patience = Config.MAKING_PATIENCE.get();
        Config.MAKING_PATIENCE.set(100);
        BlockPos chest = shop.net.chest(6, 0, 0);
        BlockPos spout = shop.device(chest, List.of(some(Items.COBBLESTONE, 4)), List.of(some(Items.DIAMOND, 1)));
        shop.net.store(Items.COBBLESTONE, 30);
        shop.knows(1, () -> shop.ask(Items.DIAMOND, 2, job -> {
            h.assertTrue(job != null, "no job");
            shop.when(() -> shop.net.spoutAt(spout).waitsFor() == Wait.SILENT, () -> {
                Config.MAKING_PATIENCE.set(patience);
                equal(h, 8, shop.net.in(chest, Items.COBBLESTONE));
                equal(h, 22L, shop.net.stored(Items.COBBLESTONE));
                equal(h, Wait.SILENT.message(), shop.making().why(h.getLevel(), job, job.tasks().getFirst()));
                shop.making().cancel(h.getLevel(), job);
                shop.soon(1200, () -> {
                    h.assertTrue(shop.quiet(), shop.told());
                    equal(h, 30L, shop.net.stored(Items.COBBLESTONE));
                });
            });
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void twoWantTheLast(GameTestHelper h) {
        Shop shop = bakery(h, 100);
        shop.knows(3, () -> shop.plan(Items.SUGAR, 15, first -> shop.plan(Items.SUGAR, 15, second -> {
            equal(h, Plan.Outcome.READY, second.outcome());
            h.assertTrue(shop.making().begin(first, shop.net.player.getUUID(), null) != null, "no first");
            h.assertTrue(shop.making().begin(second, shop.net.player.getUUID(), null) == null, "promised twice");
            BlockPos chest = shop.net.chest(0, 0, 6);
            shop.places.add(chest);
            shop.net.reach(chest.above(), Direction.DOWN, Sigil.KEEP, StreamTests.item(Items.SUGAR_CANE));
            shop.soon(1200, () -> {
                h.assertTrue(shop.quiet(), shop.told());
                equal(h, 15L, shop.net.stored(Items.SUGAR));
                equal(h, 5, shop.net.in(chest, Items.SUGAR_CANE));
            });
        })));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void recipesThatGoRoundInACircle(GameTestHelper h) {
        Shop shop = new Shop(h, 120);
        ItemStack wheat = new ItemStack(Items.WHEAT);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.HAY_BLOCK));
        shop.engine(-8, 0, 0, TTAspects.FABRICO, wheat, wheat, wheat, wheat, wheat, wheat, wheat, wheat, wheat);
        shop.net.store(Items.WHEAT, 5);
        shop.knows(2, () -> shop.plan(Items.WHEAT, 9, plan -> {
            equal(h, Plan.Outcome.MISSING, plan.outcome());
            h.succeed();
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3000)
    public static void keepsANumberInStock(GameTestHelper h) {
        Shop shop = new Shop(h, 130);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        shop.net.store(Items.SUGAR_CANE, 30);
        shop.net.spoutAt(shop.spouts.getFirst()).setMaking(shop.net.player, List.of(), List.of(), 8);
        BooleanSupplier has = () -> shop.quiet() && shop.net.stored(Items.SUGAR) == 8;
        shop.when(has, () -> {
            shop.net.storm().extract(shop.net.storm().contents().vault().entry(key(Items.SUGAR)).id(), 5);
            shop.when(has, () -> shop.after(100, () -> {
                equal(h, 8L, shop.net.stored(Items.SUGAR));
                equal(h, 17L, shop.net.stored(Items.SUGAR_CANE));
                h.succeed();
            }));
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void sendsForWhatIsOffered(GameTestHelper h) {
        Shop shop = new Shop(h, 140);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        BlockPos chest = shop.net.chest(0, 0, 6, new ItemStack(Items.SUGAR_CANE, 10));
        shop.places.add(chest);
        shop.net.reach(chest.above(), Direction.DOWN, Sigil.OFFER);
        shop.net.store(Items.SUGAR_CANE, 3);
        shop.when(() -> shop.making().makeable().size() == 1 && !shop.net.storm().streams().offers().amounts().isEmpty(),
                () -> shop.ask(Items.SUGAR, 7, job -> {
                    h.assertTrue(job != null, "no job");
                    shop.soon(1200, () -> {
                        h.assertTrue(shop.quiet(), shop.told());
                        equal(h, 7L, shop.net.stored(Items.SUGAR));
                        equal(h, 6, shop.net.in(chest, Items.SUGAR_CANE));
                    });
                }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void grindsInManySteps(GameTestHelper h) {
        Shop shop = new Shop(h, 150);
        shop.engine(8, 0, 0, TTAspects.PERDITIO);
        shop.net.store(Items.COBBLESTONE, 20);
        shop.when(() -> shop.making().makeable().containsValue(key(Items.SAND)), () -> shop.ask(Items.SAND, 5, job -> {
            h.assertTrue(job != null, "no job");
            shop.soon(1200, () -> {
                h.assertTrue(shop.quiet(), shop.told());
                equal(h, 5L, shop.net.stored(Items.SAND));
                equal(h, 15L, shop.net.stored(Items.COBBLESTONE));
            });
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 30_000)
    public static void theDevicesOpenedAnewAtEveryStage(GameTestHelper h) {
        Shop shop = bakery(h, 190);
        shop.knows(3, () -> atEveryStage(shop, 0, s -> {
            s.places.forEach(place -> MooringTests.reload(h, place));
            s.spouts.forEach(spout -> MooringTests.reload(h, spout));
        }));
    }

    /** The job waits for a Spout that is gone, and ends with nothing lost when it is called off. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 30_000)
    public static void theSpoutsBrokenAtEveryStage(GameTestHelper h) {
        Shop shop = bakery(h, 206);
        shop.knows(3, () -> atEveryStage(shop, 0, s -> {
            List<BlockPos> spouts = List.copyOf(s.spouts);
            spouts.forEach(s.net::breakSpout);
            List.copyOf(s.making().jobs().all()).forEach(job -> {
                job.tasks().forEach(task -> equal(h, "message.thaumation.making.gone", said(s.making().why(h.getLevel(), job, task))));
                s.making().cancel(h.getLevel(), job);
            });
            for (BlockPos spout : spouts) {
                s.net.afresh();
                s.net.reach(spout, Direction.SOUTH, Sigil.MAKE);
            }
        }));
    }

    private static String said(Component text) {
        return ((TranslatableContents) text.getContents()).getKey();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 400)
    public static void nothingIsMadeWhereThePlayerMayNot(GameTestHelper h) {
        Shop shop = new Shop(h, 222);
        BlockPos chest = shop.net.chest(6, 0, 0);
        ZephyrTests.refusing(Set.of(h.absolutePos(chest)), new ArrayList<>(),
                () -> shop.device(chest, List.of(some(Items.RAW_IRON, 1)), List.of(some(Items.IRON_INGOT, 1))));
        shop.net.store(Items.RAW_IRON, 5);
        shop.after(100, () -> {
            equal(h, Wait.FORBIDDEN, shop.net.spoutAt(shop.spouts.getFirst()).waitsFor());
            equal(h, Map.of(), shop.making().makeable());
            equal(h, 0, shop.net.in(chest, Items.RAW_IRON));
            h.succeed();
        });
    }

    /** Crystals come from the storm, vis from the air, and what the owner knows from the owner. */
    @GameTest(template = "empty", batch = "making_arcane", timeoutTicks = 2400)
    public static void arcaneWorkInAJob(GameTestHelper h) {
        Shop shop = new Shop(h, 230);
        ItemStack brass = ResearchTests.tagged("c:plates/brass"), tube = new ItemStack(TTBlocks.TUBE.get());
        ItemStack wood = ResearchTests.tagged("c:planks/greatwood");
        ItemStack[] recipe = {brass, new ItemStack(TTItems.MECHANISM_COMPLEX.get()), brass, tube, new ItemStack(TTBlocks.JAR_NORMAL.get()), tube,
                wood, new ItemStack(TTBlocks.STONE_ARCANE.get()), wood};
        BlockPos at = shop.net.heart.offset(8, 0, 0);
        ServerPlayer owner = StorageTests.player(h, GameType.SURVIVAL);
        EssentiaEngineBlockEntity engine = EngineTests.place(h, at, owner);
        EngineTests.fill(h, engine, TTAspects.FABRICO);
        EngineTests.show(h, engine, recipe);
        BlockPos spout = shop.net.reach(at.north(), Direction.SOUTH, Sigil.MAKE);
        EngineTests.calm(h, at, 400);
        for (ItemStack part : recipe) {
            shop.net.storm().insert(part.copyWithCount(2));
        }
        for (var aspect : List.of(TTAspects.IGNIS, TTAspects.AER, TTAspects.ORDO)) {
            shop.net.storm().insert(EssentiaCrystalAccess.create(MooringTests.aspect(h, aspect), 4));
        }
        Item wanted = Thaumation.ESSENTIA_ENGINE_ITEM.get();
        // The air recovers meanwhile, so only what it loses counts.
        float[] vis = {AuraHelper.getVis(h.getLevel(), h.absolutePos(at)), 0};
        shop.when(() -> {
            float now = AuraHelper.getVis(h.getLevel(), h.absolutePos(at));
            vis[1] += Math.max(0, vis[0] - now);
            vis[0] = now;
            return false;
        }, () -> {
        });
        shop.after(40, () -> {
            equal(h, Map.of(), shop.making().makeable());
            EngineTests.present(h, owner, true);
            ResourceLocation entry = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "essentia_engine");
            PlayerResearchAccess.of(owner).learn(entry);
            ResearchManager.complete(owner, entry);
            shop.knows(1, () -> shop.ask(wanted, 2, job -> {
                h.assertTrue(job != null, "no job");
                // The Engine remembers what its owner knew.
                EngineTests.present(h, owner, false);
                shop.soon(1600, () -> {
                    h.assertTrue(shop.quiet(), shop.told());
                    equal(h, 2L, shop.net.stored(wanted));
                    equal(h, 4, shop.net.storm().contents().vault().entries().size());
                    h.assertTrue(vis[1] > 240 && vis[1] < 280, "it paid " + vis[1] + " vis");
                });
            }));
        });
    }

    @GameTest(template = "empty", batch = "making_air", timeoutTicks = 2400)
    public static void aJobWaitsForTheGovernor(GameTestHelper h) {
        Shop shop = new Shop(h, 240);
        EssentiaEngineBlockEntity engine = shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        BlockPos at = shop.places.getFirst();
        shop.net.store(Items.SUGAR_CANE, 20);
        EngineTests.flux(h, at, Config.ENGINE_FLUX_STOP.get() + .05);
        long worth = shop.worth();
        shop.knows(1, () -> shop.ask(Items.SUGAR, 20, job -> {
            h.assertTrue(job != null, "no job");
            shop.when(() -> said(shop.making().why(h.getLevel(), job, job.tasks().getFirst())).equals(said(EngineState.FLUX.message())), () -> {
                long made = job.made();
                shop.after(100, () -> {
                    equal(h, made, job.made());
                    equal(h, worth, shop.worth());
                    EngineTests.calm(h, at, 400);
                    shop.soon(1600, () -> {
                        h.assertTrue(shop.quiet(), shop.told());
                        equal(h, 20L, shop.net.stored(Items.SUGAR));
                    });
                });
            });
        }));
    }

    /** Writes what twenty jobs at once cost the server in each tick. Alone in its batch, so that nothing else is counted. */
    @GameTest(template = "empty", batch = "making_speed", timeoutTicks = 12_000)
    public static void twentyJobsAtOnce(GameTestHelper h) {
        Shop shop = bakery(h, 260);
        shop.net.store(Items.SUGAR_CANE, 400);
        shop.net.store(Items.HAY_BLOCK, 200);
        ServerTicks ticks = new ServerTicks();
        long worth = shop.worth();
        shop.knows(3, () -> {
            ticks.start("none");
            shop.after(200, () -> {
                ticks.finish();
                for (int i = 0; i < 20; i++) {
                    Item item = List.of(Items.CAKE, Items.SUGAR, Items.WHEAT).get(i % 3);
                    shop.ask(item, item == Items.CAKE ? 1 : item == Items.SUGAR ? 5 : 18, job -> h.assertTrue(job != null, "no job for " + item));
                }
                shop.after(5, () -> {
                    equal(h, 20, shop.making().jobs().all().size());
                    ticks.start("twenty-jobs");
                });
                shop.after(205, ticks::finish);
                shop.after(210, () -> shop.soon(10_000, () -> {
                    shop.refuel();
                    h.assertTrue(shop.quiet(), shop.told());
                    equal(h, worth, shop.worth());
                    equal(h, 7L, shop.net.stored(Items.CAKE));
                }));
            });
        });
    }

    private static EddyMenu look(Shop shop) {
        Net net = shop.net;
        net.afresh();
        BlockPos at = shop.h.absolutePos(net.heart);
        net.player.moveTo(at.getX(), at.getY() + 1, at.getZ());
        EddyMenu menu = new EddyMenu(1, net.player.getInventory(), at);
        net.player.containerMenu = menu;
        menu.broadcastChanges();
        return menu;
    }

    /** What the screen does: pick one and a number, see the plan, agree, watch, and call off. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void nothingBeginsBeforeThePlayerAgrees(GameTestHelper h) {
        Shop shop = bakery(h, 160);
        shop.knows(3, () -> {
            EddyMenu menu = look(shop);
            equal(h, 3, menu.makeable().size());
            int cake = menu.makeable().entrySet().stream().filter(e -> e.getValue().is(Items.CAKE)).findFirst().orElseThrow().getKey();
            new MakingActionPayload(1, Action.PLAN, cake, 9).run(shop.net.player);
            new MakingActionPayload(1, Action.PLAN, cake, 1).run(shop.net.player);
            new MakingActionPayload(1, Action.PLAN, cake, 2).run(shop.net.player);
            new MakingActionPayload(1, Action.BEGIN, 1, 0).run(shop.net.player);
            shop.when(() -> menu.making().shown() != null, () -> {
                PlanPayload plan = menu.making().shown();
                equal(h, 2, plan.amount());
                equal(h, Answer.READY, plan.answer());
                equal(h, Set.of("4 Sugar", "9 Wheat", "2 Cake"), plan.lines().stream().filter(line -> line.part() == Part.MAKES)
                        .map(line -> line.count() + " " + line.stack().getHoverName().getString()).collect(Collectors.toSet()));
                equal(h, 4L, plan.lines().stream().filter(line -> line.part() == Part.TAKES).count());
                h.assertTrue(shop.making().jobs().isEmpty(), "began by itself");
                new MakingActionPayload(1, Action.BEGIN, plan.serial() - 1, 0).run(shop.net.player);
                h.assertTrue(shop.making().jobs().isEmpty(), "began something else");
                new MakingActionPayload(1, Action.BEGIN, plan.serial(), 0).run(shop.net.player);
                equal(h, Answer.BEGUN, menu.making().shown().answer());
                equal(h, 1, menu.making().jobs().size());
                shop.after(40, () -> {
                    menu.broadcastChanges();
                    new MakingActionPayload(1, Action.CALL_OFF, menu.making().jobs().getFirst().id(), 0).run(shop.net.player);
                    h.assertTrue(shop.making().jobs().all().stream().allMatch(Job::ending), "goes on");
                    shop.soon(1200, () -> h.assertTrue(shop.quiet(), shop.told()));
                });
            });
        });
    }

    /** A workshop so far from its storm that either can be unloaded while the other goes on. */
    /** Land is loaded and put away at its own pace, not at that of a test server in a hurry. What the storm does has its own limit. */
    private static final int LAND_TAKES_TIME = 60_000;

    private static final class FarShop {
        private static final int AWAY = 112;

        final Shop shop;
        final BlockPos engine;

        FarShop(GameTestHelper h) {
            shop = new Shop(h, 60);
            engine = shop.net.heart.offset(-AWAY, 0, 0);
            load(engine, true);
            EssentiaEngineBlockEntity there = EngineTests.ready(h, engine, TTAspects.FABRICO);
            EngineTests.show(h, there, new ItemStack(Items.SUGAR_CANE));
            shop.engines.add(there);
            shop.places.add(engine);
            shop.net.afresh();
            BlockPos before = shop.net.heart;
            for (int x = 14; x < AWAY; x += 14) {
                load(shop.net.heart.offset(-x, 0, 0), true);
                BlockPos ring = shop.net.ring(-x, 0, -1);
                shop.net.touch(before, ring);
                before = ring;
            }
            shop.net.set(engine.north(), Direction.SOUTH, Sigil.MAKE);
            shop.net.afresh();
            shop.net.touch(before, engine.north());
            shop.spouts.add(engine.north());
            shop.net.store(Items.SUGAR_CANE, 40);
        }

        void load(BlockPos place, boolean loaded) {
            ChunkPos chunk = new ChunkPos(shop.h.absolutePos(place));
            shop.h.getLevel().setChunkForced(chunk.x, chunk.z, loaded);
        }

        /** The Engine's chunk, and those around it that would keep it awake. */
        void leave() {
            for (int x = -32; x <= 32; x += 16) {
                load(engine.offset(x, 0, 0), false);
            }
        }

        boolean there() {
            return shop.h.getLevel().isLoaded(shop.h.absolutePos(engine));
        }
    }

    /** The far end goes away in the middle of a job and comes back, and the job goes on. */
    @GameTest(template = "empty", batch = "making_far", timeoutTicks = LAND_TAKES_TIME)
    public static void theDeviceIsUnloadedForAWhile(GameTestHelper h) {
        whileAway(h, 20, (far, job) -> {
        }, shop -> equal(h, 30L, shop.net.stored(Items.SUGAR)));
    }

    /** Called off while the far end is away: what lies there comes home once it is back. */
    @GameTest(template = "empty", batch = "making_far_off", timeoutTicks = LAND_TAKES_TIME)
    public static void calledOffWhileTheDeviceIsAway(GameTestHelper h) {
        whileAway(h, 1000, (far, job) -> far.shop.making().cancel(h.getLevel(), job), shop -> {
            equal(h, 40L, shop.net.stored(Items.SUGAR) + shop.net.stored(Items.SUGAR_CANE));
            h.assertTrue(shop.net.stored(Items.SUGAR) < 30, "it was made all the same");
        });
    }

    /** The whole workshop goes away with its Heart, and goes on from where it was. */
    @GameTest(template = "empty", batch = "making_gone", timeoutTicks = 6000)
    public static void theHeartIsUnloadedForAWhile(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 60, -200);
        GyreTests.ChunkHold all = new GyreTests.ChunkHold(h, heart.offset(-24, 0, -24), heart.offset(24, 0, 24));
        all.hold(true);
        Shop shop = new Shop(h, heart);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        shop.net.store(Items.SUGAR_CANE, 40);
        long worth = shop.worth();
        shop.knows(1, () -> shop.ask(Items.SUGAR, 30, job -> {
            h.assertTrue(job != null, "no job");
            shop.when(() -> shop.net.stored(Items.SUGAR) >= 3 && !job.tasks().getFirst().travelling().isEmpty(), () -> {
                equal(h, worth, shop.worth());
                all.hold(false);
                shop.when(() -> !h.getLevel().isLoaded(h.absolutePos(heart)), () -> shop.after(40, () -> {
                    all.hold(true);
                    equal(h, worth, shop.worth());
                    equal(h, 1, shop.making().jobs().all().size());
                    shop.soon(4000, () -> {
                        h.assertTrue(shop.quiet(), shop.told());
                        equal(h, worth, shop.worth());
                        equal(h, 30L, shop.net.stored(Items.SUGAR));
                        equal(h, 10L, shop.net.stored(Items.SUGAR_CANE));
                        all.hold(false);
                    });
                }));
            });
        }));
    }

    private static void whileAway(GameTestHelper h, int ticks, BiConsumer<FarShop, Job<ItemKey, BlockPos>> meanwhile, Consumer<Shop> after) {
        FarShop far = new FarShop(h);
        Shop shop = far.shop;
        long worth = shop.worth();
        shop.knows(1, () -> shop.ask(Items.SUGAR, 30, job -> {
            h.assertTrue(job != null, "no job");
            shop.when(() -> shop.net.stored(Items.SUGAR) >= 3, () -> {
                equal(h, worth, shop.worth());
                far.leave();
                shop.when(() -> !far.there(), () -> {
                    meanwhile.accept(far, job);
                    boolean[] woken = {false};
                    long until = h.getTick() + ticks;
                    shop.when(() -> {
                        woken[0] |= h.getTick() < until && far.there();
                        return h.getTick() >= until;
                    }, () -> h.assertTrue(!woken[0], "the storm wakes land that is put away"));
                    shop.after(ticks, () -> {
                        h.assertTrue(!shop.making().jobs().isEmpty(), "the job was given up");
                        far.load(far.engine, true);
                        shop.soon(4000, () -> {
                            h.assertTrue(far.there() && shop.quiet(), shop.told());
                            equal(h, worth, shop.worth());
                            after.accept(shop);
                        });
                    });
                });
            });
        }));
    }

    /** What the plan counted on goes before the player agrees, so they see another plan first. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 2000)
    public static void anotherPlanNeedsAnotherYes(GameTestHelper h) {
        Shop shop = new Shop(h, 280);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        shop.net.store(Items.SUGAR_CANE, 5);
        shop.knows(1, () -> {
            EddyMenu menu = look(shop);
            MakingView view = menu.making();
            int sugar = menu.makeable().keySet().iterator().next();
            new MakingActionPayload(1, Action.PLAN, sugar, 5).run(shop.net.player);
            shop.when(() -> view.shown() != null, () -> {
                int first = view.shown().serial();
                shop.net.storm().extract(shop.net.storm().contents().vault().entry(key(Items.SUGAR_CANE)).id(), 1);
                new MakingActionPayload(1, Action.BEGIN, first, 0).run(shop.net.player);
                equal(h, Answer.CHANGED, view.shown().answer());
                new MakingActionPayload(1, Action.BEGIN, first, 0).run(shop.net.player);
                shop.when(() -> view.shown().answer() == Answer.MISSING, () -> {
                    h.assertTrue(view.changed(), "nobody is told");
                    shop.net.store(Items.SUGAR_CANE, 1);
                    new MakingActionPayload(1, Action.BEGIN, view.shown().serial(), 0).run(shop.net.player);
                    new MakingActionPayload(1, Action.BEGIN, first, 0).run(shop.net.player);
                    h.assertTrue(shop.making().jobs().isEmpty(), "it began");
                    h.succeed();
                });
            });
        });
    }

    /** A Spout that keeps a number in stock gives up what its Engine no longer makes, and keeps the new thing instead. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3000)
    public static void anEngineShownSomethingElse(GameTestHelper h) {
        Shop shop = new Shop(h, 290);
        EssentiaEngineBlockEntity engine = shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        shop.net.store(Items.SUGAR_CANE, 30);
        shop.net.store(Items.HAY_BLOCK, 5);
        shop.net.spoutAt(shop.spouts.getFirst()).setMaking(shop.net.player, List.of(), List.of(), 20);
        long worth = shop.worth();
        shop.when(() -> shop.net.stored(Items.SUGAR) >= 2, () -> {
            EngineTests.show(h, shop.net.player, engine, new ItemStack(Items.HAY_BLOCK));
            shop.soon(2500, () -> {
                equal(h, 27L, shop.net.stored(Items.WHEAT));
                h.assertTrue(shop.quiet(), shop.told());
                equal(h, worth, shop.worth() + shop.net.player.getInventory().countItem(Items.SUGAR_CANE));
            });
        });
    }

    /** What is promised to a job goes to nobody else, and whoever reaches for it is told. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3000)
    public static void promisedItemsStayPromised(GameTestHelper h) {
        Shop shop = new Shop(h, 300);
        shop.engine(8, 0, 0, TTAspects.FABRICO, new ItemStack(Items.SUGAR_CANE));
        shop.net.store(Items.SUGAR_CANE, 22);
        BlockPos chest = shop.net.chest(0, 0, 6);
        shop.places.add(chest);
        shop.knows(1, () -> shop.ask(Items.SUGAR, 20, job -> {
            h.assertTrue(job != null, "no job");
            BlockPos keeper = shop.net.reach(chest.above(), Direction.DOWN, Sigil.KEEP, Choice.of(key(Items.SUGAR_CANE)));
            shop.net.spoutAt(keeper).setAmount(shop.net.player, 30);
            EddyMenu menu = look(shop);
            int cane = shop.net.storm().contents().vault().entry(key(Items.SUGAR_CANE)).id();
            shop.when(() -> shop.net.spoutAt(keeper).waitsFor() == Wait.PROMISED, () -> {
                menu.broadcastChanges();
                menu.act(SearchActionPayload.Action.TAKE_STACK, cane);
                equal(h, 0, shop.net.player.getInventory().countItem(Items.SUGAR_CANE));
                shop.soon(2500, () -> {
                    h.assertTrue(shop.quiet(), shop.told());
                    equal(h, 2, shop.net.in(chest, Items.SUGAR_CANE));
                    equal(h, 20L, shop.net.stored(Items.SUGAR));
                });
            });
        }));
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 200)
    public static void aSpoutIsShownWhatGoesInAndWhatComesOut(GameTestHelper h) {
        Shop shop = new Shop(h, 176);
        BlockPos chest = shop.net.chest(6, 0, 0);
        BlockPos at = shop.device(chest, List.of(), List.of());
        SpoutMenu menu = new SpoutMenu(1, shop.net.player.getInventory(), h.absolutePos(at));
        touch(shop, menu, new ItemStack(Items.COBBLESTONE, 4), 3);
        touch(shop, menu, new ItemStack(Items.STICK, 1), 1);
        touch(shop, menu, new ItemStack(Items.DIAMOND, 2), SpoutMenu.FIRST_GIVES);
        touch(shop, menu, new ItemStack(Items.BUCKET, 1), SpoutMenu.FIRST_GIVES + 2);
        int plusOne = 3;
        touch(shop, menu, ItemStack.EMPTY, SpoutMenu.FIRST_NUMBER + plusOne);
        touch(shop, menu, ItemStack.EMPTY, SpoutMenu.FIRST_NUMBER + SpoutMenu.STEPS.length + plusOne - 1);
        touch(shop, menu, ItemStack.EMPTY, SpoutMenu.FIRST_NUMBER + SpoutMenu.STOCK * SpoutMenu.STEPS.length + plusOne + 1);
        var spout = shop.net.spoutAt(at);
        equal(h, List.of(some(Items.COBBLESTONE, 5)), spout.takes());
        equal(h, List.of(some(Items.DIAMOND, 2), some(Items.BUCKET, 1)), spout.gives());
        equal(h, 10, spout.stock());
        var registries = h.getLevel().registryAccess();
        spout.loadWithComponents(spout.saveWithFullMetadata(registries), registries);
        equal(h, List.of(some(Items.COBBLESTONE, 5)), spout.takes());
        equal(h, List.of(some(Items.DIAMOND, 2), some(Items.BUCKET, 1)), spout.gives());
        equal(h, 10, spout.stock());
        h.succeed();
    }

    private static void touch(Shop shop, SpoutMenu menu, ItemStack carried, int button) {
        menu.setCarried(carried);
        shop.h.assertTrue(menu.clickMenuButton(shop.net.player, button), "no button " + button);
    }
}
