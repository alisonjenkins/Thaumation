package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Config;
import thaumation.Lore;
import thaumation.Thaumation;
import thaumation.menu.EddyMenu;
import thaumation.storage.StormState;
import thaumation.storage.StormState.Phase;
import thaumation.storage.StormState.Rank;
import thaumation.stream.Sigil;
import thaumation.stream.Wait;
import thaumationdev.StreamTests.Net;

/** An Eddy folding itself around a Void Seed, and letting go of it. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class GyreTests {
    static final StormState ASLEEP = new StormState(Rank.GYRE, Phase.ASLEEP);
    static final StormState WAITING = new StormState(Rank.GYRE, Phase.WAITING);
    static final StormState GYRE = new StormState(Rank.GYRE, Phase.AWAKE);

    private GyreTests() {
    }

    static Item seed() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:void_seed"));
    }

    static void teach(ServerPlayer player, int stage) {
        PlayerResearch research = PlayerResearchAccess.of(player);
        for (Lore lore : Lore.values()) {
            research.learn(lore.entry);
            research.setStage(lore.entry, stage);
        }
    }

    private static void hold(Net net, Item item, int count) {
        net.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
    }

    private static int held(Net net) {
        return net.player.getMainHandItem().getCount();
    }

    private static int carried(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static int dropped(Net net, Item item) {
        return net.h.getEntities(EntityType.ITEM, net.heart, 6).stream().filter(e -> e.isAlive() && e.getItem().is(item))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = "empty")
    public static void seedFoldsTheStorm(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 2, 2));
        net.store(Items.EMERALD, 700);
        hold(net, seed(), 3);
        net.use(net.heart);
        equal(h, StormState.DEFAULT, net.storm().state());
        equal(h, 3L, net.stored(seed()));
        teach(net.player, 0);
        hold(net, seed(), 3);
        net.use(net.heart);
        equal(h, StormState.DEFAULT, net.storm().state());
        equal(h, 6L, net.stored(seed()));

        teach(net.player, 1);
        ServerPlayer first = net.player;
        net.afresh();
        ServerPlayer second = net.player;
        teach(second, 1);
        net.player = first;
        hold(net, seed(), 3);
        net.use(net.heart);
        equal(h, ASLEEP, net.storm().state());
        equal(h, 2, held(net));
        net.player = second;
        hold(net, seed(), 3);
        net.use(net.heart);
        equal(h, 3, held(net));
        equal(h, ASLEEP, net.storm().state());

        equal(h, 700L, net.stored(Items.EMERALD));
        equal(h, 6L, net.stored(seed()));
        equal(h, 64, net.storm().insert(new ItemStack(Items.DIRT, 64)).getCount());
        int emerald = net.storm().contents().vault().entries().getFirst().id();
        h.assertTrue(net.storm().extract(emerald, 1).isEmpty(), "a sleeping storm gave something");
        EddyMenu menu = new EddyMenu(1, second.getInventory(), h.absolutePos(net.heart));
        h.assertTrue(!menu.stillValid(second), "a sleeping storm can be searched");
        hold(net, Items.AIR, 0);
        net.use(net.heart);
        h.assertTrue(second.containerMenu == second.inventoryMenu, "a sleeping storm opened");
        equal(h, 706L, net.storm().contents().vault().total());
        h.succeed();
    }

    /** Someone may have searched the storm when another gave it the seed. */
    @GameTest(template = "empty")
    public static void openSearchClosesItself(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 2, 2));
        net.store(Items.EMERALD, 64);
        BlockPos at = h.absolutePos(net.heart);
        net.player.moveTo(at.getX(), at.getY() + 1, at.getZ());
        EddyMenu menu = new EddyMenu(1, net.player.getInventory(), at);
        h.assertTrue(menu.stillValid(net.player), "an Eddy cannot be searched");
        net.storm().become(ASLEEP);
        h.assertTrue(!menu.stillValid(net.player), "the search stayed open");
        net.storm().become(GYRE);
        h.assertTrue(menu.stillValid(net.player), "a Gyre cannot be searched");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void crouchingGivesTheSeedBack(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 2, 2));
        net.store(Items.EMERALD, 64);
        for (StormState state : List.of(ASLEEP, WAITING)) {
            net.afresh();
            net.storm().become(state);
            net.use(net.heart);
            equal(h, state, net.storm().state());
            net.player.setShiftKeyDown(true);
            net.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
            net.use(net.heart);
            equal(h, StormState.DEFAULT, net.storm().state());
            equal(h, 1, carried(net.player, seed()));
            net.player.getInventory().clearContent();
            net.use(net.heart);
            equal(h, 0, carried(net.player, seed()));
        }
        net.afresh();
        for (int i = 0; i < 36; i++) {
            net.player.getInventory().setItem(i, new ItemStack(Items.DIRT, i == 0 ? 0 : 64));
        }
        net.player.getInventory().setItem(9, new ItemStack(Items.DIRT, 64));
        net.storm().become(ASLEEP);
        net.player.setShiftKeyDown(true);
        net.use(net.heart);
        equal(h, 1, carried(net.player, seed()) + dropped(net, seed()));

        net.afresh();
        net.player.setShiftKeyDown(true);
        net.storm().become(GYRE);
        net.use(net.heart);
        equal(h, GYRE, net.storm().state());
        net.storm().become(StormState.DEFAULT.as(Phase.ASLEEP));
        net.use(net.heart);
        equal(h, StormState.DEFAULT.as(Phase.ASLEEP), net.storm().state());
        equal(h, 0, carried(net.player, seed()));
        equal(h, 64L, net.stored(Items.EMERALD));
        h.killAllEntities();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wakesWithTheFirstOffer(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 2, 2));
        net.store(Items.EMERALD, 64);
        net.storm().become(WAITING);
        net.use(net.heart);
        equal(h, WAITING, net.storm().state());
        hold(net, Items.DIAMOND, 5);
        net.use(net.heart);
        equal(h, GYRE, net.storm().state());
        equal(h, 0, held(net));
        equal(h, 5L, net.stored(Items.DIAMOND));
        equal(h, 64L, net.stored(Items.EMERALD));
        h.succeed();
    }

    /** Full or empty, a storm is still what it was after it has been carried somewhere else. */
    @GameTest(template = "empty")
    public static void breakingKeepsTheRank(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 2, 2));
        for (boolean full : new boolean[] {false, true}) {
            for (StormState state : List.of(StormState.DEFAULT, ASLEEP, WAITING, GYRE)) {
                h.setBlock(net.heart, Blocks.AIR);
                h.killAllEntities();
                h.setBlock(net.heart, Thaumation.EDDY_HEART.get());
                if (full) {
                    net.store(Items.EMERALD, 640);
                }
                net.storm().become(state);
                net.packAndPlace();
                equal(h, state, net.storm().state());
                equal(h, full ? 640L : 0L, net.stored(Items.EMERALD));
                CompoundTag saved = net.storm().saveWithFullMetadata(h.getLevel().registryAccess());
                equal(h, !state.equals(StormState.DEFAULT), saved.contains("state"));
                h.setBlock(net.heart, Blocks.AIR);
                h.killAllEntities();
                h.setBlock(net.heart, Thaumation.EDDY_HEART.get());
                net.storm().loadWithComponents(saved, h.getLevel().registryAccess());
                equal(h, state, net.storm().state());
                equal(h, full ? 640L : 0L, net.stored(Items.EMERALD));
            }
        }
        h.setBlock(net.heart, Blocks.AIR);
        h.killAllEntities();
        h.succeed();
    }

    /** A batch of its own, as the switch is the whole server's. */
    @GameTest(template = "empty", batch = "eddySleeps")
    public static void newEddiesSleepIfAsked(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 2, 2));
        net.store(Items.EMERALD, 64);
        Config.EDDY_SLEEPS.set(true);
        try {
            h.setBlock(net.heart, Blocks.AIR);
            h.killAllEntities();
            place(net, new ItemStack(Thaumation.EDDY_HEART_ITEM.get()));
            equal(h, StormState.DEFAULT.as(Phase.ASLEEP), net.storm().state());
            hold(net, Items.DIRT, 5);
            net.use(net.heart);
            equal(h, 5, held(net));
            net.storm().become(StormState.DEFAULT);
            ItemStack awake = net.h.getBlockState(net.heart).getDrops(new LootParams.Builder(h.getLevel())
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.BLOCK_ENTITY, net.storm())).getFirst();
            h.setBlock(net.heart, Blocks.AIR);
            place(net, awake);
            equal(h, StormState.DEFAULT, net.storm().state());
        } finally {
            Config.EDDY_SLEEPS.set(false);
        }
        h.setBlock(net.heart, Blocks.AIR);
        h.killAllEntities();
        place(net, new ItemStack(Thaumation.EDDY_HEART_ITEM.get()));
        equal(h, StormState.DEFAULT, net.storm().state());
        h.succeed();
    }

    private static void place(Net net, ItemStack item) {
        BlockPos at = net.h.absolutePos(net.heart);
        net.player.setItemInHand(InteractionHand.MAIN_HAND, item);
        ((BlockItem) item.getItem()).place(new BlockPlaceContext(net.h.getLevel(), net.player, InteractionHand.MAIN_HAND, item,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, true)));
    }

    /** What is on its way when the storm falls asleep still arrives, and nothing else sets out. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void journeysFinishWhileItSleeps(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 320, 2)).fuelled();
        net.store(Items.COBBLESTONE, 2000);
        ItemStack[] sticks = new ItemStack[27];
        Arrays.fill(sticks, new ItemStack(Items.STICK, 64));
        BlockPos full = net.chest(7, 0, 0, sticks);
        BlockPos empty = net.chest(-7, 0, 0);
        List<Item> kinds = List.of(Items.STICK, Items.COBBLESTONE);
        List<BlockPos> chests = List.of(full, empty);
        BlockPos in = net.reach(full.west(), Direction.EAST, Sigil.DRAW);
        BlockPos out = net.reach(empty.east(), Direction.WEST, Sigil.KEEP, StreamTests.item(Items.COBBLESTONE));
        net.spoutAt(out).setAmount(net.player, 1700);
        Map<Item, Long> before = net.all(kinds, chests);
        long[] moved = {0, 0};
        h.onEachTick(() -> equal(h, before, net.all(kinds, chests)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(net.stored(Items.STICK) > 0 && net.in(empty, Items.COBBLESTONE) > 0
                        && net.storm().streams().traffic().size() > 0, "nothing under way"))
                .thenExecute(() -> net.storm().become(ASLEEP))
                .thenExecuteAfter(60, () -> {
                    equal(h, 0, net.storm().streams().traffic().size());
                    equal(h, Wait.ASLEEP, net.spoutAt(in).waitsFor());
                    equal(h, Wait.ASLEEP, net.spoutAt(out).waitsFor());
                    moved[0] = net.stored(Items.STICK);
                    moved[1] = net.in(empty, Items.COBBLESTONE);
                })
                .thenExecuteAfter(40, () -> {
                    equal(h, moved[0], net.stored(Items.STICK));
                    equal(h, moved[1], (long) net.in(empty, Items.COBBLESTONE));
                    net.storm().become(StormState.DEFAULT);
                })
                .thenWaitUntil(() -> h.assertTrue(net.stored(Items.STICK) > moved[0]
                        && net.in(empty, Items.COBBLESTONE) > moved[1], "the streams did not go on"))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void sleepingStormCannotBeWoven(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 325, 2));
        BlockPos ring = net.ring(0, 3, 0);
        net.storm().become(ASLEEP);
        net.touch(net.heart, ring);
        equal(h, 0, net.storm().streams().web().size());
        net.storm().become(GYRE);
        net.afresh();
        net.touch(net.heart, ring);
        h.assertTrue(net.storm().streams().web().size() > 0, "a Gyre cannot be woven");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void gyreHoldsMore(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 330, 2));
        equal(h, 64, net.storm().limits().kinds());
        net.storm().become(ASLEEP);
        equal(h, 64, net.storm().limits().kinds());
        net.storm().become(GYRE);
        equal(h, 128, net.storm().limits().kinds());
        equal(h, 32_768L, net.storm().limits().items());
        equal(h, 128, net.storm().streamReach());
        equal(h, 256, net.storm().streamRate());
        h.succeed();
    }

    @GameTest(template = "empty", batch = "gyre")
    public static void gyreBearsEightMoorings(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 20, 2));
        net.storm().become(GYRE);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (BlockPos pos : List.of(net.heart.relative(side, 3), net.heart.relative(side, 3).relative(side.getClockWise(), 3))) {
                h.assertTrue(MooringTests.mooring(h, pos, MooringTests.ORDO).heart() != null, pos + " was not tied");
            }
        }
        h.assertTrue(MooringTests.mooring(h, net.heart.above(3), MooringTests.ORDO).heart() == null, "a ninth was tied");
        equal(h, 128 + 8 * 48, net.storm().limits().kinds());
        net.packAndPlace();
        equal(h, GYRE, net.storm().state());
        net.finallyAfter(60, () -> equal(h, 128 + 8 * 48, net.storm().limits().kinds()));
    }

    /** Rings upwards, a whole ribbon apart, for as far as the storm allows. */
    private static BlockPos column(Net net) {
        BlockPos last = net.heart;
        for (int y = 16; y <= 128; y += 16) {
            BlockPos ring = net.ring(0, y, 0);
            net.afresh();
            net.touch(last, ring);
            net.h.assertTrue(net.storm().streams().web().way(net.h.absolutePos(ring)) != null, "not joined at " + y);
            last = ring;
        }
        return last;
    }

    @GameTest(template = "empty", batch = "gyreFar", timeoutTicks = 1600)
    public static void gyreReachesFarAndKeepsItsPace(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 100, 2)).fuelled();
        net.storm().become(GYRE);
        BlockPos top = column(net);
        BlockPos beyond = top.above(8);
        h.setBlock(beyond, Thaumation.STREAM_RING.get());
        net.afresh();
        net.touch(top, beyond);
        h.assertTrue(net.storm().streams().web().way(h.absolutePos(beyond)) == null, "reached too far");
        h.setBlock(beyond, Blocks.AIR);
        ItemStack[] cobble = new ItemStack[27];
        Arrays.fill(cobble, new ItemStack(Items.COBBLESTONE, 64));
        List<BlockPos> chests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Direction side = Direction.from2DDataValue(i % 4);
            BlockPos chest = top.relative(side, 4).above(i / 4 * 2 - 2);
            h.setBlock(chest, Blocks.CHEST);
            for (int slot = 0; slot < 27; slot++) {
                net.items(chest).insertItem(slot, cobble[slot].copy(), false);
            }
            chests.add(chest);
            BlockPos spout = chest.relative(side.getOpposite());
            net.set(spout, side, Sigil.DRAW);
            net.afresh();
            net.touch(top, spout);
        }
        Map<Item, Long> before = net.all(List.of(Items.COBBLESTONE), chests);
        long[] first = {0, 0};
        int[] most = {0};
        h.onEachTick(() -> {
            most[0] = Math.max(most[0], net.storm().streams().traffic().size());
            equal(h, before, net.all(List.of(Items.COBBLESTONE), chests));
            long stored = net.stored(Items.COBBLESTONE);
            if (stored > 0 && first[0] == 0) {
                first[0] = h.getTick();
            }
            if (first[0] > 0 && h.getTick() == first[0] + 600) {
                long rate = stored / 30;
                LogUtils.getLogger().info("GYRE RATE {} items a second over 128 blocks, {} journeys at most", rate, most[0]);
                h.assertTrue(rate >= 200, "only " + rate + " items a second, " + most[0] + " journeys");
                h.succeed();
            }
        });
    }

    /** Anything may happen to the storm while items travel, and every one of them is still somewhere. */
    @GameTest(template = "empty", batch = "gyre", timeoutTicks = 1300)
    public static void nothingIsLostWhateverBecomesOfIt(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 60, 2)).fuelled();
        net.store(Items.COBBLESTONE, 3000);
        BlockPos[] rings = {net.ring(3, 1, 0), net.ring(3, 0, 5)};
        BlockPos full = net.chest(8, 0, 0, new ItemStack(Items.STICK, 64), new ItemStack(Items.STICK, 64));
        BlockPos empty = net.chest(8, 0, 5);
        List<BlockPos> chests = List.of(full, empty);
        List<Item> kinds = List.of(Items.STICK, Items.COBBLESTONE);
        BlockPos[] ends = {full.west(), empty.west()};
        List<Runnable> spouts = List.of(() -> net.set(ends[0], Direction.EAST, Sigil.DRAW),
                () -> net.set(ends[1], Direction.EAST, Sigil.KEEP, StreamTests.item(Items.COBBLESTONE)));
        spouts.forEach(Runnable::run);
        Map<Item, Long> before = net.all(kinds, chests);
        Random random = new Random(11);
        int[] seen = {0, 0};
        h.onEachTick(() -> {
            if (h.getTick() > 1150) {
                h.assertTrue(seen[0] > 20 && seen[1] > 0, "only " + seen[0] + " ticks with journeys, " + seen[1] + " of them asleep");
                h.succeed();
                return;
            }
            switch (random.nextInt(30)) {
                case 0 -> net.storm().become(List.of(StormState.DEFAULT, ASLEEP, WAITING, GYRE).get(random.nextInt(4)));
                case 1 -> h.setBlock(rings[random.nextInt(2)], random.nextInt(3) == 0 ? Blocks.AIR : Thaumation.STREAM_RING.get());
                case 2 -> {
                    int i = random.nextInt(2);
                    h.setBlock(ends[i], Blocks.AIR);
                    spouts.get(i).run();
                }
                case 3 -> MooringTests.reload(h, net.heart);
                case 4 -> net.packAndPlace();
                case 5 -> net.storm().contents().insert(net.items(empty).extractItem(0, 64, false), false, h.getLevel().registryAccess());
                case 6 -> net.storm().become(GYRE);
                default -> {
                    int i = random.nextInt(2);
                    for (BlockPos[] pair : new BlockPos[][] {{net.heart, rings[i]}, {rings[i], ends[i]}}) {
                        boolean there = !h.getBlockState(pair[0]).isAir() && !h.getBlockState(pair[1]).isAir();
                        if (there && !net.storm().streams().web().joined(h.absolutePos(pair[0]), h.absolutePos(pair[1]))) {
                            net.afresh();
                            net.touch(pair);
                        }
                    }
                }
            }
            if (!net.storm().streams().traffic().isEmpty()) {
                seen[0]++;
                seen[1] += net.storm().state().awake() ? 0 : 1;
            }
            equal(h, before, net.all(kinds, chests));
        });
    }

    /** Two players at once: one seed is spent, one wakes it, and the other's things are stored or kept. */
    @GameTest(template = "empty", batch = "gyre")
    public static void twoHandsAtOnce(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 100, 2));
        ServerPlayer one = net.player;
        net.afresh();
        ServerPlayer two = net.player;
        for (ServerPlayer player : List.of(one, two)) {
            teach(player, 1);
            net.player = player;
            hold(net, seed(), 1);
        }
        for (ServerPlayer player : List.of(one, two)) {
            net.player = player;
            net.use(net.heart);
        }
        equal(h, ASLEEP, net.storm().state());
        equal(h, 0, one.getMainHandItem().getCount());
        equal(h, 1, two.getMainHandItem().getCount());
        equal(h, 0L, net.stored(seed()));
        for (ServerPlayer player : List.of(one, two)) {
            net.player = player;
            hold(net, Items.AIR, 1);
            player.setShiftKeyDown(true);
            net.use(net.heart);
            player.setShiftKeyDown(false);
        }
        equal(h, StormState.DEFAULT, net.storm().state());
        equal(h, 1, carried(one, seed()) + carried(two, seed()) + dropped(net, seed()));
        net.storm().become(WAITING);
        for (ServerPlayer player : List.of(one, two)) {
            player.getInventory().clearContent();
            net.player = player;
            hold(net, Items.DIAMOND, 7);
            net.use(net.heart);
        }
        equal(h, GYRE, net.storm().state());
        equal(h, 14L, net.stored(Items.DIAMOND) + held(net) + one.getMainHandItem().getCount());
        h.succeed();
    }

    /** A stream that ends where nobody is: what was on its way comes home, and goes out again once somebody is there. */
    @GameTest(template = "empty", batch = "gyreUnloaded", timeoutTicks = 2400)
    public static void streamsWaitForUnloadedChunks(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 150, 2)).fuelled();
        net.storm().become(GYRE);
        net.store(Items.COBBLESTONE, 5000);
        ChunkHold far = new ChunkHold(h, net.heart.north(112), net.heart);
        far.hold(true);
        BlockPos last = net.heart;
        for (int z = 16; z <= 96; z += 16) {
            BlockPos ring = net.ring(0, 0, -z);
            net.afresh();
            net.touch(last, ring);
            last = ring;
        }
        BlockPos chest = net.chest(0, 0, -112);
        net.set(chest.south(), Direction.NORTH, Sigil.KEEP, StreamTests.item(Items.COBBLESTONE)).setAmount(net.player, 1728);
        net.afresh();
        net.touch(last, chest.south());
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(net.in(chest, Items.COBBLESTONE) > 0, "nothing arrived"))
                .thenExecute(() -> far.hold(false))
                .thenWaitUntil(() -> h.assertTrue(!h.getLevel().isLoaded(h.absolutePos(chest)), "still loaded"))
                .thenWaitUntil(() -> h.assertTrue(net.storm().streams().traffic().isEmpty(), "something is still under way"))
                .thenExecuteAfter(100, () -> {
                    h.assertTrue(!h.getLevel().isLoaded(h.absolutePos(chest)), "a stream loaded a chunk");
                    h.assertTrue(net.storm().streams().traffic().isEmpty(), "set out for nowhere");
                    long home = net.stored(Items.COBBLESTONE);
                    far.hold(true);
                    equal(h, 5000L, home + net.in(chest, Items.COBBLESTONE));
                })
                .thenWaitUntil(() -> equal(h, 1728, net.in(chest, Items.COBBLESTONE)))
                .thenExecute(() -> {
                    far.hold(false);
                    equal(h, 5000L - 1728, net.stored(Items.COBBLESTONE));
                })
                .thenSucceed();
    }

    /** The Heart's own chunk goes while items travel: they wait with it, and arrive when it is back. */
    @GameTest(template = "empty", batch = "gyreUnloaded", timeoutTicks = 2400)
    public static void journeysWaitWithAnUnloadedHeart(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 200, -200);
        ChunkHold all = new ChunkHold(h, heart.north(40), heart.south(8));
        all.hold(true);
        Net net = new Net(h, heart).fuelled();
        net.storm().become(GYRE);
        net.store(Items.COBBLESTONE, 2000);
        BlockPos ring = net.ring(0, 0, -16);
        BlockPos chest = net.chest(0, 0, -32);
        net.set(chest.south(), Direction.NORTH, Sigil.KEEP, StreamTests.item(Items.COBBLESTONE)).setAmount(net.player, 1000);
        net.afresh();
        net.touch(heart, ring);
        net.afresh();
        net.touch(ring, chest.south());
        List<Item> kinds = List.of(Items.COBBLESTONE);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(net.storm().streams().traffic().size() > 2, "nothing under way"))
                .thenExecute(() -> all.hold(false))
                .thenWaitUntil(() -> h.assertTrue(!h.getLevel().isLoaded(h.absolutePos(heart)) && !h.getLevel().isLoaded(h.absolutePos(chest)), "still loaded"))
                .thenExecuteAfter(40, () -> {
                    all.hold(true);
                    equal(h, GYRE, net.storm().state());
                    equal(h, 2000L, net.all(kinds, List.of(chest)).get(Items.COBBLESTONE));
                })
                .thenWaitUntil(() -> equal(h, 1000, net.in(chest, Items.COBBLESTONE)))
                .thenExecute(() -> {
                    equal(h, 2000L, net.all(kinds, List.of(chest)).get(Items.COBBLESTONE));
                    all.hold(false);
                })
                .thenSucceed();
    }

    /** Keeps the chunks between two places loaded, or lets them go. The test's own stay either way. */
    private record ChunkHold(GameTestHelper h, BlockPos from, BlockPos to) {
        void hold(boolean keep) {
            ServerLevel level = h.getLevel();
            BlockPos here = h.absolutePos(BlockPos.ZERO);
            ChunkPos.rangeClosed(new ChunkPos(h.absolutePos(from)), new ChunkPos(h.absolutePos(to))).forEach(chunk -> {
                if (chunk.getChessboardDistance(new ChunkPos(here)) > 1) {
                    level.setChunkForced(chunk.x, chunk.z, keep);
                    if (keep) {
                        level.getChunk(chunk.x, chunk.z);
                    }
                }
            });
        }
    }
}
