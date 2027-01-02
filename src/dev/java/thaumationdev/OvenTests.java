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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.block.OvenBlock;
import thaumation.oven.Cell;
import thaumation.oven.OvenBlockEntity;
import thaumation.oven.OvenState;
import thaumation.oven.Was;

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
        h.getLevel().explode(null, at.x, at.y, at.z, 4, net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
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
}
