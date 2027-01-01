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
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumation.menu.SearchActionPayload;
import thaumation.menu.SearchActionPayload.Action;
import thaumation.menu.ZephyrMenu;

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
