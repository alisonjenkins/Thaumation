package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Thaumation;
import thaumation.block.OvenBlock;
import thaumation.block.OvenPartBlock;
import thaumation.oven.Cell;
import thaumation.oven.OvenBlockEntity;
import thaumation.oven.OvenState;
import thaumation.oven.Was;
import thaumation.stream.Sigil;

/** The Oven: its 27 blocks, and what it bakes. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class OvenTests {
    private static final BlockPos FIRE = new BlockPos(5, 4, 5);
    private static final BlockPos CHIMNEY = FIRE.above();
    private static final ResourceLocation ENTRY = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "oven");

    private OvenTests() {
    }

    // ---- its 27 blocks ----

    private static void lay(GameTestHelper h, BlockPos fire, Direction front) {
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            h.setBlock(Cell.from(fire, cell), cell == Cell.FIRE ? Blocks.CAMPFIRE : Was.at(cell, front).block);
        }
    }

    private static ServerPlayer learned(GameTestHelper h) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        PlayerResearchAccess.of(player).learn(ENTRY);
        ResearchManager.complete(player, ENTRY);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TTItems.SALIS_MUNDUS.get(), 64));
        return player;
    }

    private static boolean awake(GameTestHelper h, BlockPos fire) {
        return h.getLevel().getBlockEntity(h.absolutePos(fire)) instanceof OvenBlockEntity oven && oven.state() != OvenState.WAKING;
    }

    private static OvenBlockEntity oven(GameTestHelper h, BlockPos fire) {
        return h.getBlockEntity(fire);
    }

    /** One that stands already, its mouth to the north. */
    private static OvenBlockEntity standing(GameTestHelper h, BlockPos fire) {
        ServerPlayer player = StorageTests.player(h, GameType.CREATIVE);
        player.setYRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Thaumation.OVEN_ITEM.get()));
        BlockPos floor = fire.below(2);
        BlockState before = h.getBlockState(floor);
        h.setBlock(floor, Blocks.STONE);
        BlockPos at = h.absolutePos(floor);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
        h.setBlock(floor, before);
        h.assertBlockPresent(Thaumation.OVEN.get(), fire);
        equal(h, Direction.NORTH, OvenBlock.front(h.getBlockState(fire)));
        return oven(h, fire);
    }

    private static void comesApart(GameTestHelper h, BlockPos fire, Direction front, int but) {
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            if (cell != but) {
                h.assertBlockPresent(cell == Cell.FIRE ? Blocks.CAMPFIRE : Was.at(cell, front).block, Cell.from(fire, cell));
            }
        }
    }

    private static void wakes(GameTestHelper h, Direction front, int touched) {
        lay(h, FIRE, front);
        h.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        MooringTests.use(h, learned(h), Cell.from(FIRE, touched));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(awake(h, FIRE), "it does not wake")).thenExecute(() -> {
            equal(h, front, OvenBlock.front(h.getBlockState(FIRE)));
            for (int cell = 0; cell < Cell.COUNT; cell++) {
                h.assertBlockPresent(cell == Cell.FIRE ? Thaumation.OVEN.get() : Thaumation.OVEN_PART.get(), Cell.from(FIRE, cell));
            }
            h.setBlock(Cell.from(FIRE, 0), Blocks.AIR);
            comesApart(h, FIRE, front, 0);
            h.assertTrue(!h.getBlockState(FIRE).getValue(CampfireBlock.LIT), "the campfire was not lit before");
        }).thenSucceed();
    }

    @GameTest(template = "hall", batch = "oven")
    public static void wakesToTheNorth(GameTestHelper h) {
        wakes(h, Direction.NORTH, 0);
    }

    @GameTest(template = "hall", batch = "oven")
    public static void wakesToTheEast(GameTestHelper h) {
        wakes(h, Direction.EAST, Cell.CHIMNEY);
    }

    @GameTest(template = "hall", batch = "oven")
    public static void wakesToTheSouth(GameTestHelper h) {
        wakes(h, Direction.SOUTH, 26);
    }

    @GameTest(template = "hall", batch = "oven")
    public static void wakesToTheWest(GameTestHelper h) {
        wakes(h, Direction.WEST, 12);
    }

    @GameTest(template = "hall", timeoutTicks = 1500, batch = "oven")
    public static void aWrongBlockKeepsItAsleep(GameTestHelper h) {
        ServerPlayer player = learned(h);
        var sequence = h.startSequence();
        for (int cell = 0; cell < Cell.COUNT; cell++) {
            int wrong = cell;
            sequence.thenExecute(() -> {
                lay(h, FIRE, Direction.NORTH);
                h.setBlock(Cell.from(FIRE, wrong), wrong % 2 == 0 ? Blocks.AIR : Blocks.DIRT);
                MooringTests.use(h, player, Cell.from(FIRE, wrong == 0 ? 1 : 0));
            }).thenExecuteAfter(12, () -> h.assertBlockNotPresent(Thaumation.OVEN.get(), FIRE));
        }
        sequence.thenExecute(() -> {
            lay(h, FIRE, Direction.NORTH);
            MooringTests.use(h, StorageTests.player(h, GameType.SURVIVAL), Cell.from(FIRE, 0));
            ServerPlayer unread = StorageTests.player(h, GameType.SURVIVAL);
            unread.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TTItems.SALIS_MUNDUS.get()));
            MooringTests.use(h, unread, Cell.from(FIRE, 0));
        }).thenExecuteAfter(12, () -> h.assertBlockNotPresent(Thaumation.OVEN.get(), FIRE)).thenSucceed();
    }

    /** Somebody puts another block there while the dust is at work. */
    @GameTest(template = "hall", batch = "oven")
    public static void aBlockChangedWhileItWakes(GameTestHelper h) {
        lay(h, FIRE, Direction.NORTH);
        MooringTests.use(h, learned(h), Cell.from(FIRE, 0));
        h.setBlock(Cell.from(FIRE, 20), Blocks.GOLD_BLOCK);
        h.startSequence().thenExecuteAfter(40, () -> {
            comesApart(h, FIRE, Direction.NORTH, 20);
            h.assertBlockPresent(Blocks.GOLD_BLOCK, Cell.from(FIRE, 20));
        }).thenSucceed();
    }

    private static int dropped(GameTestHelper h, Item item) {
        return h.getEntities(EntityType.ITEM, FIRE, 12).stream().filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    @GameTest(template = "hall", batch = "oven_break")
    public static void howeverItBreaksItGivesBackAll(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Map<String, Consumer<BlockPos>> ways = Map.of(
                "survival", pos -> MooringTests.breaks(h, pos, GameType.SURVIVAL),
                "creative", pos -> MooringTests.breaks(h, pos, GameType.CREATIVE),
                "explosion", pos -> h.getBlockState(pos).onExplosionHit(level, h.absolutePos(pos),
                        new Explosion(level, null, 0, 0, 0, 4, false, Explosion.BlockInteraction.DESTROY),
                        (stack, at) -> Block.popResource(level, at, stack)),
                "replaced", pos -> h.setBlock(pos, Blocks.STONE));
        ways.forEach((name, way) -> {
            for (int cell = 0; cell < Cell.COUNT; cell++) {
                h.killAllEntities();
                for (int c = 0; c < Cell.COUNT; c++) {
                    h.setBlock(Cell.from(FIRE, c), Blocks.AIR);
                }
                OvenBlockEntity oven = standing(h, FIRE);
                dish(h, oven, Items.CAKE);
                into(h, FIRE, new ItemStack(Items.SUGAR, 7));
                h.killAllEntities();
                BlockPos pos = Cell.from(FIRE, cell);
                way.accept(pos);
                String where = name + " at " + cell;
                h.assertTrue(dropped(h, Items.CAKE) == 1, where + " lost the dish");
                h.assertTrue(dropped(h, Items.SUGAR) == 7, where + " lost sugar");
                comesApart(h, FIRE, Direction.NORTH, cell);
                Item was = (cell == Cell.FIRE ? Blocks.CAMPFIRE : Was.at(cell, Direction.NORTH).block).asItem();
                if (!name.equals("explosion")) {
                    equal(h, name.equals("survival") ? 1 : 0, dropped(h, was));
                } else {
                    h.assertTrue(dropped(h, was) <= 1, where + " doubled a block");
                }
                h.assertTrue(dropped(h, Thaumation.OVEN_ITEM.get()) == 0, where + " dropped an Oven");
            }
        });
        h.killAllEntities();
        h.succeed();
    }

    @GameTest(template = "hall", batch = "oven_break")
    public static void aRealExplosionDoublesNothing(GameTestHelper h) {
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.CAKE);
        h.killAllEntities();
        Vec3 at = Vec3.atCenterOf(h.absolutePos(FIRE.above(2)));
        h.getLevel().explode(null, at.x, at.y, at.z, 4, Level.ExplosionInteraction.BLOCK);
        for (Block block : List.of(Blocks.BRICKS, Blocks.STONE_BRICKS, Blocks.BRICK_WALL, Blocks.STONE_BRICK_SLAB, Blocks.CAMPFIRE)) {
            int stand = 0;
            int laid = 0;
            for (int cell = 0; cell < Cell.COUNT; cell++) {
                stand += h.getBlockState(Cell.from(FIRE, cell)).is(block) ? 1 : 0;
                laid += (cell == Cell.FIRE ? Blocks.CAMPFIRE : Was.at(cell, Direction.NORTH).block) == block ? 1 : 0;
                h.assertBlockNotPresent(Thaumation.OVEN_PART.get(), Cell.from(FIRE, cell));
            }
            h.assertTrue(stand < Cell.COUNT && stand + dropped(h, block.asItem()) <= laid, block + " was doubled");
        }
        h.killAllEntities();
        h.succeed();
    }

    /** They touch, and each knows its own. */
    @GameTest(template = "hall", batch = "oven_break")
    public static void twoSideBySide(GameTestHelper h) {
        BlockPos left = FIRE.west(2);
        BlockPos right = left.east(3);
        standing(h, left);
        standing(h, right);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(awake(h, left) && awake(h, right), "not awake")).thenExecute(() -> {
            h.setBlock(right.west(), Blocks.AIR);
            h.assertBlockPresent(Blocks.CAMPFIRE, right);
            h.assertBlockPresent(Thaumation.OVEN.get(), left);
            h.assertBlockPresent(Thaumation.OVEN_PART.get(), left.east());
        }).thenExecuteAfter(25, () -> h.assertBlockPresent(Thaumation.OVEN.get(), left)).thenSucceed();
    }

    // ---- baking ----

    private static void dish(GameTestHelper h, OvenBlockEntity oven, Item dish) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dish));
        for (int i = 0; i < 2 && oven.state() == OvenState.WAKING; i++) {
            OvenBlockEntity.serverTick(h.getLevel(), oven.getBlockPos(), oven.getBlockState(), oven);
        }
        h.assertTrue(oven.use(player, InteractionHand.MAIN_HAND, 10), "it does not know " + dish);
        h.assertTrue(player.getMainHandItem().isEmpty() && oven.dish().is(dish), "the dish is not on the sill");
    }

    private static IItemHandler chimney(GameTestHelper h, BlockPos fire) {
        IItemHandler items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(fire.above()), Direction.UP);
        h.assertTrue(items != null, "nothing can be put down the chimney");
        return items;
    }

    private static ItemStack into(GameTestHelper h, BlockPos fire, ItemStack stack) {
        return chimney(h, fire).insertItem(0, stack, false);
    }

    private static IItemHandler chest(GameTestHelper h) {
        BlockPos pos = FIRE.north(2);
        h.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        return h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(pos), null);
    }

    private static int count(IItemHandler items, Item item) {
        int count = 0;
        for (int i = 0; i < items.getSlots(); i++) {
            count += items.getStackInSlot(i).is(item) ? items.getStackInSlot(i).getCount() : 0;
        }
        return count;
    }

    /** Takes in all that so many cakes need, except that milk does not stack, so that there is milk for one alone. */
    private static void cakes(GameTestHelper h, int cakes) {
        for (int i = 0; i < 3; i++) {
            h.assertTrue(into(h, FIRE, new ItemStack(Items.MILK_BUCKET)).isEmpty(), "it takes no milk");
        }
        h.assertTrue(into(h, FIRE, new ItemStack(Items.SUGAR, 2 * cakes)).isEmpty(), "it takes no sugar");
        h.assertTrue(into(h, FIRE, new ItemStack(Items.EGG, cakes)).isEmpty(), "it takes no egg");
        h.assertTrue(into(h, FIRE, new ItemStack(Items.WHEAT, 3 * cakes)).isEmpty(), "it takes no wheat");
    }

    private static void state(GameTestHelper h, OvenBlockEntity oven, OvenState state) {
        equal(h, state, oven.state());
    }

    @GameTest(template = "hall", timeoutTicks = 200, batch = "oven")
    public static void oneCake(GameTestHelper h) {
        EngineTests.calm(h, FIRE, 400);
        IItemHandler chest = chest(h);
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.CAKE);
        cakes(h, 1);
        equal(h, 1, into(h, FIRE, new ItemStack(Items.MILK_BUCKET)).getCount());
        equal(h, 5, into(h, FIRE, new ItemStack(Items.POTATO, 5)).getCount());
        IItemHandler chimney = chimney(h, FIRE);
        equal(h, 3, count(chimney, Items.MILK_BUCKET));
        for (int i = 0; i < chimney.getSlots(); i++) {
            h.assertTrue(chimney.extractItem(i, 64, false).isEmpty(), "something came back up the chimney");
        }
        int[] began = {0};
        h.startSequence().thenWaitUntil(() -> state(h, oven, OvenState.BAKING)).thenExecute(() -> began[0] = (int) h.getTick())
                .thenWaitUntil(() -> equal(h, 1, count(chest, Items.CAKE))).thenExecute(() -> {
                    long took = h.getTick() - began[0];
                    h.assertTrue(took >= 98 && took <= 102, "it took " + took + " ticks");
                    equal(h, 3, count(chest, Items.BUCKET));
                    equal(h, 1, oven.batches());
                    equal(h, 0, count(chimney, Items.WHEAT) + count(chimney, Items.EGG) + count(chimney, Items.SUGAR) + count(chimney, Items.MILK_BUCKET));
                    h.assertTrue(oven.dish().is(Items.CAKE), "it ate the dish");
                }).thenSucceed();
    }

    /** Milk does not stack, so bread is what there can be much of. */
    private static OvenBlockEntity bread(GameTestHelper h, int loaves) {
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.BREAD);
        h.assertTrue(into(h, FIRE, new ItemStack(Items.WHEAT, 3 * loaves)).isEmpty(), "it takes no wheat");
        return oven;
    }

    private static int wheat(GameTestHelper h) {
        return count(chimney(h, FIRE), Items.WHEAT);
    }

    /** Room for the cake, and then for two buckets of three, is not room. */
    @GameTest(template = "hall", timeoutTicks = 400, batch = "oven")
    public static void aFullChestStopsIt(GameTestHelper h) {
        EngineTests.calm(h, FIRE, 400);
        IItemHandler chest = chest(h);
        for (int i = 1; i < chest.getSlots(); i++) {
            chest.insertItem(i, new ItemStack(Items.DIRT, 64), false);
        }
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.CAKE);
        cakes(h, 1);
        h.startSequence().thenExecuteAfter(30, () -> {
            state(h, oven, OvenState.FULL);
            chest.extractItem(5, 64, false);
        }).thenWaitUntil(() -> state(h, oven, OvenState.BAKING)).thenExecuteAfter(20, () -> chest.insertItem(5, new ItemStack(Items.DIRT, 64), false))
                .thenWaitUntil(() -> state(h, oven, OvenState.FULL)).thenExecuteAfter(40, () -> {
                    equal(h, 3, count(chimney(h, FIRE), Items.MILK_BUCKET));
                    equal(h, 0, count(chest, Items.CAKE) + dropped(h, Items.CAKE) + dropped(h, Items.BUCKET));
                    chest.extractItem(5, 64, false);
                }).thenExecuteAfter(12, () -> {
                    equal(h, 1, count(chest, Items.CAKE));
                    equal(h, 3, count(chest, Items.BUCKET));
                    equal(h, 0, count(chimney(h, FIRE), Items.MILK_BUCKET));
                    equal(h, 26 * 64 - 64, count(chest, Items.DIRT));
                }).thenSucceed();
    }

    @GameTest(template = "hall", timeoutTicks = 300, batch = "oven")
    public static void aSignalLetsItFinishFirst(GameTestHelper h) {
        EngineTests.calm(h, FIRE, 400);
        IItemHandler chest = chest(h);
        OvenBlockEntity oven = bread(h, 4);
        BlockPos lever = FIRE.offset(2, -1, 1);
        h.startSequence().thenWaitUntil(() -> state(h, oven, OvenState.BAKING)).thenExecuteAfter(20, () -> h.setBlock(lever, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> state(h, oven, OvenState.SIGNAL)).thenExecuteAfter(30, () -> {
                    state(h, oven, OvenState.SIGNAL);
                    equal(h, 1, count(chest, Items.BREAD));
                    equal(h, 9, wheat(h));
                    h.setBlock(lever, Blocks.AIR);
                }).thenWaitUntil(() -> state(h, oven, OvenState.BAKING)).thenSucceed();
    }

    @GameTest(template = "hall", timeoutTicks = 800, batch = "oven_air")
    public static void theAirAroundIt(GameTestHelper h) {
        BlockPos at = h.absolutePos(FIRE);
        ServerLevel level = h.getLevel();
        EngineTests.calm(h, FIRE, 400);
        IItemHandler chest = chest(h);
        OvenBlockEntity oven = bread(h, 64);
        float[] vis = {0};
        int[] began = {0};
        h.startSequence().thenWaitUntil(() -> state(h, oven, OvenState.BAKING)).thenExecute(() -> {
            vis[0] = AuraHelper.getVis(level, at);
            EngineTests.flux(h, FIRE, 0.5);
        }).thenWaitUntil(() -> state(h, oven, OvenState.FLUX)).thenExecuteAfter(30, () -> {
            state(h, oven, OvenState.FLUX);
            equal(h, 1, count(chest, Items.BREAD));
            equal(h, 63 * 3, wheat(h));
            EngineTests.calm(h, FIRE, 0);
            AuraHelper.drainVis(level, at, 100_000, false);
            vis[0] = AuraHelper.getVis(level, at);
        }).thenWaitUntil(() -> state(h, oven, OvenState.SLOW)).thenExecute(() -> began[0] = (int) h.getTick())
                .thenWaitUntil(() -> equal(h, 2, count(chest, Items.BREAD))).thenExecute(() -> {
                    long took = h.getTick() - began[0];
                    h.assertTrue(took >= 198 && took <= 202, "without vis it took " + took + " ticks");
                    h.assertTrue(AuraHelper.getVis(level, at) >= vis[0], "it drew vis from thin air");
                    EngineTests.calm(h, FIRE, 400);
                }).thenSucceed();
    }

    /** One batch in twenty gives off flux, and each takes its vis once, however often it is read from disk. */
    @GameTest(template = "hall", timeoutTicks = 400, batch = "oven_cost")
    public static void twentyBatches(GameTestHelper h) {
        BlockPos at = h.absolutePos(FIRE);
        ServerLevel level = h.getLevel();
        EngineTests.calm(h, FIRE, 400);
        IItemHandler chest = chest(h);
        bread(h, 20);
        float[] before = {AuraHelper.getVis(level, at), AuraHelper.getFlux(level, at)};
        h.startSequence().thenWaitUntil(() -> {
            for (int i = 0; i < 20; i++) {
                OvenBlockEntity oven = oven(h, FIRE);
                OvenBlockEntity.serverTick(level, at, oven.getBlockState(), oven);
            }
            MooringTests.reload(h, FIRE);
            equal(h, 20, count(chest, Items.BREAD));
        }).thenExecute(() -> {
            equal(h, 0, wheat(h));
            float paid = before[0] - AuraHelper.getVis(level, at);
            float flux = AuraHelper.getFlux(level, at) - before[1];
            h.assertTrue(paid > 18 && paid < 21, "it drew " + paid + " vis");
            h.assertTrue(flux > 0.9 && flux < 1.3, "it gave off " + flux + " flux");
            EngineTests.calm(h, FIRE, 400);
        }).thenSucceed();
    }

    @GameTest(template = "hall", timeoutTicks = 400, batch = "oven")
    public static void bellowsHurryIt(GameTestHelper h) {
        EngineTests.calm(h, FIRE, 400);
        IItemHandler chest = chest(h);
        OvenBlockEntity oven = standing(h, FIRE);
        Block bellows = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "bellows"));
        List<Direction> sides = List.of(Direction.EAST, Direction.WEST, Direction.SOUTH);
        for (Direction side : sides) {
            BlockState state = bellows.defaultBlockState();
            for (var property : state.getProperties()) {
                if (property.getName().equals("facing")) {
                    state = turned(state, property, side.getOpposite());
                }
            }
            h.setBlock(FIRE.below().relative(side, 2), state);
        }
        dish(h, oven, Items.BREAD);
        into(h, FIRE, new ItemStack(Items.WHEAT, 6));
        int[] began = {0};
        h.startSequence().thenWaitUntil(() -> state(h, oven, OvenState.BAKING)).thenExecute(() -> began[0] = (int) h.getTick())
                .thenWaitUntil(() -> equal(h, 1, count(chest, Items.BREAD))).thenExecute(() -> {
                    long took = h.getTick() - began[0];
                    h.assertTrue(took >= 44 && took <= 48, "with three bellows it took " + took + " ticks");
                    // One is told to stop, and one is gone.
                    h.setBlock(FIRE.below().relative(Direction.EAST, 3), Blocks.REDSTONE_BLOCK);
                    h.setBlock(FIRE.below().relative(Direction.SOUTH, 2), Blocks.AIR);
                    began[0] = (int) h.getTick();
                }).thenWaitUntil(() -> equal(h, 2, count(chest, Items.BREAD))).thenExecute(() -> {
                    long took = h.getTick() - began[0];
                    h.assertTrue(took >= 78 && took <= 84, "with one bellows it took " + took + " ticks");
                }).thenSucceed();
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> BlockState turned(BlockState state, Property<T> property, Direction to) {
        return state.setValue(property, (T) to);
    }

    @GameTest(template = "hall", timeoutTicks = 200, batch = "oven")
    public static void aHopperKeepsWhatItDoesNotWant(GameTestHelper h) {
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.BREAD);
        BlockPos hopper = FIRE.above(2);
        h.setBlock(hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        IItemHandler items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(hopper), null);
        items.insertItem(0, new ItemStack(Items.POTATO, 3), false);
        items.insertItem(1, new ItemStack(Items.WHEAT, 2), false);
        h.startSequence().thenWaitUntil(() -> equal(h, 2, wheat(h))).thenExecute(() -> {
            equal(h, 3, count(items, Items.POTATO));
            state(h, oven, OvenState.INGREDIENTS);
            equal(h, 2, oven.readout().size());
        }).thenSucceed();
    }

    @GameTest(template = "hall", timeoutTicks = 200, batch = "oven")
    public static void whatIsThrownInAndNotWantedHopsOut(GameTestHelper h) {
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.BREAD);
        h.killAllEntities();
        h.spawnItem(Items.POTATO, CHIMNEY.above());
        h.spawnItem(Items.WHEAT, CHIMNEY.above());
        h.startSequence().thenWaitUntil(() -> equal(h, 1, wheat(h))).thenWaitUntil(() -> {
            List<ItemEntity> there = h.getEntities(EntityType.ITEM, FIRE, 12);
            equal(h, 1, there.size());
            Vec3 at = there.getFirst().position().subtract(Vec3.atLowerCornerOf(h.absolutePos(FIRE)));
            h.assertTrue(there.getFirst().getItem().is(Items.POTATO) && at.z < -1 && at.y < 1, "the potato is at " + at);
        }).thenExecute(h::killAllEntities).thenSucceed();
    }

    /** With nothing before the mouth the floor will do, but a chest that nobody has opened yet is left alone. */
    @GameTest(template = "hall", timeoutTicks = 400, batch = "oven")
    public static void theFloorAndAnUnopenedChest(GameTestHelper h) {
        EngineTests.calm(h, FIRE, 400);
        h.killAllEntities();
        OvenBlockEntity oven = bread(h, 2);
        h.startSequence().thenWaitUntil(() -> equal(h, 1, dropped(h, Items.BREAD))).thenExecute(() -> {
            chest(h);
            RandomizableContainerBlockEntity chest = h.getBlockEntity(FIRE.north(2));
            chest.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        }).thenWaitUntil(() -> state(h, oven, OvenState.FULL)).thenExecuteAfter(30, () -> {
            RandomizableContainerBlockEntity chest = h.getBlockEntity(FIRE.north(2));
            h.assertTrue(chest.getLootTable() != null, "it opened the chest");
            equal(h, 1, dropped(h, Items.BREAD));
            equal(h, 3, wheat(h));
            h.killAllEntities();
        }).thenSucceed();
    }

    @GameTest(template = "hall", timeoutTicks = 100, batch = "oven")
    public static void anotherDishAndAnotherWay(GameTestHelper h) {
        IItemHandler chest = chest(h);
        OvenBlockEntity oven = standing(h, FIRE);
        dish(h, oven, Items.PUMPKIN_PIE);
        into(h, FIRE, new ItemStack(Items.PUMPKIN, 5));
        into(h, FIRE, new ItemStack(Items.SUGAR, 5));
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setShiftKeyDown(true);
        MooringTests.use(h, player, FIRE.north());
        h.startSequence().thenExecuteAfter(15, () -> {
            equal(h, 5, count(chimney(h, FIRE), Items.PUMPKIN));
            equal(h, 0, count(chimney(h, FIRE), Items.SUGAR));
            equal(h, 5, count(chest, Items.SUGAR));
            player.setShiftKeyDown(false);
            MooringTests.use(h, player, FIRE.north());
            equal(h, 1, player.getInventory().countItem(Items.PUMPKIN_PIE));
            h.assertTrue(oven.dish().isEmpty(), "the pie was doubled");
        }).thenExecuteAfter(15, () -> {
            equal(h, 5, count(chest, Items.PUMPKIN));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
            MooringTests.use(h, player, FIRE.south());
            equal(h, 3, player.getMainHandItem().getCount());
            MooringTests.use(h, player, FIRE.north());
            equal(h, 2, player.getMainHandItem().getCount());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 7));
            MooringTests.use(h, player, FIRE.south());
            h.assertTrue(player.getMainHandItem().isEmpty(), "it left wheat in the hand");
            equal(h, 7, wheat(h));
        }).thenSucceed();
    }

    /** The dust changes one block after the other, and the world may be closed in between. */
    @GameTest(template = "hall", timeoutTicks = 100, batch = "oven")
    public static void halfAwake(GameTestHelper h) {
        lay(h, FIRE, Direction.NORTH);
        h.setBlock(FIRE, Thaumation.OVEN.get().defaultBlockState().setValue(OvenBlock.FACING, Direction.SOUTH));
        for (int cell = 0; cell < 9; cell++) {
            h.setBlock(Cell.from(FIRE, cell), Thaumation.OVEN_PART.get().defaultBlockState().setValue(OvenPartBlock.WAS, Was.STONE_BRICKS));
        }
        h.startSequence().thenExecuteAfter(25, () -> {
            MooringTests.reload(h, FIRE);
            h.assertTrue(!awake(h, FIRE), "it is awake too soon");
        }).thenExecuteAfter(25, () -> {
            for (int cell = 9; cell < Cell.COUNT; cell++) {
                if (cell != Cell.FIRE) {
                    h.setBlock(Cell.from(FIRE, cell), Thaumation.OVEN_PART.get().defaultBlockState().setValue(OvenPartBlock.WAS, Was.at(cell, Direction.NORTH)));
                }
            }
        }).thenExecuteAfter(12, () -> {
            h.assertTrue(awake(h, FIRE), "it does not wake");
            chimney(h, FIRE);
            h.setBlock(CHIMNEY, Blocks.AIR);
            comesApart(h, FIRE, Direction.NORTH, Cell.CHIMNEY);
        }).thenSucceed();
    }

    // ---- at the storm's bidding ----

    private static MakingTests.Shop kitchen(GameTestHelper h, int height) {
        MakingTests.Shop shop = new MakingTests.Shop(h, height);
        BlockPos fire = shop.net.heart.offset(6, 0, 0);
        EngineTests.calm(h, fire, 400);
        dish(h, standing(h, fire), Items.CAKE);
        BlockPos spout = shop.net.reach(fire.above(2), Direction.DOWN, Sigil.MAKE);
        h.assertTrue(shop.net.spoutAt(spout).maker() == oven(h, fire), "the Spout does not see the Oven");
        shop.spouts.add(spout);
        shop.places.add(fire.above());
        BlockPos chest = shop.net.chest(6, 0, -2);
        shop.net.reach(chest.west(), Direction.EAST, Sigil.DRAW);
        shop.net.store(Items.MILK_BUCKET, 6);
        shop.net.store(Items.SUGAR, 10);
        shop.net.store(Items.EGG, 10);
        shop.net.store(Items.WHEAT, 10);
        return shop;
    }

    @GameTest(template = "empty", batch = "oven_storm", timeoutTicks = 2000)
    public static void theStormHasTwoCakesBaked(GameTestHelper h) {
        MakingTests.Shop shop = kitchen(h, 30);
        long worth = shop.worth();
        shop.knows(1, () -> shop.ask(Items.CAKE, 2, job -> {
            h.assertTrue(job != null, "no job");
            shop.soon(1500, () -> {
                h.assertTrue(shop.quiet(), shop.told());
                equal(h, 2L, shop.net.stored(Items.CAKE));
                equal(h, 6L, shop.net.stored(Items.BUCKET));
                equal(h, 0L, shop.net.stored(Items.MILK_BUCKET));
                equal(h, 4L, shop.net.stored(Items.WHEAT));
                equal(h, worth, shop.worth());
            });
        }));
    }

    /** What has gone down the chimney for it comes back up, and only then. */
    @GameTest(template = "empty", batch = "oven_storm_2", timeoutTicks = 2000)
    public static void aCakeCalledOff(GameTestHelper h) {
        MakingTests.Shop shop = kitchen(h, 30);
        long worth = shop.worth();
        IItemHandler chimney = chimney(h, shop.net.heart.offset(6, 0, 0));
        shop.knows(1, () -> shop.ask(Items.CAKE, 2, job -> {
            h.assertTrue(job != null, "no job");
            shop.when(() -> count(chimney, Items.EGG) > 0, () -> {
                equal(h, worth, shop.worth());
                shop.making().cancel(h.getLevel(), job);
                shop.soon(1000, () -> {
                    h.assertTrue(shop.quiet(), shop.told());
                    equal(h, 0, count(chimney, Items.EGG) + count(chimney, Items.MILK_BUCKET) + count(chimney, Items.WHEAT) + count(chimney, Items.SUGAR));
                    equal(h, worth, shop.worth());
                });
            });
        }));
    }
}
