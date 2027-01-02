package thaumationdev;

import static thaumationdev.StorageTests.equal;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Config;
import thaumation.Lore;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;
import thaumation.lunar.DeskMind;
import thaumation.storage.ItemKey;
import thaumation.stream.Choice;
import thaumation.stream.Sigil;
import thaumationdev.Minds.Build;

/** What the streams bring to golems and Spouts because a program asked. In every test nothing may ever be lost or copied. */
@PrefixGameTestTemplate(false)
public final class DeliveryTests {
    private static final String BATCH = "lunar_delivery";
    private static final int PATIENCE = 20_000;
    private static final BlockPos HEART = new BlockPos(12, 3, 12);
    private static final BlockPos RING = HEART.above(2);
    private static final BlockPos DESK = new BlockPos(12, 2, 9);
    private static final BlockPos GOLEM = new BlockPos(5, 2, 6);
    private static final int WHEAT = 300;

    private DeliveryTests() {
    }

    /** A storm with wheat and a Ring, and someone who knows all about it. */
    private static final class Scene {
        final GameTestHelper h;
        final StreamTests.Net net;
        final ServerPlayer owner;
        final Talk talk;
        Mob golem;
        BlockPos chest;
        int added;

        Scene(GameTestHelper h) {
            this(h, RING);
        }

        Scene(GameTestHelper h, BlockPos ring) {
            this.h = h;
            net = new StreamTests.Net(h, HEART).fuelled();
            net.store(Items.WHEAT, WHEAT);
            h.setBlock(ring, Thaumation.STREAM_RING.get());
            net.touch(HEART, ring);
            owner = StorageTests.player(h, GameType.SURVIVAL);
            Talk.teach(h, owner, Lore.STREAMS, Lore.SPOUTS);
            talk = new Talk(h);
        }

