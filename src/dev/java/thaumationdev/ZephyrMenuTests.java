package thaumationdev;

import static thaumationdev.StorageTests.equal;
import static thaumationdev.StorageTests.player;
import static thaumationdev.ZephyrTests.DISH;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumation.menu.LayOutPayload;
import thaumation.menu.SearchActionPayload.Action;
import thaumation.menu.SearchActionPayload;
import thaumation.menu.ZephyrMenu;
import thaumation.zephyr.Breeze;
import thaumation.zephyr.Drift;

/** What a Zephyr brings and puts away. Every test counts the items that it started with. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class ZephyrMenuTests {
    private static final BlockPos NEAR = DISH.offset(2, 0, 0);
    private static final BlockPos FAR = DISH.offset(-5, 0, 0);

    private ZephyrMenuTests() {
    }

    @GameTest(template = "room")
    public static void bringsFromTheNearestFirst(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 40));
        fill(h, FAR, new ItemStack(Items.DIRT, 40));
        ZephyrMenu menu = open(h);
        int dirt = id(h, menu, Items.DIRT);
        equal(h, 80L, menu.amounts().get(dirt));
        send(h, menu, Action.TAKE_ONE, dirt);
        equal(h, 1, menu.getCarried().getCount());
        send(h, menu, Action.TAKE_STACK, dirt);
        equal(h, 1, menu.getCarried().getCount());
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        send(h, menu, Action.TAKE_STACK, dirt);
        equal(h, 64, menu.getCarried().getCount());
        equal(h, 0, inside(h, NEAR, Items.DIRT));
        equal(h, 16, inside(h, FAR, Items.DIRT));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void putsAwayOnlyWhereTheKindIs(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.STONE, 1));
        fill(h, FAR, new ItemStack(Items.DIRT, 60));
        ZephyrMenu menu = open(h);
        menu.setCarried(new ItemStack(Items.DIRT, 64));
        send(h, menu, Action.STORE_ONE, SearchActionPayload.NO_KIND);
        equal(h, 63, menu.getCarried().getCount());
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        equal(h, 124, inside(h, FAR, Items.DIRT));
        equal(h, 0, inside(h, NEAR, Items.DIRT));
        h.assertTrue(menu.getCarried().isEmpty(), "the cursor should be empty");
        menu.setCarried(new ItemStack(Items.DIAMOND, 5));
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        equal(h, 5, menu.getCarried().getCount());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void fullChestGivesBackTheRest(GameTestHelper h) {
        ItemStack[] full = new ItemStack[27];
        Arrays.setAll(full, i -> new ItemStack(Items.DIRT, i == 0 ? 60 : 64));
        fill(h, NEAR, full);
        ZephyrMenu menu = open(h);
        menu.slots.get(0).set(new ItemStack(Items.DIRT, 10));
        menu.clicked(0, 0, ClickType.QUICK_MOVE, playerOf(menu));
        equal(h, 6, menu.slots.get(0).getItem().getCount());
        equal(h, 27 * 64, inside(h, NEAR, Items.DIRT));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void takesOnlyWhatTheInventoryHolds(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 64));
        ZephyrMenu menu = open(h);
        for (int i = 0; i < 36; i++) {
            menu.slots.get(i).set(i == 7 ? new ItemStack(Items.DIRT, 50) : new ItemStack(Items.STONE, 64));
        }
        send(h, menu, Action.TAKE_TO_INVENTORY, id(h, menu, Items.DIRT));
        equal(h, 64, menu.slots.get(7).getItem().getCount());
        equal(h, 50, inside(h, NEAR, Items.DIRT));
        equal(h, 0, onTheGround(h));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void twoPlayersCannotTakeTheSameStack(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIAMOND, 30));
        ZephyrMenu one = open(h);
        ZephyrMenu two = open(h);
        int first = id(h, one, Items.DIAMOND);
        int second = id(h, two, Items.DIAMOND);
        send(h, one, Action.TAKE_STACK, first);
        send(h, two, Action.TAKE_STACK, second);
        equal(h, 30, one.getCarried().getCount());
        h.assertTrue(two.getCarried().isEmpty(), "the same stack was taken twice");
        h.assertTrue(two.amounts().isEmpty(), "the second player still sees diamonds");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void brokenChestGivesNothing(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIAMOND, 30));
        ZephyrMenu menu = open(h);
        int diamonds = id(h, menu, Items.DIAMOND);
        h.destroyBlock(NEAR);
        h.runAfterDelay(2, () -> {
            send(h, menu, Action.TAKE_STACK, diamonds);
            h.assertTrue(menu.getCarried().isEmpty(), "took from a chest that is gone");
            h.assertTrue(menu.amounts().isEmpty(), "a broken chest is still listed");
            equal(h, 30, onTheGround(h));
            h.succeed();
        });
    }

    @GameTest(template = "room")
    public static void refusedChestIsNeitherShownNorTakenFrom(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIAMOND, 30));
        ZephyrMenu menu = open(h);
        int diamonds = id(h, menu, Items.DIAMOND);
        h.runAfterDelay(2, () -> {
            ZephyrTests.refusing(Set.of(h.absolutePos(NEAR)), new ArrayList<>(), () -> {
                send(h, menu, Action.TAKE_STACK, diamonds);
                h.assertTrue(menu.getCarried().isEmpty(), "took from a chest that the player may not open");
                h.assertTrue(menu.amounts().isEmpty(), "shows a chest that the player may not open");
                menu.setCarried(new ItemStack(Items.DIAMOND));
                send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
                equal(h, 1, menu.getCarried().getCount());
            });
            equal(h, 30, inside(h, NEAR, Items.DIAMOND));
            h.succeed();
        });
    }

    @GameTest(template = "room")
    public static void lootStaysUnmadeWhileItWorks(GameTestHelper h) {
        h.setBlock(NEAR, Blocks.BARREL);
        RandomizableContainerBlockEntity loot = h.getBlockEntity(NEAR);
        loot.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        fill(h, FAR, new ItemStack(Items.DIRT, 5));
        ZephyrMenu menu = open(h);
        send(h, menu, Action.TAKE_ONE, id(h, menu, Items.DIRT));
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        equal(h, 1, menu.amounts().size());
        equal(h, 5, inside(h, FAR, Items.DIRT));
        h.assertTrue(loot.getLootTable() != null, "the loot was made");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void doubleChestIsCountedOnce(GameTestHelper h) {
        ZephyrTests.doubleChest(h, NEAR, Direction.NORTH);
        Container half = h.getBlockEntity(NEAR);
        half.setItem(0, new ItemStack(Items.DIRT, 10));
        ZephyrMenu menu = open(h);
        equal(h, 10L, menu.amounts().get(id(h, menu, Items.DIRT)));
        h.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 100)
    public static void noticesWhatOthersChange(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 10));
        ZephyrMenu menu = open(h);
        int dirt = id(h, menu, Items.DIRT);
        Container chest = h.getBlockEntity(NEAR);
        chest.setItem(0, new ItemStack(Items.DIRT, 3));
        chest.setItem(1, new ItemStack(Items.STONE, 7));
        for (int i = 0; i < 21; i++) {
            h.runAfterDelay(i + 2, menu::broadcastChanges);
        }
        h.runAfterDelay(25, () -> {
            equal(h, 3L, menu.amounts().get(dirt));
            equal(h, 7L, menu.amounts().get(id(h, menu, Items.STONE)));
            h.succeed();
        });
    }

    @GameTest(template = "room")
    public static void nothingCanPumpItemsThroughIt(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 10));
        open(h);
        for (Direction side : Direction.values()) {
            h.assertTrue(h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(DISH), side) == null, "a Zephyr offers its chests to pipes");
        }
        h.succeed();
    }

    @GameTest(template = "room")
    public static void breakingTheDishDropsItAndEndsTheSearch(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 10));
        ZephyrMenu menu = open(h);
        h.assertTrue(menu.stillValid(playerOf(menu)), "should be usable beside the dish");
        MooringTests.breaks(h, DISH, GameType.SURVIVAL);
        h.assertTrue(!menu.stillValid(playerOf(menu)), "the dish is gone and its menu is not");
        equal(h, 10, inside(h, NEAR, Items.DIRT));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void craftingIsFilledFromTheChests(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.OAK_PLANKS, 9));
        ZephyrMenu menu = open(h);
        lay(menu, Items.OAK_PLANKS, 0, 3);
        equal(h, 4, menu.slots.get(ZephyrMenu.RESULT_SLOT).getItem().getCount());
        menu.clicked(ZephyrMenu.RESULT_SLOT, 0, ClickType.PICKUP, playerOf(menu));
        h.assertTrue(menu.getCarried().is(Items.STICK), "no sticks in hand");
        equal(h, 4, menu.getCarried().getCount());
        equal(h, 7, inside(h, NEAR, Items.OAK_PLANKS));
        equal(h, 1, menu.slots.get(ZephyrMenu.GRID_SLOT).getItem().getCount());
        menu.clicked(ZephyrMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, playerOf(menu));
        equal(h, 20, playerOf(menu).getInventory().countItem(Items.STICK) + menu.getCarried().getCount());
        equal(h, 0, inside(h, NEAR, Items.OAK_PLANKS));
        equal(h, 1, grid(menu, Items.OAK_PLANKS));
        h.assertTrue(!menu.slots.get(ZephyrMenu.RESULT_SLOT).getItem().is(Items.STICK), "one plank makes sticks");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void makesNoMoreThanAStackAndOnlyWithRoom(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.OAK_PLANKS, 64));
        ZephyrMenu menu = open(h);
        lay(menu, Items.OAK_PLANKS, 0, 3);
        menu.clicked(ZephyrMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, playerOf(menu));
        equal(h, 64, playerOf(menu).getInventory().countItem(Items.STICK));
        equal(h, 32, inside(h, NEAR, Items.OAK_PLANKS));
        for (int i = 0; i < 36; i++) {
            menu.slots.get(i).set(new ItemStack(Items.STONE, 64));
        }
        menu.slots.get(5).set(new ItemStack(Items.STICK, 58));
        menu.clicked(ZephyrMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, playerOf(menu));
        equal(h, 62, menu.slots.get(5).getItem().getCount());
        equal(h, 30, inside(h, NEAR, Items.OAK_PLANKS));
        equal(h, 2, grid(menu, Items.OAK_PLANKS));
        equal(h, 0, onTheGround(h));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void craftingLeavesEmptyBuckets(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.WHEAT, 3), new ItemStack(Items.SUGAR, 2), new ItemStack(Items.EGG));
        ZephyrMenu menu = open(h);
        lay(menu, Items.MILK_BUCKET, 0, 1, 2);
        lay(menu, Items.SUGAR, 3, 5);
        lay(menu, Items.EGG, 4);
        lay(menu, Items.WHEAT, 6, 7, 8);
        menu.clicked(ZephyrMenu.RESULT_SLOT, 0, ClickType.PICKUP, playerOf(menu));
        h.assertTrue(menu.getCarried().is(Items.CAKE), "no cake");
        equal(h, 3, grid(menu, Items.BUCKET));
        equal(h, 1, inside(h, NEAR, Items.MILK_BUCKET));
        equal(h, 3, grid(menu, Items.WHEAT));
        equal(h, 0, inside(h, NEAR, Items.WHEAT));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void closingGivesTheGridBack(GameTestHelper h) {
        ZephyrMenu menu = open(h);
        ServerPlayer player = playerOf(menu);
        lay(menu, Items.DIAMOND, 0, 4);
        player.doCloseContainer();
        equal(h, 2, player.getInventory().countItem(Items.DIAMOND));
        equal(h, 0, grid(menu, Items.DIAMOND));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void leavingDropsTheGridOnce(GameTestHelper h) {
        ZephyrMenu menu = open(h);
        ServerPlayer player = playerOf(menu);
        lay(menu, Items.DIAMOND, 0, 4);
        player.disconnect();
        player.doCloseContainer();
        player.doCloseContainer();
        equal(h, 2, player.getInventory().countItem(Items.DIAMOND) + onTheGround(h));
        equal(h, 0, grid(menu, Items.DIAMOND));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void clearingAPlaceGoesToTheChestThenThePlayer(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 5));
        ZephyrMenu menu = open(h);
        lay(menu, Items.DIRT, 0);
        lay(menu, Items.DIAMOND, 1);
        menu.clicked(ZephyrMenu.GRID_SLOT, 0, ClickType.QUICK_MOVE, playerOf(menu));
        menu.clicked(ZephyrMenu.GRID_SLOT + 1, 0, ClickType.QUICK_MOVE, playerOf(menu));
        equal(h, 6, inside(h, NEAR, Items.DIRT));
        equal(h, 1, playerOf(menu).getInventory().countItem(Items.DIAMOND));
        equal(h, 0, grid(menu, Items.DIRT) + grid(menu, Items.DIAMOND));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void laysOutARecipe(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.DIRT, 9));
        fill(h, FAR, new ItemStack(Items.DIAMOND, 2));
        ZephyrMenu menu = open(h);
        lay(menu, Items.DIRT, 0, 1);
        lay(menu, Items.EMERALD, 2);
        menu.slots.get(3).set(new ItemStack(Items.DIAMOND, 4));
        menu.slots.get(4).set(new ItemStack(Items.STICK, 2));
        ask(menu, "diamond_pickaxe");
        h.assertTrue(menu.slots.get(ZephyrMenu.RESULT_SLOT).getItem().is(Items.DIAMOND_PICKAXE), "no pickaxe");
        equal(h, 0, inside(h, FAR, Items.DIAMOND));
        equal(h, 3, playerOf(menu).getInventory().countItem(Items.DIAMOND));
        equal(h, 11, inside(h, NEAR, Items.DIRT));
        equal(h, 1, playerOf(menu).getInventory().countItem(Items.EMERALD));
        equal(h, 2, grid(menu, Items.STICK));
        ask(menu, "stick");
        h.assertTrue(menu.slots.get(ZephyrMenu.RESULT_SLOT).getItem().is(Items.STICK), "no sticks");
        equal(h, 6, inside(h, FAR, Items.DIAMOND) + playerOf(menu).getInventory().countItem(Items.DIAMOND));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void laysOutAllOrNothing(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIAMOND, 2), new ItemStack(Items.STICK, 2));
        ZephyrMenu menu = open(h);
        lay(menu, Items.DIRT, 4);
        ask(menu, "diamond_pickaxe");
        ask(menu, "no_such_recipe");
        ask(menu, "firework_rocket");
        ask(menu, "iron_ingot_from_smelting_raw_iron");
        equal(h, 1, grid(menu, Items.DIRT));
        equal(h, 2, inside(h, NEAR, Items.DIAMOND));
        equal(h, 2, inside(h, NEAR, Items.STICK));
        equal(h, 1, menu.plan(ResourceLocation.withDefaultNamespace("diamond_pickaxe")).missing().size());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void laysOutNothingOverAFullGrid(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.OAK_PLANKS, 2));
        ZephyrMenu menu = open(h);
        for (int i = 0; i < 36; i++) {
            menu.slots.get(i).set(new ItemStack(Items.STONE, 64));
        }
        lay(menu, Items.EMERALD, 8);
        ask(menu, "stick");
        equal(h, 1, grid(menu, Items.EMERALD));
        equal(h, 0, grid(menu, Items.OAK_PLANKS));
        equal(h, 2, inside(h, NEAR, Items.OAK_PLANKS));
        equal(h, 0, onTheGround(h));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void prefersPlainItems(GameTestHelper h) {
        ItemStack named = new ItemStack(Items.OAK_PLANKS, 64);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        fill(h, NEAR, named, new ItemStack(Items.BIRCH_PLANKS, 1), new ItemStack(Items.SPRUCE_PLANKS, 1));
        ZephyrMenu menu = open(h);
        ask(menu, "stick");
        equal(h, 0, grid(menu, Items.OAK_PLANKS));
        equal(h, 1, grid(menu, Items.BIRCH_PLANKS));
        equal(h, 1, grid(menu, Items.SPRUCE_PLANKS));
        h.succeed();
    }

    @GameTest(template = "room")
    public static void showsOnlyWhatWasReallyCarried(GameTestHelper h) {
        ItemStack named = new ItemStack(Items.DIAMOND, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("a secret"));
        fill(h, NEAR, named.copy());
        fill(h, FAR, new ItemStack(Items.DIRT, 64));
        ServerPlayer player = player(h, GameType.SURVIVAL);
        h.setBlock(DISH, Thaumation.ZEPHYR.get());
        Breeze breeze = new Breeze(player, h.absolutePos(DISH));
        breeze.tally();
        breeze.fetch(named, 5, true);
        breeze.putAway(new ItemStack(Items.STONE));
        equal(h, 0, breeze.carried().size());
        breeze.fetch(named, 2, false);
        breeze.fetch(named, 1, false);
        breeze.putAway(new ItemStack(Items.DIRT, 3));
        List<Drift> carried = breeze.carried();
        equal(h, 2, carried.size());
        equal(h, h.absolutePos(NEAR), carried.get(0).chest());
        h.assertTrue(!carried.get(0).toChest() && carried.get(1).toChest(), "the wrong way round");
        h.assertTrue(!carried.get(0).look().toStack(1).has(DataComponents.CUSTOM_NAME), "everyone near is told its name");
        equal(h, 0, breeze.carried().size());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void halfAnUnopenedDoubleChestHidesBoth(GameTestHelper h) {
        ZephyrTests.doubleChest(h, NEAR, Direction.NORTH);
        RandomizableContainerBlockEntity loot = h.getBlockEntity(NEAR);
        loot.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        BlockPos other = NEAR.relative(ChestBlock.getConnectedDirection(h.getBlockState(NEAR)));
        RandomizableContainerBlockEntity plain = h.getBlockEntity(other);
        plain.setItem(0, new ItemStack(Items.DIRT, 7));
        ZephyrMenu menu = open(h);
        equal(h, 0, menu.amounts().size());
        menu.setCarried(new ItemStack(Items.DIRT, 2));
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        equal(h, 2, menu.getCarried().getCount());
        equal(h, 7, plain.getItem(0).getCount());
        h.assertTrue(loot.getLootTable() != null, "the loot was made");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void breakingTheDishGivesTheGridBackOnce(GameTestHelper h) {
        fill(h, NEAR, new ItemStack(Items.DIRT, 10));
        ZephyrMenu menu = open(h);
        lay(menu, Items.OAK_PLANKS, 0, 1, 2);
        MooringTests.breaks(h, DISH, GameType.SURVIVAL);
        ServerPlayer player = playerOf(menu);
        h.assertTrue(!menu.stillValid(player), "the dish is gone and its menu is not");
        menu.removed(player);
        menu.removed(player);
        equal(h, 3, player.getInventory().countItem(Items.OAK_PLANKS));
        equal(h, 10, inside(h, NEAR, Items.DIRT));
        h.succeed();
    }

    private static void ask(ZephyrMenu menu, String recipe) {
        new LayOutPayload(menu.containerId, ResourceLocation.withDefaultNamespace(recipe)).run(playerOf(menu));
    }

    static void lay(ZephyrMenu menu, Item item, int... places) {
        for (int place : places) {
            menu.slots.get(ZephyrMenu.GRID_SLOT + place).set(new ItemStack(item));
        }
    }

    static int grid(ZephyrMenu menu, Item item) {
        return menu.slots.get(ZephyrMenu.GRID_SLOT).container.countItem(item);
    }

    static void fill(GameTestHelper h, BlockPos pos, ItemStack... stacks) {
        h.setBlock(pos, Blocks.BARREL);
        Container chest = h.getBlockEntity(pos);
        for (int i = 0; i < stacks.length; i++) {
            chest.setItem(i, stacks[i]);
        }
    }

    static int inside(GameTestHelper h, BlockPos pos, Item item) {
        return ((Container) h.getBlockEntity(pos)).countItem(item);
    }

    static int onTheGround(GameTestHelper h) {
        List<ItemEntity> there = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(DISH)).inflate(9));
        return there.stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /** Opened as the server does it, by a player beside the dish. */
    static ZephyrMenu open(GameTestHelper h) {
        h.setBlock(DISH, Thaumation.ZEPHYR.get());
        ServerPlayer player = player(h, GameType.SURVIVAL);
        player.moveTo(h.absolutePos(DISH.offset(0, 0, 1)).getBottomCenter());
        ZephyrMenu menu = new ZephyrMenu(1, player.getInventory(), h.absolutePos(DISH));
        player.containerMenu = menu;
        menu.broadcastChanges();
        return menu;
    }

    static ServerPlayer playerOf(ZephyrMenu menu) {
        return (ServerPlayer) ((Inventory) menu.slots.get(0).container).player;
    }

    static int id(GameTestHelper h, ZephyrMenu menu, Item item) {
        return menu.shown().entrySet().stream().filter(e -> e.getValue().is(item)).findFirst()
                .orElseThrow(() -> new GameTestAssertException(item + " is not shown")).getKey();
    }

    static void send(GameTestHelper h, ZephyrMenu menu, Action action, int kind) {
        new SearchActionPayload(menu.containerId, action, kind).run(playerOf(menu));
    }
}
