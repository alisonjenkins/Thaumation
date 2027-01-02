package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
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
}
