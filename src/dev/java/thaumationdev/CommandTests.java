package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Config;
import thaumation.Lore;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.lunar.DeskMind;
import thaumation.storage.ItemKey;
import thaumation.stream.Choice;
import thaumation.stream.Sigil;
import thaumation.stream.SpoutBlockEntity;

/** What programs on Lunar Minds can tell Engines and Spouts. */
@PrefixGameTestTemplate(false)
public final class CommandTests {
    private static final int PATIENCE = 20_000;
    private static final BlockPos HEART = new BlockPos(12, 3, 12);
    private static final BlockPos DESK = new BlockPos(12, 2, 9);
    private static final BlockPos ENGINE = new BlockPos(4, 2, 4);

    private CommandTests() {
    }

    private static ServerPlayer scholar(GameTestHelper h, Lore... lore) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        Talk.teach(h, player, lore);
        return player;
    }

    private static Talk introduced(GameTestHelper h, ServerPlayer player) {
        Talk talk = new Talk(h).at(DESK, DeskMind.BLOCK.get());
        Talk.touch(h, player, HEART);
        Talk.touch(h, player, DESK);
        return talk;
    }

    private static EssentiaEngineBlockEntity smith(GameTestHelper h, ServerPlayer owner) {
        EssentiaEngineBlockEntity engine = EngineTests.place(h, ENGINE, owner);
        EngineTests.fill(h, engine, TTAspects.FABRICO);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        EngineTests.show(h, engine, iron, iron, iron, iron, iron, iron, iron, iron, iron);
        EngineTests.keep(h, engine, 10);
        engine.handler().insertItem(0, iron.copyWithCount(64), false);
        NameTagTests.name(h, owner, ENGINE, NameTagTests.tag("Smith", 1));
        return engine;
    }

    private static int in(GameTestHelper h, String container, Item item) {
        return ((SimpleContainer) EngineTests.read(h.getBlockEntity(ENGINE), container)).countItem(item);
    }

    private static void state(GameTestHelper h, EngineState state) {
        equal(h, state, h.<EssentiaEngineBlockEntity>getBlockEntity(ENGINE).state());
    }

    /** It ends its work first. The Governor and the player's hand both count for more, and not a thing is lost. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_engine", timeoutTicks = PATIENCE)
    public static void anEngineRestsWhenAsked(GameTestHelper h) {
        new StreamTests.Net(h, HEART);
        ServerPlayer owner = scholar(h, Lore.STREAMS);
        EngineTests.calm(h, ENGINE, 400);
        EssentiaEngineBlockEntity engine = smith(h, owner);
        Talk talk = introduced(h, owner);
        GameTestSequence then = h.startSequence().thenWaitUntil(() -> h.assertTrue((int) EngineTests.read(engine, "progress") > 5, "not at work"));
        talk.once(then, "e = engines.find('Smith') return e.name(), e.rest()", "Smith true")
                .thenWaitUntil(() -> state(h, EngineState.STILLED)).thenExecute(() -> {
                    equal(h, engine.done(), in(h, "results", Items.IRON_BLOCK));
                    h.assertTrue(engine.done() > 0, "did not finish what it had begun");
                    MooringTests.reload(h, ENGINE);
                }).thenExecuteAfter(Config.ENGINE_TICKS.get() + 20, () -> {
                    state(h, EngineState.STILLED);
                    equal(h, 64, in(h, "cells", Items.IRON_INGOT) + 9 * in(h, "results", Items.IRON_BLOCK));
                });
        talk.once(then, "local s = e.status() return s.state, s.resting, s.aspect, s.makes", "resting true fabrico minecraft:iron_block")
                .thenExecute(() -> EngineTests.flux(h, ENGINE, Config.ENGINE_FLUX_STOP.get() + 0.05))
                .thenWaitUntil(() -> state(h, EngineState.FLUX));
        talk.once(then, "return e.status().state, e.status().resting", "governor flux true");
        talk.once(then, "return e.work(), e.status().state, e.status().resting", "true governor flux false")
                .thenExecuteAfter(40, () -> state(h, EngineState.FLUX));
        talk.once(then, "return e.rest()", "true").thenExecute(() -> EngineTests.calm(h, ENGINE, 400))
                .thenWaitUntil(() -> state(h, EngineState.STILLED));
        talk.once(then, "return e.work()", "true").thenWaitUntil(() -> state(h, EngineState.WORKING));
        talk.once(then, "return e.rest()", "true").thenWaitUntil(() -> state(h, EngineState.STILLED)).thenExecute(() -> {
            BlockPos at = h.absolutePos(ENGINE);
            new EngineMenu(0, owner.getInventory(), at).clickMenuButton(owner, EngineMenu.ROUSE);
        });
        talk.once(then, "return e.rest()", "nil somebody has just roused the Engine by hand")
                .thenWaitUntil(() -> state(h, EngineState.WORKING))
                .thenExecute(() -> equal(h, 64, in(h, "cells", Items.IRON_INGOT) + 9 * in(h, "results", Items.IRON_BLOCK))).thenSucceed();
    }

    /** Only those of whoever introduced the mind, and only by a name that says which one. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_voice", timeoutTicks = PATIENCE)
    public static void findsOnlyItsFriendsEngines(GameTestHelper h) {
        new StreamTests.Net(h, HEART);
        ServerPlayer owner = scholar(h, Lore.STREAMS);
        ServerPlayer stranger = scholar(h, Lore.STREAMS);
        EngineTests.place(h, ENGINE, owner);
        EngineTests.place(h, ENGINE.east(4), owner);
        EngineTests.place(h, ENGINE.east(8), stranger);
        NameTagTests.name(h, owner, ENGINE, NameTagTests.tag("Mill", 1));
        NameTagTests.name(h, owner, ENGINE.east(8), NameTagTests.tag("Theirs", 1));
        Talk talk = introduced(h, owner);
        GameTestSequence then = h.startSequence();
        talk.once(then, "local all, more = engines.list() return #all, all[1].name(), more", "1 Mill 1");
        talk.once(then, "return engines.find('Theirs')", "nil no Engine of yours is called Theirs");
        talk.once(then, "e = engines.find('Mill') return e.status().state", "empty")
                .thenExecute(() -> NameTagTests.name(h, owner, ENGINE.east(4), NameTagTests.tag("Mill", 1)));
        talk.once(then, "return engines.find('Mill')", "nil more than one Engine is called Mill")
                .thenExecute(() -> NameTagTests.name(h, owner, ENGINE, NameTagTests.tag("Press", 1)));
        talk.once(then, "return e.rest()", "nil the Engine is gone").thenExecute(() -> {
            equal(h, 13, EngineState.UNFIT.ordinal());
            equal(h, 14, EngineState.STILLED.ordinal());
        }).thenSucceed();
    }

    private static Choice of(Item item) {
        return Choice.of(ItemKey.of(new ItemStack(item)));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_voice", timeoutTicks = PATIENCE)
    public static void tellsASpoutWhatToKeep(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART).fuelled();
        net.store(Items.WHEAT, 64);
        net.store(Items.BREAD, 64);
        ServerPlayer owner = scholar(h, Lore.STREAMS, Lore.SPOUTS);
        BlockPos chest = net.chest(5, 0, 0);
        BlockPos at = net.reach(HEART.east(4), Direction.EAST, Sigil.KEEP, of(Items.WHEAT));
        NameTagTests.name(h, owner, at, NameTagTests.tag("Larder", 1));
        net.spoutAt(at).setAmount(owner, 5);
        Talk talk = introduced(h, owner);
        GameTestSequence then = h.startSequence().thenWaitUntil(() -> equal(h, 5, net.in(chest, Items.WHEAT)));
        talk.once(then, "s = spouts.find('Larder') return s.keep('minecraft:wheat', 12)", "true")
                .thenWaitUntil(() -> equal(h, 12, net.in(chest, Items.WHEAT)));
        talk.until(then, "return s.keep('minecraft:bread')", "true").thenWaitUntil(() -> equal(h, 12, net.in(chest, Items.BREAD)));
        talk.once(then, "local t = s.status() return t.sigil, t.amount, t.named[1].name, t.waits", "keep 12 minecraft:bread nil");
        talk.once(then, "return s.draw({})", "nil the Spout does not have the Sigil of Drawing");
        talk.once(then, "return s.keep('minecraft:bread', 10000)", "ask:1: Amount 10000 out of range, from 1 to 9999");
        talk.once(then, "sleep(1) return s.keep('minecraft:bread', 1), s.keep('minecraft:bread', 2)",
                "true nil the Spout has only just been told something else").thenExecute(() -> {
                    equal(h, 64L, net.stored(Items.WHEAT) + net.in(chest, Items.WHEAT));
                    equal(h, 64L, net.stored(Items.BREAD) + net.in(chest, Items.BREAD));
                    equal(h, Sigil.KEEP, net.spoutAt(at).sigil());
                    h.assertTrue(net.spoutAt(at).actsFor(owner.getUUID()), "it acts for somebody else");
                }).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_voice", timeoutTicks = PATIENCE)
    public static void tellsASpoutWhatToDraw(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART).fuelled();
        ServerPlayer owner = scholar(h, Lore.STREAMS, Lore.SPOUTS);
        BlockPos chest = net.chest(5, 0, 0, new ItemStack(Items.WHEAT, 10), new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.STICK, 10));
        BlockPos at = net.reach(HEART.east(4), Direction.EAST, Sigil.DRAW, of(Items.DIAMOND));
        net.spoutAt(at).setChoices(owner, List.of(of(Items.DIAMOND)));
        NameTagTests.name(h, owner, at, NameTagTests.tag("Drain", 1));
        Talk talk = introduced(h, owner);
        GameTestSequence then = talk.once(h.startSequence(), "s = spouts.find('Drain') return s.draw({{name = 'minecraft:wheat'}, {aspect = 'terra'}})", "true")
                .thenWaitUntil(() -> equal(h, 20L, net.stored(Items.WHEAT) + net.stored(Items.COBBLESTONE)));
        talk.once(then, "local n = s.status().named return #n, n[1].name, n[2].aspect", "2 minecraft:wheat terra")
                .thenExecute(() -> equal(h, 10, net.in(chest, Items.STICK)));
        talk.once(then, "return s.draw({name = 'wheat', aspect = 'terra'})", "ask:1: A Spout is told either a name or an aspect at a time");
        talk.once(then, "return s.welcome({})", "ask:1: Say what is welcome, by name or by aspect");
        talk.until(then, "return s.draw({})", "true").thenWaitUntil(() -> equal(h, 10L, net.stored(Items.STICK))).thenSucceed();
    }

    /** Neither one of somebody else's, nor one that was never allowed to open what it stands at. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_voice", timeoutTicks = PATIENCE)
    public static void aSpoutKeepsToItsKeepersRights(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART).fuelled();
        net.store(Items.WHEAT, 64);
        ServerPlayer owner = scholar(h, Lore.STREAMS, Lore.SPOUTS);
        ServerPlayer stranger = scholar(h, Lore.STREAMS, Lore.SPOUTS);
        ServerPlayer novice = scholar(h, Lore.STREAMS);
        BlockPos chest = net.chest(5, 0, 0);
        BlockPos[] at = new BlockPos[1];
        TurtleTests.during((PlayerInteractEvent.RightClickBlock e) -> e.setCanceled(e.getPos().equals(h.absolutePos(chest))),
                PlayerInteractEvent.RightClickBlock.class, () -> {
                    at[0] = net.reach(HEART.east(4), Direction.EAST, Sigil.KEEP, of(Items.WHEAT));
                    net.spoutAt(at[0]).setChoices(owner, List.of(of(Items.WHEAT)));
                });
        NameTagTests.name(h, owner, at[0], NameTagTests.tag("Barred", 1));
        Talk talk = introduced(h, owner);
        GameTestSequence then = talk.until(h.startSequence(), "s = spouts.find('Barred') return s.status().waits", "forbidden");
        talk.once(then, "return s.keep('minecraft:wheat', 9)", "true").thenIdle(100)
                .thenExecute(() -> equal(h, 0, net.in(chest, Items.WHEAT)));
        talk.once(then, "return s.status().waits", "forbidden").thenExecute(() -> {
            SpoutBlockEntity spout = net.spoutAt(at[0]);
            spout.setChoices(stranger, List.of(of(Items.WHEAT)));
        });
        talk.once(then, "return s.keep('minecraft:wheat', 10)", "nil the Spout acts for somebody else");
        talk.once(then, "local all = spouts.list() return #all, spouts.find('Barred')", "0 nil no Spout of yours is called Barred")
                .thenExecute(() -> {
                    Talk.touch(h, novice, HEART);
                    Talk.touch(h, novice, DESK);
                });
        talk.once(then, "return spouts.list()", "nil whoever introduced this mind has not learned how Spouts work").thenSucceed();
    }
}