        Scene golem() {
            h.setBlock(GOLEM.below(), Blocks.STONE);
            golem = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(GOLEM)), Build.WORKER, owner.getUUID());
            golem.setData(LunarHead.MEMORY.get(), LunarMemory.of(talk.id));
            h.getLevel().addFreshEntity(golem);
            Talk.touch(h, owner, HEART);
            owner.setItemInHand(InteractionHand.MAIN_HAND, Talk.wand());
            owner.interactOn(golem, InteractionHand.MAIN_HAND);
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.onEachTick(this::nothingLost);
            return this;
        }

        Scene spout(Sigil sigil, Choice... choices) {
            talk.at(DESK, DeskMind.BLOCK.get());
            Talk.touch(h, owner, HEART);
            Talk.touch(h, owner, DESK);
            chest = net.chest(5, 0, 0);
            net.reach(HEART.east(4), Direction.EAST, sigil, choices);
            NameTagTests.name(h, owner, HEART.east(4), NameTagTests.tag("Larder", 1));
            net.spoutAt(HEART.east(4)).setChoices(owner, List.of(choices));
            h.onEachTick(this::nothingLost);
            return this;
        }

        int held() {
            return golem == null || !golem.isAlive() ? 0 : count(golem.getMainHandItem()) + count(golem.getOffhandItem());
        }

        private static int count(ItemStack stack) {
            return stack.is(Items.WHEAT) ? stack.getCount() : 0;
        }

        int travelling() {
            return net.storm().streams().traffic().journeys().stream().mapToInt(j -> count(j.item().toStack(j.count()))).sum();
        }

        private void nothingLost() {
            int lying = h.getEntities(EntityType.ITEM).stream().filter(ItemEntity::isAlive).mapToInt(e -> count(e.getItem())).sum();
            equal(h, (long) WHEAT + added, net.stored(Items.WHEAT) + travelling() + held() + lying + (chest == null ? 0 : net.in(chest, Items.WHEAT)));
        }

        void allHome() {
            equal(h, 0, travelling());
            equal(h, (long) WHEAT, net.stored(Items.WHEAT));
        }
    }

    private static Choice of(Item item) {
        return Choice.of(ItemKey.of(new ItemStack(item)));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesToAGolemAndGoesHome(GameTestHelper h) {
        Scene s = new Scene(h).golem();
        GameTestSequence then = h.startSequence();
        s.talk.once(then, "return golem.sendHome()", "nil the golem holds nothing");
        s.talk.once(then, "return golem.call('minecraft:sugar')", "nil no minecraft:sugar");
        s.talk.once(then, "return golem.call('minecraft:wheat', 80)", "80").thenExecute(() -> equal(h, 80, s.held()));
        s.talk.once(then, "return golem.call('minecraft:wheat', 80)", "48 the golem's hands are full").thenExecute(() -> equal(h, 128, s.held()));
        s.talk.once(then, "return golem.call('minecraft:wheat')", "nil the golem's hands are full");
        s.talk.once(then, "return golem.sendHome()", "128").thenExecute(() -> equal(h, 0, s.held())).thenWaitUntil(s::allHome);
        s.talk.once(then, "return golem.call('minecraft:wheat', 0)", "ask:1: Amount 0 out of range, from 1 to 1024")
                .thenExecute(() -> h.setBlock(RING, Blocks.AIR));
        s.talk.once(then, "return golem.call('minecraft:wheat')", "nil the Heart has no Ring yet").thenSucceed();
    }

    /** Whatever happens once it has set out. */
    private static void comesHomeWhen(GameTestHelper h, String lua, String told, Consumer<Scene> mishap) {
        comesHomeWhen(h, new Scene(h), lua, told, mishap);
    }

    private static void comesHomeWhen(GameTestHelper h, Scene s, String lua, String told, Consumer<Scene> mishap) {
        s.golem();
        GameTestSequence then = h.startSequence().thenExecute(() -> s.talk.ask(lua)).thenWaitUntil(() -> equal(h, 64, s.travelling()))
                .thenExecute(() -> mishap.accept(s));
        if (told != null) {
            then.thenWaitUntil(() -> equal(h, told, s.talk.answer()));
        }
        then.thenWaitUntil(s::allHome).thenExecuteAfter(10, s::allHome).thenSucceed();
    }

    private static final String CALL = "return golem.call('minecraft:wheat', 64)";

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheGolemDies(GameTestHelper h) {
        comesHomeWhen(h, CALL, null, s -> s.golem.kill());
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheGolemIsTakenAway(GameTestHelper h) {
        comesHomeWhen(h, CALL, null, s -> s.golem.discard());
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheGolemIsPushedAway(GameTestHelper h) {
        comesHomeWhen(h, CALL, "nil the golem is not where it was", s -> s.golem.setPos(s.golem.position().add(0, 0, 5)));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheProgramEnds(GameTestHelper h) {
        comesHomeWhen(h, "parallel.waitForAny(function() golem.call('minecraft:wheat', 64) end, function() sleep(0.6) os.shutdown() end)", null, s -> { });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheHandsAreFull(GameTestHelper h) {
        comesHomeWhen(h, CALL, "nil the golem's hands are full", s -> {
            s.golem.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            s.golem.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheRingBreaks(GameTestHelper h) {
        // The Heart itself must not see the golem.
        BlockPos.betweenClosed(new BlockPos(8, 2, 8), new BlockPos(9, 4, 10)).forEach(pos -> h.setBlock(pos.immutable(), Blocks.STONE));
        BlockPos far = HEART.offset(0, 2, -8);
        comesHomeWhen(h, new Scene(h, far), CALL, "nil the stream was broken on the way", s -> h.setBlock(far, Blocks.AIR));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void comesHomeWhenTheWorldIsLoadedAgain(GameTestHelper h) {
        comesHomeWhen(h, CALL, "nil that was asked of another storm", s -> MooringTests.reload(h, HEART));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void isInTheStormWhenItIsCarriedOff(GameTestHelper h) {
        comesHomeWhen(h, CALL, null, s -> s.net.packAndPlace());
    }

    /** What has left the hands is as safe as anything else on its way home. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void getsHomeWithoutTheGolem(GameTestHelper h) {
        Scene s = new Scene(h).golem();
        GameTestSequence then = h.startSequence();
        s.talk.once(then, CALL, "64");
        s.talk.once(then, "return golem.sendHome()", "64").thenExecute(() -> {
            equal(h, 64, s.travelling());
            s.golem.discard();
            MooringTests.reload(h, HEART);
        }).thenWaitUntil(s::allHome).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void keepsWhatAFullStormCannotTake(GameTestHelper h) {
        Scene s = new Scene(h).golem();
        GameTestSequence then = h.startSequence();
        s.talk.once(then, CALL, "64").thenExecute(() -> {
            var vault = s.net.storm().contents().vault();
            s.net.store(Items.COBBLESTONE, (int) (vault.limits().items() - vault.usedItems() - 10));
        });
        s.talk.once(then, "return golem.sendHome()", "10 the storm has no room for it").thenExecute(() -> equal(h, 54, s.held())).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void sendsToASpoutByItsName(GameTestHelper h) {
        Scene s = new Scene(h).spout(Sigil.KEEP, of(Items.BREAD));
        GameTestSequence then = h.startSequence();
        s.talk.once(then, "return storm.send('minecraft:wheat', 100, 'Larder')", "100").thenExecute(() -> equal(h, 100, s.net.in(s.chest, Items.WHEAT)));
        s.talk.once(then, "return storm.send('minecraft:wheat', 1, 'Cellar')", "nil no Spout of yours is called Cellar");
        s.talk.once(then, "return storm.send('minecraft:sugar', 1, 'Larder')", "nil no minecraft:sugar");
        s.talk.once(then, "return storm.send('minecraft:wheat', 1000, 'Larder')", "200 the storm has none to give").thenExecute(() -> {
            equal(h, 300, s.net.in(s.chest, Items.WHEAT));
            s.net.spoutAt(HEART.east(4)).setSigil(s.owner, Sigil.DRAW);
        });
        s.talk.once(then, "return storm.send('minecraft:wheat', 1, 'Larder')", "nil no minecraft:wheat").thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void sendsNothingWhereThingsAreTakenOut(GameTestHelper h) {
        Scene s = new Scene(h).spout(Sigil.DRAW, of(Items.BREAD));
        GameTestSequence then = h.startSequence();
        s.talk.once(then, "return storm.send('minecraft:wheat', 1, 'Larder')", "nil the Sigil in the Spout is not one that brings things")
                .thenExecute(() -> {
                    s.allHome();
                    h.assertTrue(s.net.spoutAt(HEART.east(4)).sigil() == Sigil.DRAW, "another Sigil");
                }).thenSucceed();
    }

    private static final String SEND = "return storm.send('minecraft:wheat', 64, 'Larder')";
    private static final BlockPos SPOUT = HEART.east(4);

    /** Whatever happens to the Spout, or on the way to it, once it has set out. Its Sigil does not name what comes. */
    private static void goesBackWhen(GameTestHelper h, String told, Consumer<Scene> mishap) {
        Scene s = new Scene(h).spout(Sigil.KEEP, of(Items.BREAD));
        h.startSequence().thenExecute(() -> s.talk.ask(SEND)).thenWaitUntil(() -> equal(h, 64, s.travelling())).thenExecute(() -> mishap.accept(s))
                .thenWaitUntil(() -> equal(h, told, s.talk.answer())).thenWaitUntil(s::allHome).thenExecuteAfter(10, s::allHome).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void goesBackWhenTheSpoutBreaks(GameTestHelper h) {
        goesBackWhen(h, "nil the stream was broken on the way", s -> s.net.breakSpout(SPOUT));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void goesBackWhenTheChestBreaks(GameTestHelper h) {
        goesBackWhen(h, "nil there is nothing at the Spout to put things in", s -> {
            h.setBlock(s.chest, Blocks.AIR);
            s.chest = null;
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void goesBackWhenTheSigilChanges(GameTestHelper h) {
        goesBackWhen(h, "nil the Sigil in the Spout is not one that brings things", s -> s.net.spoutAt(SPOUT).setSigil(s.owner, Sigil.DRAW));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void goesBackWhenTheStormIsLoadedAgain(GameTestHelper h) {
        goesBackWhen(h, "nil that was asked of another storm", s -> MooringTests.reload(h, HEART));
    }

    /** What the chest has no more room for goes home, and the rest stays. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void goesBackInPartWhenTheChestFills(GameTestHelper h) {
        Scene s = new Scene(h).spout(Sigil.KEEP, of(Items.BREAD));
        h.startSequence().thenExecute(() -> s.talk.ask(SEND)).thenWaitUntil(() -> equal(h, 64, s.travelling())).thenExecute(() -> {
            IItemHandler chest = s.net.items(s.chest);
            chest.insertItem(0, new ItemStack(Items.WHEAT, 54), false);
            s.added += 54;
            for (int slot = 1; slot < chest.getSlots(); slot++) {
                chest.insertItem(slot, new ItemStack(Items.STICK, 64), false);
            }
        }).thenWaitUntil(() -> equal(h, "10 there is no room at the Spout", s.talk.answer())).thenWaitUntil(() -> {
            equal(h, 0, s.travelling());
            equal(h, 64, s.net.in(s.chest, Items.WHEAT));
        }).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void arrivesAtASpoutWithoutTheProgram(GameTestHelper h) {
        Scene s = new Scene(h).spout(Sigil.KEEP, of(Items.BREAD));
        h.startSequence().thenExecute(() -> s.talk.ask("parallel.waitForAny(function() storm.send('minecraft:wheat', 64, 'Larder') end, function() sleep(0.6) os.shutdown() end)"))
                .thenWaitUntil(() -> equal(h, 64, s.net.in(s.chest, Items.WHEAT))).thenExecuteAfter(40, () -> equal(h, 64, s.net.in(s.chest, Items.WHEAT)))
                .thenSucceed();
    }

    /** A program and a Spout share what one storm can move, and neither keeps the other waiting for ever. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void goesNoFasterThanTheStreamsDo(GameTestHelper h) {
        Scene s = new Scene(h).spout(Sigil.KEEP, of(Items.BREAD));
        s.net.store(Items.COBBLESTONE, 1280);
        BlockPos other = s.net.chest(-5, 0, 0);
        int[] begun = {0};
        long[] before = {0};
        GameTestSequence then = h.startSequence();
        s.talk.once(then, "return storm.send('minecraft:wheat', 1, 'Larder')", "1").thenExecute(() -> {
            s.net.reach(HEART.west(4), Direction.WEST, Sigil.WELCOME, of(Items.COBBLESTONE));
            before[0] = s.net.stored(Items.WHEAT) + s.net.stored(Items.COBBLESTONE);
            s.talk.ask("return storm.send('minecraft:wheat', 256, 'Larder')");
            h.onEachTick(() -> {
                begun[0]++;
                long gone = before[0] - s.net.stored(Items.WHEAT) - s.net.stored(Items.COBBLESTONE);
                double most = Config.STREAM_RATE.get() * (begun[0] / 20.0 + 1) + 64;
                h.assertTrue(gone <= most, gone + " have set out after " + begun[0] + " ticks");
            });
        }).thenWaitUntil(() -> equal(h, "256", s.talk.answer())).thenExecute(() -> {
            equal(h, 257, s.net.in(s.chest, Items.WHEAT));
            h.assertTrue(s.net.in(other, Items.COBBLESTONE) >= 128, "the Spout had to wait: " + s.net.in(other, Items.COBBLESTONE));
        }).thenSucceed();
    }
}
