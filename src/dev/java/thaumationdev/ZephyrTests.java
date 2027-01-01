package thaumationdev;

import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.LockCode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.zephyr.Chest;
import thaumation.zephyr.Surroundings;

/** Which chests a Zephyr knows. The room is wide enough that no other test's chests are in reach. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class ZephyrTests {
    static final BlockPos DISH = new BlockPos(11, 1, 11);

    @GameTest(template = "room")
    public static void knowsChestsAndNothingElse(GameTestHelper h) {
        List<Block> known = List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL, TTBlocks.HUNGRY_CHEST.get());
        List<Block> unknown = List.of(Blocks.FURNACE, Blocks.HOPPER, Blocks.DISPENSER, Blocks.ENDER_CHEST, Blocks.SHULKER_BOX,
                Thaumation.EDDY_HEART.get(), Thaumation.ESSENTIA_ENGINE.get());
        for (int i = 0; i < known.size(); i++) {
            h.setBlock(DISH.offset(2 * i - 3, 0, 2), known.get(i));
        }
        for (int i = 0; i < unknown.size(); i++) {
            h.setBlock(DISH.offset(2 * i - 6, 0, -3), unknown.get(i));
        }
        h.setBlock(DISH.offset(Config.ZEPHYR_REACH.get() + 1, 0, 0), Blocks.CHEST);
        h.setBlock(DISH.offset(Config.ZEPHYR_REACH.get(), 0, 0), Blocks.BARREL);
        List<Chest> chests = around(h, StorageTests.player(h, GameType.SURVIVAL)).chests();
        StorageTests.equal(h, known.size() + 1, chests.size());
        h.assertTrue(chests.stream().allMatch(chest -> chest.contents(h.getLevel()) != null), "a chest without contents");
        StorageTests.equal(h, h.absolutePos(DISH.offset(Config.ZEPHYR_REACH.get(), 0, 0)), chests.get(known.size()).pos());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void doubleChestCountsOnce(GameTestHelper h) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            doubleChest(h, DISH.relative(facing, 3).relative(facing.getClockWise()), facing);
        }
        List<Chest> chests = around(h, StorageTests.player(h, GameType.SURVIVAL)).chests();
        StorageTests.equal(h, 4, chests.size());
        for (Chest chest : chests) {
            StorageTests.equal(h, 54, chest.contents(h.getLevel()).getSlots());
        }
        h.getLevel().removeBlock(chests.get(0).otherHalf(), false);
        h.assertTrue(chests.get(0).contents(h.getLevel()) == null, "a halved chest still answers as a whole one");
        h.succeed();
    }

    @GameTest(template = "room")
    public static void knowsTheNearestSixteen(GameTestHelper h) {
        int limit = Config.ZEPHYR_CHESTS.get();
        List<BlockPos> places = new ArrayList<>();
        for (int i = 0; i <= limit; i++) {
            BlockPos pos = DISH.offset(i % 6 - 3, 0, 1 + i / 6);
            h.setBlock(pos, Blocks.BARREL);
            places.add(h.absolutePos(pos));
        }
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        Surroundings all = around(h, player);
        StorageTests.equal(h, limit, all.chests().size());
        h.assertTrue(all.tooMany(), "says nothing about the seventeenth chest");
        BlockPos dish = h.absolutePos(DISH);
        double farthest = all.chests().get(limit - 1).distanceTo(dish);
        h.assertTrue(places.stream().filter(pos -> pos.distSqr(dish) < farthest).allMatch(pos -> knows(all, pos)), "a nearer chest is missing");
        refusing(Set.of(places.get(0)), new ArrayList<>(), () -> {
            Surroundings fewer = around(h, player);
            StorageTests.equal(h, limit, fewer.chests().size());
            h.assertTrue(!fewer.tooMany(), "speaks of a chest that the player may not open");
        });
        h.succeed();
    }

    @GameTest(template = "room")
    public static void leavesLootUnmade(GameTestHelper h) {
        BlockPos single = DISH.offset(3, 0, 0);
        h.setBlock(single, Blocks.BARREL);
        doubleChest(h, DISH.offset(-3, 0, 0), Direction.NORTH);
        for (BlockPos pos : List.of(single, DISH.offset(-3, 0, 0))) {
            RandomizableContainerBlockEntity loot = h.getBlockEntity(pos);
            loot.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        }
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        List<BlockPos> clicks = new ArrayList<>();
        refusing(Set.of(), clicks, () -> StorageTests.equal(h, 0, around(h, player).chests().size()));
        StorageTests.equal(h, 0, clicks.size());
        for (BlockPos pos : List.of(single, DISH.offset(-3, 0, 0))) {
            RandomizableContainerBlockEntity loot = h.getBlockEntity(pos);
            h.assertTrue(loot.getLootTable() != null, "the loot was made");
            loot.setLootTable(null);
        }
        StorageTests.equal(h, 2, around(h, player).chests().size());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void lockedChestNeedsItsKey(GameTestHelper h) {
        BlockPos pos = DISH.offset(2, 0, 0);
        h.setBlock(pos, Blocks.CHEST);
        BaseContainerBlockEntity chest = h.getBlockEntity(pos);
        chest.applyComponents(DataComponentMap.builder().set(DataComponents.LOCK, new LockCode("brass")).build(),
                DataComponentPatch.EMPTY);
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        StorageTests.equal(h, 0, around(h, player).chests().size());
        ItemStack key = new ItemStack(Items.STICK);
        key.set(DataComponents.CUSTOM_NAME, Component.literal("brass"));
        player.getInventory().setItem(player.getInventory().selected, key);
        StorageTests.equal(h, 1, around(h, player).chests().size());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void spectatorFindsNothing(GameTestHelper h) {
        h.setBlock(DISH.offset(2, 0, 0), Blocks.CHEST);
        StorageTests.equal(h, 0, around(h, StorageTests.player(h, GameType.SPECTATOR)).chests().size());
        StorageTests.equal(h, 1, around(h, StorageTests.player(h, GameType.ADVENTURE)).chests().size());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void protectedChestStaysHidden(GameTestHelper h) {
        BlockPos mine = DISH.offset(2, 0, 0);
        BlockPos theirs = DISH.offset(-2, 0, 0);
        h.setBlock(mine, Blocks.CHEST);
        h.setBlock(theirs, Blocks.CHEST);
        doubleChest(h, DISH.offset(0, 0, 3), Direction.NORTH);
        BlockPos border = DISH.offset(0, 0, 3);
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        List<BlockPos> clicks = new ArrayList<>();
        refusing(Set.of(h.absolutePos(theirs), h.absolutePos(border)), clicks, () -> {
            Surroundings around = around(h, player);
            around.look();
            around.look();
            StorageTests.equal(h, 1, around.chests().size());
            h.assertTrue(knows(around, h.absolutePos(mine)), "hides the player's own chest");
        });
        h.assertTrue(player.isShiftKeyDown(), "the player no longer sneaks");
        StorageTests.equal(h, 1L, clicks.stream().filter(h.absolutePos(theirs)::equals).count());
        StorageTests.equal(h, 2L, clicks.stream().filter(h.absolutePos(mine)::equals).count());
        h.succeed();
    }

    @GameTest(template = "room")
    public static void lostPermissionHidesTheChest(GameTestHelper h) {
        BlockPos pos = DISH.offset(2, 0, 0);
        h.setBlock(pos, Blocks.CHEST);
        Surroundings around = around(h, StorageTests.player(h, GameType.SURVIVAL));
        StorageTests.equal(h, 1, around.chests().size());
        h.runAfterDelay(1, () -> {
            refusing(Set.of(h.absolutePos(pos)), new ArrayList<>(), () -> StorageTests.equal(h, 0, around.chests().size()));
            h.succeed();
        });
    }

    static Surroundings around(GameTestHelper h, ServerPlayer player) {
        return new Surroundings(player, h.absolutePos(DISH));
    }

    static boolean knows(Surroundings around, BlockPos pos) {
        return around.chests().stream().anyMatch(chest -> chest.pos().equals(pos) || pos.equals(chest.otherHalf()));
    }

    /** One half here, the other to the right of someone who looks at its front. */
    static void doubleChest(GameTestHelper h, BlockPos pos, Direction facing) {
        BlockState half = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
        BlockState left = half.setValue(ChestBlock.TYPE, ChestType.LEFT);
        h.setBlock(pos, left);
        h.setBlock(pos.relative(ChestBlock.getConnectedDirection(left)), half.setValue(ChestBlock.TYPE, ChestType.RIGHT));
    }

    /** Protects these chests the way a claims mod does, by refusing the click. */
    static void refusing(Set<BlockPos> chests, List<BlockPos> clicks, Runnable body) {
        Consumer<PlayerInteractEvent.RightClickBlock> guard = click -> {
            clicks.add(click.getPos());
            if (click.getEntity().isShiftKeyDown()) {
                throw new IllegalStateException("the click was a sneaking one");
            }
            if (chests.contains(click.getPos())) {
                click.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, guard);
        try {
            body.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(guard);
        }
    }
}
