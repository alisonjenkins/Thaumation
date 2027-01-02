package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.storage.ItemKey;
import thaumation.storage.Vault;
import thaumation.stream.Choice;
import thaumation.stream.Flow;
import thaumation.stream.MovingPayload;
import thaumation.stream.Sigil;
import thaumation.stream.SigilItem;
import thaumation.stream.SpoutBlock;
import thaumation.stream.SpoutBlockEntity;
import thaumation.stream.SpoutMenu;
import thaumation.stream.Streams;
import thaumation.stream.StretchesPayload;
import thaumation.stream.Wait;
import thaumation.stream.Wand;

/** Each test has a height of its own: streams are joined by hand, so Hearts of other tests do not matter. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class StreamTests {
    private StreamTests() {
    }

    // ---- joining ----

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theWandJoinsAndParts(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 180, 2));
        BlockPos ring = n.ring(4, 0, 0);
        BlockPos far = n.ring(4, 0, 4);
        BlockPos spout = n.spout(4, 0, 8, Direction.EAST);
        n.touch(n.heart, ring, far, spout);
        equal(h, 3, n.storm().streams().web().size());
        h.assertTrue(n.storm().streams().web().way(h.absolutePos(spout)) != null, "no way to the Spout");
        n.touch(ring, far);
        h.assertTrue(n.storm().streams().web().way(h.absolutePos(spout)) == null, "still a way to the Spout");
        n.touch(ring, far);
        h.assertTrue(n.storm().streams().web().way(h.absolutePos(spout)) != null, "the way did not come back");
        h.setBlock(far, Blocks.AIR);
        equal(h, 1, n.storm().streams().web().size());
        h.setBlock(n.heart, Blocks.AIR);
        h.assertTrue(n.spoutAt(spout).heart() == null, "the Spout still knows a Heart");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theWandRefuses(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 184, 2));
        BlockPos near = n.ring(4, 0, 0);
        BlockPos far = n.ring(0, 17, 0);
        BlockPos a = n.spout(4, 0, 4, Direction.EAST);
        BlockPos b = n.spout(6, 0, 4, Direction.EAST);
        n.touch(n.heart, far);
        equal(h, 0, n.storm().streams().web().size());
        h.setBlock(n.heart.east(2), Blocks.STONE);
        n.afresh();
        n.touch(n.heart, near);
        equal(h, 0, n.storm().streams().web().size());
        h.setBlock(n.heart.east(2), Blocks.AIR);
        n.afresh();
        n.touch(n.heart, near, a);
        equal(h, 2, n.storm().streams().web().size());
        n.afresh();
        n.touch(a, b);
        equal(h, 2, n.storm().streams().web().size());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRingInAWallLetsAStreamThrough(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 188, 2));
        for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                h.setBlock(n.heart.offset(4, y, z), Blocks.STONE);
            }
        }
        BlockPos ring = n.ring(4, 0, 0);
        BlockPos spout = n.spout(8, 0, 0, Direction.EAST);
        n.touch(n.heart, ring, spout);
        equal(h, 2, n.storm().streams().web().size());
        h.setBlock(n.heart.east(6), Blocks.STONE);
        h.runAfterDelay(20, () -> {
            h.assertTrue(n.storm().streams().web().way(h.absolutePos(spout)) == null, "it goes through stone");
            h.setBlock(n.heart.east(6), Blocks.AIR);
            h.runAfterDelay(20, () -> {
                h.assertTrue(n.storm().streams().web().way(h.absolutePos(spout)) != null, "it does not open again");
                h.succeed();
            });
        });
    }

    // ---- the three Sigils ----

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void drawEmptiesAChest(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 192, 2)).fuelled();
        BlockPos chest = n.chest(7, 0, 0, new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 30), StorageTests.named(Items.STICK, 1));
        n.reach(chest.west(), Direction.EAST, Sigil.DRAW);
        h.succeedWhen(() -> {
            equal(h, 94L, n.stored(Items.COBBLESTONE));
            equal(h, 1L, n.stored(Items.STICK));
            equal(h, 0, n.in(chest, Items.COBBLESTONE) + n.in(chest, Items.STICK));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void drawTakesOnlyWhatIsNamed(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 196, 2)).fuelled();
        BlockPos chest = n.chest(7, 0, 0, new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.STICK, 9));
        n.reach(chest.west(), Direction.EAST, Sigil.DRAW, item(Items.STICK));
        n.finallyAfter(200, () -> {
            equal(h, 9L, n.stored(Items.STICK));
            equal(h, 64, n.in(chest, Items.COBBLESTONE));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void keepCountsWhatIsOnItsWay(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 200, 2)).fuelled();
        n.store(Items.COBBLESTONE, 1000);
        BlockPos chest = n.chest(12, 0, 0, new ItemStack(Items.COBBLESTONE, 10));
        BlockPos spout = n.reach(chest.west(), Direction.EAST, Sigil.KEEP, item(Items.COBBLESTONE));
        n.spoutAt(spout).setAmount(n.player, 200);
        h.onEachTick(() -> h.assertTrue(n.in(chest, Items.COBBLESTONE) <= 200, "more than was asked"));
        n.finallyAfter(400, () -> {
            equal(h, 200, n.in(chest, Items.COBBLESTONE));
            equal(h, 810L, n.stored(Items.COBBLESTONE));
            equal(h, Wait.NOTHING, n.spoutAt(spout).waitsFor());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void saysWhenNothingAnswers(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 296, 2)).fuelled();
        n.store(Items.COBBLESTONE, 5);
        BlockPos chest = n.chest(8, 0, 0);
        BlockPos spout = n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.DIAMOND));
        h.startSequence().thenWaitUntil(() -> equal(h, Wait.NONE, n.spoutAt(spout).waitsFor())).thenExecute(() -> {
            h.assertTrue(!Wait.NONE.calls(), "it should not glow");
            n.store(Items.DIAMOND, 3);
        }).thenWaitUntil(() -> equal(h, 3, n.in(chest, Items.DIAMOND))).thenWaitUntil(() -> equal(h, Wait.NONE, n.spoutAt(spout).waitsFor()))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void welcomeNamesItemsAndAspects(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 204, 2)).fuelled();
        n.store(Items.COBBLESTONE, 100);
        n.store(Items.STICK, 20);
        n.store(Items.FEATHER, 5);
        BlockPos chest = n.chest(7, 0, 0);
        n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.STICK), Choice.of(MooringTests.aspect(h, TTAspects.VOLATUS)));
        n.finallyAfter(250, () -> {
            equal(h, 20, n.in(chest, Items.STICK));
            equal(h, 5, n.in(chest, Items.FEATHER));
            equal(h, 100L, n.stored(Items.COBBLESTONE));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void welcomeNeverSendsMoreThanFits(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 208, 2)).fuelled();
        n.store(Items.COBBLESTONE, 1000);
        h.setBlock(n.heart.offset(9, 0, 0), Blocks.HOPPER.defaultBlockState().setValue(net.minecraft.world.level.block.HopperBlock.ENABLED, false));
        BlockPos hopper = n.heart.offset(9, 0, 0);
        h.setBlock(hopper.below(), Blocks.REDSTONE_BLOCK);
        BlockPos spout = n.reach(hopper.west(), Direction.EAST, Sigil.WELCOME, item(Items.COBBLESTONE));
        h.onEachTick(() -> n.storm().streams().traffic().journeys().forEach(j -> h.assertTrue(!j.home(), "something had to turn round")));
        n.finallyAfter(300, () -> {
            equal(h, 320, n.in(hopper, Items.COBBLESTONE));
            equal(h, 680L, n.stored(Items.COBBLESTONE));
            equal(h, Wait.FULL, n.spoutAt(spout).waitsFor());
            equal(h, List.of("item.thaumation.sigil_welcome", "message.thaumation.spout.full"), n.spoutAt(spout).readout().stream()
                    .map(line -> ((TranslatableContents) line.getContents()).getKey()).toList());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void twoSpoutsThatUndoEachOtherStop(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 212, 2)).fuelled();
        n.store(Items.COBBLESTONE, 100);
        BlockPos chest = n.chest(7, 0, 0);
        BlockPos in = n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.COBBLESTONE));
        BlockPos out = n.reach(chest.south(), Direction.NORTH, Sigil.DRAW);
        h.runAfterDelay(200, () -> {
            equal(h, Wait.CLASH, n.spoutAt(in).waitsFor());
            equal(h, Wait.CLASH, n.spoutAt(out).waitsFor());
            int still = n.in(chest, Items.COBBLESTONE);
            h.runAfterDelay(200, () -> {
                equal(h, still, n.in(chest, Items.COBBLESTONE));
                h.assertTrue(n.storm().streams().traffic().isEmpty(), "still going");
                n.spoutAt(out).setChoices(n.player, List.of(item(Items.STICK)));
                h.succeedWhen(() -> equal(h, 100, n.in(chest, Items.COBBLESTONE)));
            });
        });
    }

    // ---- devices ----

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void feedsADeviceFromAboveAndBeside(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 216, 2)).fuelled();
        n.store(Items.COBBLESTONE, 64);
        BlockPos furnace = n.heart.offset(7, 0, 0);
        h.setBlock(furnace, Blocks.FURNACE);
        n.store(Items.COAL, 8);
        n.reach(furnace.above(), Direction.DOWN, Sigil.WELCOME, item(Items.COBBLESTONE));
        n.reach(furnace.west(), Direction.EAST, Sigil.WELCOME, item(Items.COAL));
        n.finallyAfter(260, () -> {
            IItemHandler in = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(furnace), Direction.UP);
            h.assertTrue(in.getStackInSlot(0).is(Items.COBBLESTONE), "nothing to smelt");
            h.assertTrue(h.getBlockState(furnace).getValue(net.minecraft.world.level.block.FurnaceBlock.LIT), "the furnace is cold");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void saysThatTheFireWouldDestroyWhatItIsToldToKeep(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 312, 2)).fuelled();
        n.store(Items.DIRT, 64);
        BlockPos furnace = n.heart.offset(7, 0, 0);
        h.setBlock(furnace, TTBlocks.INFERNAL_FURNACE.get());
        BlockPos spout = n.reach(furnace.above(), Direction.DOWN, Sigil.KEEP, item(Items.DIRT));
        h.succeedWhen(() -> {
            equal(h, Wait.BURNS, n.spoutAt(spout).waitsFor());
            equal(h, 64L, n.stored(Items.DIRT));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void feedsAnEngineAndDrawsItsWork(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 252, 2)).fuelled();
        n.store(Items.STONE, 64);
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, n.heart.offset(8, 0, 0), TTAspects.FABRICO);
        ItemStack stone = new ItemStack(Items.STONE);
        EngineTests.show(h, engine, stone, stone, ItemStack.EMPTY, stone, stone);
        List<BlockPos> beside = besideAnEngine(n);
        n.reach(beside.getFirst(), Direction.SOUTH, Sigil.WELCOME, item(Items.STONE));
        n.reach(beside.getLast(), Direction.NORTH, Sigil.DRAW);
        h.succeedWhen(() -> h.assertTrue(n.stored(Items.STONE_BRICKS) >= 32, n.stored(Items.STONE_BRICKS) + " bricks, "
                + n.stored(Items.STONE) + " stone left, Engine " + engine.state() + " with " + engine.amount() + " essentia and "
                + engine.shownItems() + ", Spouts " + n.spoutAt(beside.getFirst()).waitsFor() + " " + n.spoutAt(beside.getLast()).waitsFor()));
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFullEngineAtWorkCallsForNobody(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 304, 2)).fuelled();
        n.store(Items.COBBLESTONE, 1000);
        BlockPos at = n.heart.offset(8, 0, 0);
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, at, TTAspects.PERDITIO);
        BlockPos spout = besideAnEngine(n).getFirst();
        n.reach(spout, Direction.SOUTH, Sigil.WELCOME, item(Items.COBBLESTONE));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(n.in(at, Items.COBBLESTONE) >= 570, n.in(at, Items.COBBLESTONE) + " cobblestone in the Engine"))
                .thenExecuteFor(60, () -> {
                    equal(h, EngineState.WORKING, engine.state());
                    equal(h, Wait.NOTHING, n.spoutAt(spout).waitsFor());
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void grindsForTheStorm(GameTestHelper h) {
        worksForTheStorm(h, 284, TTAspects.PERDITIO, Items.COBBLESTONE, Items.GRAVEL, 1, null);
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void washesForTheStorm(GameTestHelper h) {
        worksForTheStorm(h, 288, TTAspects.AQUA, Items.RED_CONCRETE_POWDER, Items.RED_CONCRETE, 1, null);
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void cutsForTheStorm(GameTestHelper h) {
        worksForTheStorm(h, 292, TTAspects.INSTRUMENTUM, Items.STONE, Items.STONE_SLAB, 2, "stone_slab_from_stone_stonecutting");
    }

    /** From the storm to a Spout that keeps the Engine fed, and back through one that draws. Some of the result is in the storm already. */
    private static void worksForTheStorm(GameTestHelper h, int y, ResourceKey<IAspect> aspect, Item from, Item to, int each, String shape) {
        Net n = new Net(h, new BlockPos(2, y, 2)).fuelled();
        n.store(from, 12);
        n.store(to, 10);
        n.store(Items.GRAVEL, 7);
        long gravel = n.stored(Items.GRAVEL);
        BlockPos at = n.heart.offset(8, 0, 0);
        EssentiaEngineBlockEntity engine = EngineTests.ready(h, at, aspect);
        if (shape != null) {
            EngineWorkTests.cut(h, engine, ResourceLocation.withDefaultNamespace(shape));
        }
        List<BlockPos> beside = besideAnEngine(n);
        n.reach(beside.getFirst(), Direction.SOUTH, Sigil.KEEP, item(from));
        n.spoutAt(beside.getFirst()).setAmount(n.player, 4);
        n.reach(beside.getLast(), Direction.NORTH, Sigil.DRAW);
        int[] most = new int[1];
        h.onEachTick(() -> most[0] = Math.max(most[0], n.in(at, from)));
        int made = 12 * each + 10 + (to == Items.GRAVEL ? 7 : 0);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(n.stored(to) >= made, n.stored(to) + " of " + made + ", " + n.stored(from)
                + " left, Engine " + engine.state() + " with " + engine.amount() + ", Spouts " + n.spoutAt(beside.getFirst()).waitsFor() + " "
                + n.spoutAt(beside.getLast()).waitsFor())).thenExecuteAfter(60, () -> {
            equal(h, (long) made, n.stored(to));
            equal(h, 0L, n.stored(from));
            equal(h, to == Items.GRAVEL ? (long) made : gravel, n.stored(Items.GRAVEL));
            equal(h, 0L, n.stored(Items.SAND));
            equal(h, EngineTests.FULL - 12, engine.amount());
            h.assertTrue(most[0] >= 1 && most[0] <= 4, "fed up to " + most[0]);
        }).thenSucceed();
    }

    /** Free places to the north of an Engine and to the south of it, 8 blocks along, both in sight of the Ring. */
    private static List<BlockPos> besideAnEngine(Net n) {
        List<BlockPos> beside = new ArrayList<>();
        for (Direction side : List.of(Direction.SOUTH, Direction.NORTH)) {
            for (BlockPos pos : BlockPos.betweenClosed(n.heart.offset(8, 0, -3), n.heart.offset(8, 0, 3))) {
                if (n.h.getBlockState(pos).isAir() && n.h.getBlockState(pos.relative(side)).is(Thaumation.ESSENTIA_ENGINE.get())) {
                    beside.add(pos.immutable());
                }
            }
        }
        equal(n.h, 2, beside.size());
        return beside;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void twoSpoutsOnOneLargeChestStopToo(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 276, 2)).fuelled();
        BlockPos chest = n.heart.offset(6, 0, 0);
        h.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        h.setBlock(chest.east(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        n.store(Items.STONE, 64);
        BlockPos welcome = n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.STONE));
        BlockPos draw = n.reach(chest.east().south(), Direction.NORTH, Sigil.DRAW);
        n.finallyAfter(300, () -> {
            equal(h, Wait.CLASH, n.spoutAt(draw).waitsFor());
            equal(h, Wait.CLASH, n.spoutAt(welcome).waitsFor());
            equal(h, 64L, n.stored(Items.STONE) + n.in(chest, Items.STONE));
            h.assertTrue(n.storm().streams().traffic().isEmpty(), "the stone still goes to and fro");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerSeesWhatTravels(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 280, 2)).fuelled();
        n.store(Items.STONE, 64);
        BlockPos chest = n.heart.offset(8, 0, 0);
        h.setBlock(chest, Blocks.BARREL);
        n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.STONE));
        Flow seen = new Flow();
        h.succeedWhen(() -> {
            Streams streams = n.storm().streams();
            h.assertTrue(!streams.traffic().isEmpty(), "nothing travels");
            for (CustomPacketPayload p : streams.all()) {
                RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                if (p instanceof StretchesPayload stretches) {
                    StretchesPayload.STREAM_CODEC.encode(wire, stretches);
                    seen.receive(StretchesPayload.STREAM_CODEC.decode(wire));
                } else {
                    MovingPayload.STREAM_CODEC.encode(wire, (MovingPayload) p);
                    seen.receive(MovingPayload.STREAM_CODEC.decode(wire));
                }
            }
            equal(h, 2, seen.stretches().size());
            equal(h, 1, seen.moving().size());
            Flow.Seen stone = seen.moving().iterator().next();
            h.assertTrue(stone.moving.look().equals(ItemKey.of(new ItemStack(Items.STONE))), "it does not look like stone");
            double before = stone.at(seen.now(0));
            seen.tick();
            h.assertTrue(stone.at(seen.now(0)) > before, "it does not move on");
            for (int i = 0; i < 200; i++) {
                seen.tick();
            }
            equal(h, 0, seen.moving().size());
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void spendsNothingInAnInfernalFurnace(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 256, 2)).fuelled();
        n.store(Items.COBBLESTONE, 8);
        n.store(Items.DIRT, 64);
        BlockPos furnace = n.heart.offset(7, -1, 0);
        h.setBlock(furnace, TTBlocks.INFERNAL_FURNACE.get());
        n.reach(furnace.above(), Direction.DOWN, Sigil.WELCOME, item(Items.DIRT), item(Items.COBBLESTONE));
        n.finallyAfter(300, () -> {
            equal(h, 64L, n.stored(Items.DIRT));
            equal(h, 0L, n.stored(Items.COBBLESTONE));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void feedsAThaumatorium(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 260, 2)).fuelled();
        n.store(Items.GUNPOWDER, 8);
        BlockPos device = n.heart.offset(7, 0, 0);
        h.setBlock(device.below(), TTBlocks.CRUCIBLE.get());
        h.setBlock(device, TTBlocks.THAUMATORIUM.get());
        h.setBlock(device.above(), TTBlocks.THAUMATORIUM_TOP.get());
        n.reach(device.west(), Direction.EAST, Sigil.WELCOME, item(Items.GUNPOWDER));
        n.finallyAfter(260, () -> equal(h, 8, n.in(device, Items.GUNPOWDER)));
    }

    // ---- told by hand ----

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSigilGoesInAndComesOutByHand(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 264, 2));
        BlockPos at = n.spout(4, 0, 0, Direction.EAST);
        SpoutBlockEntity spout = n.spoutAt(at);
        Inventory mine = n.player.getInventory();
        n.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Thaumation.SIGIL_DRAW.get(), 2));
        n.use(at);
        equal(h, Sigil.DRAW, spout.sigil());
        equal(h, 1, mine.countItem(Thaumation.SIGIL_DRAW.get()));
        n.use(at);
        equal(h, 1, mine.countItem(Thaumation.SIGIL_DRAW.get()));
        n.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Thaumation.SIGIL_KEEP.get()));
        n.use(at);
        equal(h, Sigil.KEEP, spout.sigil());
        equal(h, 1, mine.countItem(Thaumation.SIGIL_DRAW.get()));
        mine.clearContent();
        n.player.setShiftKeyDown(true);
        n.use(at);
        h.assertTrue(spout.sigil() == null, "the Sigil is still there");
        equal(h, 1, mine.countItem(Thaumation.SIGIL_KEEP.get()));
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theScreenNamesThings(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 268, 2));
        SpoutBlockEntity spout = n.set(n.heart.offset(4, 0, 0), Direction.EAST, Sigil.WELCOME);
        SpoutMenu menu = new SpoutMenu(0, n.player.getInventory(), spout.getBlockPos());
        ItemStack feather = new ItemStack(Items.FEATHER, 3);
        menu.setCarried(feather);
        menu.clickMenuButton(n.player, 2);
        equal(h, List.of(item(Items.FEATHER)), spout.choices());
        var aspects = SpoutMenu.aspectsOf(feather);
        h.assertTrue(!aspects.isEmpty(), "a feather has no aspects");
        menu.clickMenuButton(n.player, SpoutMenu.FIRST_ASPECT);
        equal(h, List.of(item(Items.FEATHER), Choice.of(aspects.getFirst())), spout.choices());
        menu.clickMenuButton(n.player, SpoutMenu.FIRST_ASPECT);
        equal(h, 2, spout.choices().size());
        equal(h, 3, menu.getCarried().getCount());
        menu.setCarried(ItemStack.EMPTY);
        menu.clickMenuButton(n.player, 0);
        equal(h, List.of(Choice.of(aspects.getFirst())), spout.choices());

        spout.setSigil(n.player, Sigil.KEEP);
        equal(h, List.of(), spout.choices());
        menu.setCarried(feather);
        menu.clickMenuButton(n.player, SpoutMenu.FIRST_ASPECT);
        equal(h, List.of(), spout.choices());
        menu.clickMenuButton(n.player, 0);
        menu.setCarried(new ItemStack(Items.STONE));
        menu.clickMenuButton(n.player, 5);
        equal(h, List.of(item(Items.STONE)), spout.choices());
        int before = spout.amount();
        menu.clickMenuButton(n.player, SpoutMenu.FIRST_STEP + SpoutMenu.STEPS.length - 1);
        equal(h, before + SpoutMenu.STEPS[SpoutMenu.STEPS.length - 1], spout.amount());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSpoutRemembersWhatItWasTold(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 272, 2));
        BlockPos at = n.heart.offset(4, 0, 0);
        Choice air = Choice.of(MooringTests.aspect(h, TTAspects.AER));
        n.set(at, Direction.EAST, Sigil.WELCOME, item(Items.STONE), air).setAmount(n.player, 77);
        n.touch(n.heart, at);
        MooringTests.reload(h, at);
        SpoutBlockEntity spout = n.spoutAt(at);
        equal(h, Sigil.WELCOME, spout.sigil());
        equal(h, List.of(item(Items.STONE), air), spout.choices());
        equal(h, 77, spout.amount());
        equal(h, h.absolutePos(n.heart), spout.heart());
        h.succeed();
    }

    // ---- who may ----

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void leavesUnopenedLootAlone(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 220, 2)).fuelled();
        BlockPos chest = n.chest(7, 0, 0);
        RandomizableContainerBlockEntity loot = h.getBlockEntity(chest);
        loot.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1);
        BlockPos spout = n.reach(chest.west(), Direction.EAST, Sigil.DRAW);
        h.runAfterDelay(150, () -> {
            h.assertTrue(loot.getLootTable() != null, "the loot was made");
            equal(h, 0, n.storm().contents().vault().kinds());
            equal(h, Wait.NO_TARGET, n.spoutAt(spout).waitsFor());
            loot.setLootTable(null);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void respectsProtection(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 224, 2)).fuelled();
        BlockPos chest = n.chest(7, 0, 0, new ItemStack(Items.COBBLESTONE, 5));
        BlockPos[] spout = new BlockPos[1];
        ZephyrTests.refusing(Set.of(h.absolutePos(chest)), new ArrayList<>(), () -> spout[0] = n.reach(chest.west(), Direction.EAST, Sigil.DRAW));
        h.runAfterDelay(150, () -> {
            equal(h, 5, n.in(chest, Items.COBBLESTONE));
            equal(h, Wait.FORBIDDEN, n.spoutAt(spout[0]).waitsFor());
            n.spoutAt(spout[0]).setSigil(n.player, Sigil.DRAW);
            h.succeedWhen(() -> equal(h, 5L, n.stored(Items.COBBLESTONE)));
        });
    }

    // ---- Motus ----

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void withoutMotusItIsOnlySlow(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 228, 2));
        BlockPos chest = n.chest(5, 0, 0, new ItemStack(Items.COBBLESTONE, 64));
        n.reach(chest.west(), Direction.EAST, Sigil.DRAW);
        h.assertTrue(n.storm().streams().thirsty(), "it has Motus from nowhere");
        h.runAfterDelay(60, () -> {
            equal(h, 0L, n.stored(Items.COBBLESTONE));
            h.succeedWhen(() -> equal(h, 64L, n.stored(Items.COBBLESTONE)));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRingDrinksFromAJar(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 232, 2));
        BlockPos ring = n.ring(4, 0, 0);
        n.touch(n.heart, ring);
        var jar = MooringTests.jar(h, ring.below(), TTAspects.MOTUS);
        h.succeedWhen(() -> {
            equal(h, Config.STREAM_MOTUS.get(), n.storm().streams().motus());
            equal(h, 250 - Config.STREAM_MOTUS.get(), jar.heldAmount(Direction.UP));
        });
    }

    // ---- nothing lost ----

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void whatHasNowhereToGoComesHome(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 236, 2)).fuelled();
        n.store(Items.COBBLESTONE, 640);
        BlockPos chest = n.chest(12, 0, 0);
        BlockPos spout = n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.COBBLESTONE));
        n.when(() -> n.storm().streams().traffic().size() >= 2, () -> {
            n.breakSpout(spout);
            h.succeedWhen(() -> equal(h, 640L, n.stored(Items.COBBLESTONE) + n.in(chest, Items.COBBLESTONE)));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBrokenHeartTakesItsStreamsAlong(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 240, 2)).fuelled();
        n.store(Items.COBBLESTONE, 640);
        BlockPos chest = n.chest(12, 0, 0);
        n.reach(chest.west(), Direction.EAST, Sigil.WELCOME, item(Items.COBBLESTONE));
        n.when(() -> n.storm().streams().traffic().size() >= 2, () -> {
            int there = n.in(chest, Items.COBBLESTONE);
            n.packAndPlace();
            equal(h, 640L - there, n.stored(Items.COBBLESTONE));
            h.assertTrue(n.storm().streams().traffic().isEmpty(), "still on its way");
            h.succeed();
        });
    }

    /** Ends in a storm that holds nothing but what is on its way. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anEmptyStormWithThingsOnTheirWayStillDrops(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 244, 2)).fuelled();
        BlockPos chest = n.chest(12, 0, 0, new ItemStack(Items.DIAMOND, 3));
        n.reach(chest.west(), Direction.EAST, Sigil.DRAW);
        n.when(() -> n.in(chest, Items.DIAMOND) == 0, () -> {
            equal(h, 0L, n.stored(Items.DIAMOND));
            n.packAndPlace();
            equal(h, 3L, n.stored(Items.DIAMOND));
            h.succeed();
        });
    }

    /** Breaks, joins, parts and reloads at random for a minute, and counts everything on every tick. */
    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void nothingIsEverLostOrDoubled(GameTestHelper h) {
        Net n = new Net(h, new BlockPos(2, 248, 2)).fuelled();
        List<Item> kinds = List.of(Items.COBBLESTONE, Items.STICK, Items.ENDER_PEARL, Items.IRON_SWORD);
        n.store(Items.COBBLESTONE, 3000);
        n.store(Items.ENDER_PEARL, 100);
        BlockPos[] rings = {n.ring(3, 1, 0), n.ring(3, 0, 5), n.ring(8, 1, 3)};
        BlockPos drawn = n.chest(11, 0, 0, new ItemStack(Items.STICK, 64), new ItemStack(Items.STICK, 64), new ItemStack(Items.IRON_SWORD));
        BlockPos kept = n.chest(11, 0, 6);
        BlockPos welcomed = n.chest(5, 0, 9);
        List<BlockPos> chests = List.of(drawn, kept, welcomed);
        List<Runnable> spouts = List.of(
                () -> n.set(drawn.west(), Direction.EAST, Sigil.DRAW),
                () -> n.set(kept.west(), Direction.EAST, Sigil.KEEP, item(Items.COBBLESTONE)),
                () -> n.set(welcomed.west(), Direction.EAST, Sigil.WELCOME, item(Items.ENDER_PEARL), item(Items.STICK)));
        BlockPos[] ends = {drawn.west(), kept.west(), welcomed.west()};
        spouts.forEach(Runnable::run);
        List<BlockPos> places = new ArrayList<>(List.of(rings));
        places.addAll(List.of(ends));
        places.add(n.heart);
        Map<Item, Long> expected = n.all(kinds, chests);
        Random random = new Random(7);
        int[] most = new int[1];
        int[] moved = new int[1];
        h.onEachTick(() -> {
            if (h.getTick() > 1200) {
                h.assertTrue(most[0] > 3, "only " + most[0] + " journeys at once");
                h.assertTrue(moved[0] > 20, "only " + moved[0] + " ticks with journeys");
                h.succeed();
                return;
            }
            n.afresh();
            switch (random.nextInt(40)) {
                case 0 -> {
                    BlockPos ring = rings[random.nextInt(rings.length)];
                    h.setBlock(ring, h.getBlockState(ring).isAir() ? Thaumation.STREAM_RING.get() : Blocks.AIR);
                }
                case 1 -> n.breakSpout(ends[random.nextInt(ends.length)]);
                case 2 -> spouts.get(random.nextInt(spouts.size())).run();
                case 3 -> MooringTests.reload(h, n.heart);
                case 4 -> n.packAndPlace();
                case 5 -> {
                    BlockPos chest = chests.get(random.nextInt(chests.size()));
                    IItemHandler items = n.items(chest);
                    ItemStack taken = items.extractItem(random.nextInt(items.getSlots()), 64, false);
                    n.storm().contents().insert(taken, false, h.getLevel().registryAccess());
                }
                default -> {
                    BlockPos a = places.get(random.nextInt(places.size()));
                    BlockPos b = places.get(random.nextInt(places.size()));
                    boolean there = !h.getBlockState(a).isAir() && !h.getBlockState(b).isAir();
                    boolean joined = n.storm().streams().web().joined(h.absolutePos(a), h.absolutePos(b));
                    if (!a.equals(b) && there && (!joined || random.nextInt(12) == 0)) {
                        n.touch(a, b);
                    }
                }
            }
            int size = n.storm().streams().traffic().size();
            most[0] = Math.max(most[0], size);
            moved[0] += size > 0 ? 1 : 0;
            equal(h, expected.toString(), n.all(kinds, chests).toString());
        });
    }

    static Choice item(Item item) {
        return Choice.of(ItemKey.of(new ItemStack(item)));
    }

    /** One Eddy and what is joined to it. Places are counted from the Heart. */
    static final class Net {
        final GameTestHelper h;
        final BlockPos heart;
        ServerPlayer player;

        private record Waiting(BooleanSupplier ready, Runnable then) {
        }

        /** Our own list, as the game's cannot be added to from within. */
        private final List<Waiting> waiting = new ArrayList<>();

        Net(GameTestHelper h, BlockPos heart) {
            this.h = h;
            this.heart = heart;
            h.onEachTick(() -> {
                for (Waiting w : List.copyOf(waiting)) {
                    if (w.ready.getAsBoolean()) {
                        waiting.remove(w);
                        w.then.run();
                    }
                }
            });
            h.setBlock(heart, Thaumation.EDDY_HEART.get());
            afresh();
        }

        /** A new player, whose wand has touched nothing yet. */
        void afresh() {
            player = StorageTests.player(h, GameType.SURVIVAL);
        }

        Net fuelled() {
            MooringTests.jar(h, heart.below(), TTAspects.MOTUS);
            return this;
        }

        EddyHeartBlockEntity storm() {
            return h.getBlockEntity(heart);
        }

        SpoutBlockEntity spoutAt(BlockPos pos) {
            return h.getBlockEntity(pos);
        }

        BlockPos ring(int x, int y, int z) {
            BlockPos pos = heart.offset(x, y, z);
            h.setBlock(pos, Thaumation.STREAM_RING.get());
            return pos;
        }

        BlockPos spout(int x, int y, int z, Direction facing) {
            BlockPos pos = heart.offset(x, y, z);
            h.setBlock(pos, Thaumation.SPOUT.get().defaultBlockState().setValue(SpoutBlock.FACING, facing));
            return pos;
        }

        BlockPos chest(int x, int y, int z, ItemStack... stacks) {
            BlockPos pos = heart.offset(x, y, z);
            h.setBlock(pos, Blocks.CHEST);
            for (int i = 0; i < stacks.length; i++) {
                items(pos).insertItem(i, stacks[i].copy(), false);
            }
            return pos;
        }

        void touch(BlockPos... places) {
            for (BlockPos place : places) {
                Wand.touch(player, h.absolutePos(place));
            }
        }

        void use(BlockPos at) {
            BlockPos pos = h.absolutePos(at);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        }

        /** Breaks the Spout there, if there is one. Its Sigil falls out once, and is picked up, so that it does not lie in the way of another test. */
        void breakSpout(BlockPos at) {
            Sigil sigil = h.getLevel().getBlockEntity(h.absolutePos(at)) instanceof SpoutBlockEntity spout ? spout.sigil() : null;
            h.setBlock(at, Blocks.AIR);
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(0.5),
                    drop -> drop.isAlive() && drop.getItem().getItem() instanceof SigilItem);
            equal(h, sigil == null ? List.of() : List.of(SigilItem.of(sigil)), drops.stream().map(drop -> drop.getItem().getItem()).toList());
            drops.forEach(ItemEntity::discard);
        }

        /** Puts a Spout there, with its Sigil. */
        SpoutBlockEntity set(BlockPos at, Direction facing, Sigil sigil, Choice... choices) {
            breakSpout(at);
            h.setBlock(at, Thaumation.SPOUT.get().defaultBlockState().setValue(SpoutBlock.FACING, facing));
            SpoutBlockEntity spout = spoutAt(at);
            spout.setSigil(player, sigil);
            spout.setChoices(player, List.of(choices));
            return spout;
        }

        /** The same, joined to the Heart by a Ring above both. */
        BlockPos reach(BlockPos at, Direction facing, Sigil sigil, Choice... choices) {
            set(at, facing, sigil, choices);
            BlockPos ring = heart.above(2);
            if (h.getBlockState(ring).isAir()) {
                h.setBlock(ring, Thaumation.STREAM_RING.get());
                afresh();
                touch(heart, ring);
            }
            afresh();
            touch(ring, at);
            h.assertTrue(storm().streams().web().way(h.absolutePos(at)) != null, "not joined");
            return at;
        }

        void store(Item item, int count) {
            for (int left = count; left > 0; left -= 64) {
                h.assertTrue(storm().contents().insert(new ItemStack(item, Math.min(64, left)), false, h.getLevel().registryAccess()).isEmpty(), "no room");
            }
        }

        long stored(Item item) {
            Vault.Entry<ItemKey> entry = storm().contents().vault().entry(ItemKey.of(new ItemStack(item)));
            return entry != null ? entry.count() : named(item);
        }

        private long named(Item item) {
            long count = 0;
            for (Vault.Entry<ItemKey> entry : storm().contents().vault().entries()) {
                count += entry.key().toStack(1).is(item) ? entry.count() : 0;
            }
            return count;
        }

        IItemHandler items(BlockPos pos) {
            return h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(pos), null);
        }

        int in(BlockPos pos, Item item) {
            IItemHandler items = items(pos);
            int count = 0;
            for (int i = 0; i < items.getSlots(); i++) {
                count += items.getStackInSlot(i).is(item) ? items.getStackInSlot(i).getCount() : 0;
            }
            return count;
        }

        Map<Item, Long> all(List<Item> kinds, List<BlockPos> chests) {
            Map<Item, Long> counts = new java.util.LinkedHashMap<>();
            for (Item item : kinds) {
                long count = named(item);
                for (BlockPos chest : chests) {
                    count += in(chest, item);
                }
                for (var j : storm().streams().traffic().journeys()) {
                    count += j.item().toStack(1).is(item) ? j.count() : 0;
                }
                counts.put(item, count);
            }
            return counts;
        }

        /** Breaks the Heart as a player would, and puts it back. */
        void packAndPlace() {
            h.getLevel().destroyBlock(h.absolutePos(heart), true);
            List<ItemEntity> drops = h.getEntities(EntityType.ITEM, heart, 3).stream()
                    .filter(e -> e.isAlive() && e.getItem().is(Thaumation.EDDY_HEART_ITEM.get())).toList();
            equal(h, 1, drops.size());
            ItemStack packed = drops.getFirst().getItem().copy();
            drops.getFirst().discard();
            h.setBlock(heart, Thaumation.EDDY_HEART.get());
            storm().applyComponentsFromItemStack(packed);
        }

        void finallyAfter(int ticks, Runnable check) {
            h.runAfterDelay(ticks, () -> {
                check.run();
                h.succeed();
            });
        }

        void when(BooleanSupplier ready, Runnable then) {
            waiting.add(new Waiting(ready, then));
        }
    }
}
