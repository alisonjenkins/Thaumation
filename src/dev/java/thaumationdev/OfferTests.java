package thaumationdev;

import static thaumationdev.StorageTests.equal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;
import thaumation.menu.SearchActionPayload.Action;
import thaumation.storage.ItemKey;
import thaumation.stream.Choice;
import thaumation.stream.Sigil;
import thaumation.stream.Wait;
import thaumationdev.StreamTests.Net;

/** What lies elsewhere and can be had from the storm for the asking. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class OfferTests {
    private OfferTests() {
    }

    private static Net gyre(GameTestHelper h, int height) {
        Net net = new Net(h, new BlockPos(2, height, 2)).fuelled();
        net.storm().become(GyreTests.GYRE);
        return net;
    }

    /** As if that player had just opened the Heart. */
    private static EddyMenu look(Net net) {
        net.afresh();
        BlockPos at = net.h.absolutePos(net.heart);
        net.player.moveTo(at.getX(), at.getY() + 1, at.getZ());
        EddyMenu menu = new EddyMenu(1, net.player.getInventory(), at);
        net.player.containerMenu = menu;
        return menu;
    }

    private static long offered(Net net, Item item) {
        var offers = net.storm().streams().offers();
        return offers.amounts().entrySet().stream().filter(e -> offers.key(e.getKey()).toStack(1).is(item)).mapToLong(Map.Entry::getValue).sum();
    }

    private static int id(EddyMenu menu, Item item) {
        return menu.shown().entrySet().stream().filter(e -> e.getKey() < 0 && e.getValue().is(item)).findFirst().orElseThrow().getKey();
    }

    private static int carried(Net net, Item item) {
        return net.player.getInventory().countItem(item);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theStormKnowsWhatLiesElsewhere(GameTestHelper h) {
        Net n = gyre(h, 356);
        BlockPos chest = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 40), new ItemStack(Items.WHEAT, 7), new ItemStack(Items.STICK, 3));
        n.reach(chest.west(), Direction.EAST, Sigil.OFFER);
        n.reach(chest.above(), Direction.DOWN, Sigil.OFFER, Choice.of(ItemKey.of(new ItemStack(Items.WHEAT))));
        n.when(() -> offered(n, Items.WHEAT) == 47 && offered(n, Items.STICK) == 3, () -> {
            EddyMenu menu = look(n);
            menu.broadcastChanges();
            equal(h, 47L, menu.amounts().get(id(menu, Items.WHEAT)));
            equal(h, 3L, menu.amounts().get(id(menu, Items.STICK)));
            equal(h, 0, menu.kinds());
            equal(h, 0L, n.storm().contents().vault().usedItems());
            h.setBlock(chest, Blocks.AIR);
            n.when(() -> offered(n, Items.WHEAT) == 0, () -> {
                menu.broadcastChanges();
                equal(h, Map.of(), menu.amounts());
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void askedForItComesToTheHand(GameTestHelper h) {
        Net n = gyre(h, 20);
        BlockPos chest = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 40), new ItemStack(Items.WHEAT, 30));
        n.reach(chest.west(), Direction.EAST, Sigil.OFFER);
        n.when(() -> offered(n, Items.WHEAT) == 70, () -> {
            EddyMenu menu = look(n);
            menu.broadcastChanges();
            menu.act(Action.TAKE_STACK, id(menu, Items.WHEAT));
            equal(h, 6, n.in(chest, Items.WHEAT));
            equal(h, 0, carried(n, Items.WHEAT));
            equal(h, 6L, offered(n, Items.WHEAT));
            h.succeedWhen(() -> {
                equal(h, 64, carried(n, Items.WHEAT));
                equal(h, 0L, n.stored(Items.WHEAT));
                equal(h, 0L, n.storm().contents().vault().usedItems());
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void withNobodyWaitingItStaysInTheStorm(GameTestHelper h) {
        Net n = gyre(h, 40);
        BlockPos chest = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 40));
        n.reach(chest.west(), Direction.EAST, Sigil.OFFER);
        n.when(() -> offered(n, Items.WHEAT) == 40, () -> {
            EddyMenu menu = look(n);
            menu.broadcastChanges();
            menu.act(Action.TAKE_ONE, id(menu, Items.WHEAT));
            n.player.containerMenu = n.player.inventoryMenu;
            h.succeedWhen(() -> {
                equal(h, 1L, n.stored(Items.WHEAT));
                equal(h, 0, carried(n, Items.WHEAT));
                equal(h, 39, n.in(chest, Items.WHEAT));
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFullStormSendsForNothing(GameTestHelper h) {
        Net n = gyre(h, 60);
        BlockPos chest = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 40));
        n.reach(chest.west(), Direction.EAST, Sigil.OFFER);
        var vault = n.storm().contents().vault();
        vault.restore(ItemKey.of(new ItemStack(Items.DIRT)), vault.limits().items());
        n.when(() -> offered(n, Items.WHEAT) == 40, () -> {
            EddyMenu menu = look(n);
            menu.broadcastChanges();
            menu.act(Action.TAKE_STACK, id(menu, Items.WHEAT));
            equal(h, 40, n.in(chest, Items.WHEAT));
            h.assertTrue(n.storm().streams().traffic().isEmpty(), "something set out");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void itShowsNothingThatItMayNot(GameTestHelper h) {
        Net n = gyre(h, 80);
        BlockPos locked = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 40));
        ZephyrTests.refusing(Set.of(h.absolutePos(locked)), new ArrayList<>(), () -> n.reach(locked.west(), Direction.EAST, Sigil.OFFER));
        BlockPos sealed = n.chest(0, 0, 6);
        h.<ChestBlockEntity>getBlockEntity(sealed).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        n.reach(sealed.north(), Direction.SOUTH, Sigil.OFFER);
        h.runAfterDelay(100, () -> {
            equal(h, Wait.FORBIDDEN, n.spoutAt(locked.west()).waitsFor());
            equal(h, Wait.NO_TARGET, n.spoutAt(sealed.north()).waitsFor());
            equal(h, Map.of(), n.storm().streams().offers().amounts());
            h.assertTrue(h.<ChestBlockEntity>getBlockEntity(sealed).getLootTable() != null, "the loot was made");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anEddyHearsNoOffers(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 100, 2)).fuelled();
        BlockPos chest = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 40));
        BlockPos spout = n.reach(chest.west(), Direction.EAST, Sigil.OFFER);
        h.runAfterDelay(30, () -> {
            equal(h, Wait.NEEDS_GYRE, n.spoutAt(spout).waitsFor());
            equal(h, Map.of(), n.storm().streams().offers().amounts());
            n.storm().become(GyreTests.GYRE);
            h.succeedWhen(() -> equal(h, 40L, offered(n, Items.WHEAT)));
        });
    }

    /** At every moment of the way, whatever breaks. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void nothingIsLostOnTheWay(GameTestHelper h) {
        List<Item> kinds = List.of(Items.WHEAT);
        List<Runnable> checks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Net n = gyre(h, 120 + 16 * i);
            BlockPos chest = n.chest(6, 0, 0, new ItemStack(Items.WHEAT, 64), new ItemStack(Items.WHEAT, 64));
            BlockPos spout = n.reach(chest.west(), Direction.EAST, Sigil.OFFER);
            int after = 1 + 4 * i;
            n.when(() -> offered(n, Items.WHEAT) == 128, () -> {
                EddyMenu menu = look(n);
                menu.broadcastChanges();
                menu.act(Action.TAKE_STACK, id(menu, Items.WHEAT));
                h.runAfterDelay(after, () -> {
                    if (after % 8 == 1) {
                        n.packAndPlace();
                    } else {
                        h.setBlock(spout, Blocks.AIR);
                    }
                });
            });
            checks.add(() -> equal(h, 128L, n.all(kinds, List.of(chest)).get(Items.WHEAT) + carried(n, Items.WHEAT)));
        }
        h.onEachTick(() -> checks.forEach(Runnable::run));
        h.runAfterDelay(300, h::succeed);
    }
}
