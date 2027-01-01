package thaumationdev;

import static thaumationdev.StorageTests.equal;
import static thaumationdev.StorageTests.named;
import static thaumationdev.StorageTests.player;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.menu.SearchActionPayload;
import thaumation.menu.SearchActionPayload.Action;
import thaumation.menu.EddyMenu;
import thaumation.storage.ItemKey;

@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class ScreenTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);
    private static final int FIRST_SLOT = 0;

    private ScreenTests() {
    }

    @GameTest(template = "empty")
    public static void twoPlayersCannotBothTakeTheLastStack(GameTestHelper h) {
        EddyHeartBlockEntity storm = storm(h);
        storm.insert(new ItemStack(Items.DIAMOND, 30));
        int diamonds = id(storm, Items.DIAMOND.getDefaultInstance());
        EddyMenu one = open(h, storm);
        EddyMenu two = open(h, storm);
        one.broadcastChanges();
        two.broadcastChanges();
        send(h, one, Action.TAKE_STACK, diamonds);
        send(h, two, Action.TAKE_STACK, diamonds);
        equal(h, 30, one.getCarried().getCount());
        h.assertTrue(two.getCarried().isEmpty(), "the same stack was taken twice");
        two.broadcastChanges();
        h.assertTrue(two.amounts().isEmpty(), "the second player still sees diamonds");
        equal(h, 0L, two.total());

        send(h, one, Action.STORE_ONE, SearchActionPayload.NO_KIND);
        send(h, two, Action.TAKE_STACK, diamonds);
        h.assertTrue(two.getCarried().isEmpty(), "an id of something gone took something else");
        equal(h, 29, one.getCarried().getCount());
        equal(h, 1L, storm.contents().vault().total());
        h.succeed();
    }

    /** Minecraft opens whatever the block offers a spectator without saying where the block is, and that drops the connection. */
    @GameTest(template = "empty")
    public static void spectatorsAreOfferedNoScreen(GameTestHelper h) {
        for (Block block : List.of(Thaumation.EDDY_HEART.get(), Thaumation.ESSENTIA_ENGINE.get(), Thaumation.ZEPHYR.get())) {
            h.setBlock(POS, block);
            h.assertTrue(h.getBlockState(POS).getMenuProvider(h.getLevel(), h.absolutePos(POS)) == null, block + " offers spectators a screen");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void clicksMoveWhatTheyShould(GameTestHelper h) {
        EddyHeartBlockEntity storm = storm(h);
        storm.insert(new ItemStack(Items.DIRT, 64));
        storm.insert(new ItemStack(Items.DIRT, 36));
        int dirt = id(storm, Items.DIRT.getDefaultInstance());
        EddyMenu menu = open(h, storm);
        send(h, menu, Action.TAKE_ONE, dirt);
        equal(h, 1, menu.getCarried().getCount());
        send(h, menu, Action.TAKE_STACK, dirt);
        equal(h, 1, menu.getCarried().getCount());
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        h.assertTrue(menu.getCarried().isEmpty(), "the cursor should be empty");
        send(h, menu, Action.TAKE_TO_INVENTORY, dirt);
        equal(h, 64, carriedBy(menu));
        equal(h, 36L, storm.contents().vault().total());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void shiftClickStoresAndLeavesTheRest(GameTestHelper h) {
        EddyHeartBlockEntity storm = storm(h);
        int limit = storm.limits().kinds();
        for (int i = 0; i < limit; i++) {
            storm.insert(named(Items.PAPER, i));
        }
        EddyMenu menu = open(h, storm);
        menu.getSlot(FIRST_SLOT).set(new ItemStack(Items.DIAMOND, 5));
        menu.clicked(FIRST_SLOT, 0, ClickType.QUICK_MOVE, playerOf(menu));
        equal(h, 5, menu.getSlot(FIRST_SLOT).getItem().getCount());
        menu.getSlot(FIRST_SLOT).set(named(Items.PAPER, 3).copyWithCount(7));
        menu.clicked(FIRST_SLOT, 0, ClickType.QUICK_MOVE, playerOf(menu));
        h.assertTrue(!menu.getSlot(FIRST_SLOT).hasItem(), "a kind the storm knows was refused");
        equal(h, limit + 7L, storm.contents().vault().total());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void takingWithAFullInventoryTakesOnlyWhatFits(GameTestHelper h) {
        EddyHeartBlockEntity storm = storm(h);
        storm.insert(new ItemStack(Items.DIRT, 64));
        EddyMenu menu = open(h, storm);
        menu.slots.forEach(slot -> slot.set(new ItemStack(Items.STONE, 64)));
        menu.getSlot(FIRST_SLOT).set(new ItemStack(Items.DIRT, 60));
        send(h, menu, Action.TAKE_TO_INVENTORY, id(storm, Items.DIRT.getDefaultInstance()));
        equal(h, 64, menu.getSlot(FIRST_SLOT).getItem().getCount());
        equal(h, 60L, storm.contents().vault().total());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void askingFromAfarOrWithAnOldScreenDoesNothing(GameTestHelper h) {
        EddyHeartBlockEntity storm = storm(h);
        storm.insert(new ItemStack(Items.DIRT, 64));
        int dirt = id(storm, Items.DIRT.getDefaultInstance());
        EddyMenu menu = open(h, storm);
        new SearchActionPayload(menu.containerId + 1, Action.TAKE_STACK, dirt).run(playerOf(menu));
        h.assertTrue(menu.getCarried().isEmpty(), "another screen's id was accepted");
        playerOf(menu).setPos(playerOf(menu).position().add(30, 0, 0));
        send(h, menu, Action.TAKE_STACK, dirt);
        h.assertTrue(menu.getCarried().isEmpty(), "taken from 30 blocks away");
        playerOf(menu).setPos(h.absolutePos(POS).getCenter());
        storm.extract(dirt, 64);
        h.setBlock(POS, Blocks.AIR);
        menu.setCarried(new ItemStack(Items.DIAMOND));
        send(h, menu, Action.STORE_STACK, SearchActionPayload.NO_KIND);
        equal(h, 1, menu.getCarried().getCount());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theHandIsToldWhyItWasRefused(GameTestHelper h) {
        EddyHeartBlockEntity storm = storm(h);
        for (int i = 0; i < storm.limits().kinds(); i++) {
            storm.insert(named(Items.PAPER, i));
        }
        ServerPlayer player = player(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 5));
        h.useBlock(POS, player);
        equal(h, 5, player.getMainHandItem().getCount());
        equal(h, "message.thaumation.eddy.full_kinds", key(storm.whyFull(new ItemStack(Items.DIAMOND))));
        equal(h, "message.thaumation.eddy.full_amount", key(storm.whyFull(named(Items.PAPER, 1))));
        h.succeed();
    }

    private static String key(net.minecraft.network.chat.Component message) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) message.getContents()).getKey();
    }

    private static EddyHeartBlockEntity storm(GameTestHelper h) {
        h.setBlock(POS, Thaumation.EDDY_HEART.get());
        return h.getBlockEntity(POS);
    }

    private static int id(EddyHeartBlockEntity storm, ItemStack stack) {
        ItemKey key = ItemKey.of(stack);
        return storm.contents().vault().entries().stream().filter(e -> e.key().equals(key)).findFirst().orElseThrow().id();
    }

    /** A fake player can't open a screen, so the menu is given to it directly. */
    private static EddyMenu open(GameTestHelper h, EddyHeartBlockEntity storm) {
        ServerPlayer player = player(h, GameType.SURVIVAL);
        player.setPos(storm.getBlockPos().getCenter());
        EddyMenu menu = new EddyMenu(7, player.getInventory(), storm.getBlockPos());
        player.containerMenu = menu;
        return menu;
    }

    private static ServerPlayer playerOf(EddyMenu menu) {
        return (ServerPlayer) ((Inventory) menu.getSlot(FIRST_SLOT).container).player;
    }

    private static void send(GameTestHelper h, EddyMenu menu, Action action, int kind) {
        new SearchActionPayload(menu.containerId, action, kind).run(playerOf(menu));
    }

    private static int carriedBy(EddyMenu menu) {
        return menu.slots.stream().mapToInt(slot -> slot.getItem().getCount()).sum();
    }
}
