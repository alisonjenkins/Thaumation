package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Config;
import thaumation.Lore;
import thaumation.engine.EngineMenu;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.lunar.DeskMind;

/** What programs on Lunar Minds can tell Engines. */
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
}
