package thaumationdev;

import static thaumationdev.StorageTests.equal;
import static thaumationdev.TurtleTests.block;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Lore;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;
import thaumation.lunar.DeskMind;
import thaumation.making.Job;
import thaumation.storage.ItemKey;
import thaumation.storage.StormState;
import thaumationdev.MakingTests.Shop;
import thaumationdev.Minds.Build;

/** What programs on Lunar Minds can ask, and what they are told. */
@PrefixGameTestTemplate(false)
public final class VoiceTests {
    private static final String BATCH = "lunar_voice";
    private static final int PATIENCE = 20_000;
    private static final BlockPos HEART = new BlockPos(12, 3, 12);
    private static final BlockPos DESK = new BlockPos(12, 2, 9);
    private static final String COUNT = "return storm.count('minecraft:wheat')";
    private static final String MUTE = "nil nobody has introduced this mind to a storm";

    private VoiceTests() {
    }

    /** A player who knows all there is to know, as they are not otherwise here. */
    private static ServerPlayer scholar(GameTestHelper h, Lore... lore) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        Talk.teach(h, player, lore);
        return player;
    }

    private static Talk desk(GameTestHelper h) {
        return new Talk(h).at(DESK, DeskMind.BLOCK.get());
    }

    private static void introduce(GameTestHelper h, ServerPlayer player, BlockPos storm, BlockPos mind) {
        Talk.touch(h, player, storm);
        Talk.touch(h, player, mind);
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void readsTheAura(GameTestHelper h) {
        Talk talk = desk(h);
        BlockPos at = h.absolutePos(DESK);
        long time = h.getLevel().getDayTime();
        GameTestSequence then = talk.once(h.startSequence(), "return aura.vis() > 0, aura.flux() >= 0, aura.pollution() >= 0 and aura.pollution() <= 1",
                "true true true");
        then.thenExecute(() -> {
            AuraHelper.addFlux(h.getLevel(), at, 40);
            talk.ask("return aura.vis(), aura.flux(), aura.pollution()");
        }).thenWaitUntil(() -> h.assertTrue(talk.answer() != null, "no answer")).thenExecute(() -> {
            String[] words = talk.answer().split(" ");
            near(h, AuraHelper.getVis(h.getLevel(), at), words[0]);
            near(h, AuraHelper.getFlux(h.getLevel(), at), words[1]);
            h.assertTrue(Double.parseDouble(words[2]) > 0, "clean");
        });
        String[] moons = {"full", "waning gibbous", "third quarter", "waning crescent", "new", "waxing crescent", "first quarter", "waxing gibbous"};
        talk.until(then, "return aura.moon()", moons[h.getLevel().getMoonPhase()]).thenExecute(() -> h.getLevel().setDayTime(time)).thenSucceed();
    }

    private static void near(GameTestHelper h, double expected, String told) {
        h.assertTrue(Math.abs(expected - Double.parseDouble(told)) < 5, "expected about " + expected + ", was told " + told);
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void otherComputersFindNothing(GameTestHelper h) {
        Talk plain = new Talk(h).at(DESK, block("computer_advanced"));
        Talk mind = new Talk(h).at(DESK.east(2), DeskMind.BLOCK.get());
        String all = "return aura ~= nil, storm ~= nil, engines ~= nil, spouts ~= nil, _G.thaumation";
        GameTestSequence then = plain.once(h.startSequence(), all, "false false false false nil");
        mind.once(then, all, "true true false false nil").thenSucceed();
    }

    /** Spoken to by wand, in the name of whoever held it, and only for as long as it is the same storm. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void isIntroducedToAStorm(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART);
        net.store(Items.WHEAT, 200);
        ServerPlayer novice = scholar(h);
        ServerPlayer scholar = scholar(h, Lore.STREAMS);
        Talk talk = desk(h);
        GameTestSequence then = talk.once(h.startSequence(), COUNT, MUTE);
        then.thenExecute(() -> Talk.touch(h, scholar, DESK));
        talk.once(then, COUNT, MUTE).thenExecute(() -> introduce(h, novice, HEART, DESK));
        talk.once(then, COUNT, MUTE).thenExecute(() -> introduce(h, scholar, HEART, DESK));
        talk.once(then, COUNT, "200");
        talk.once(then, "return storm.count('minecraft:stick'), storm.total()", "0 200");
        talk.once(then, "return storm.count('minecraft:nonsense')", "ask:1: There is no item called minecraft:nonsense")
                .thenExecute(() -> net.storm().become(StormState.DEFAULT.as(StormState.Phase.ASLEEP)));
        talk.once(then, COUNT, "nil the storm is asleep").thenExecute(() -> {
            net.storm().become(StormState.DEFAULT);
            net.storm().loadWithComponents(net.storm().saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        });
        talk.once(then, COUNT, "200").thenExecute(() -> {
            h.setBlock(HEART, Blocks.AIR);
            h.setBlock(HEART, Thaumation.EDDY_HEART.get());
            net.store(Items.WHEAT, 7);
        });
        talk.once(then, COUNT, "nil the storm is gone").thenExecute(() -> introduce(h, scholar, HEART, DESK));
        talk.once(then, COUNT, "7").thenSucceed();
    }

    /** A Ring of the storm will do as well as its Heart. What one storm holds is nothing to a mind that knows the other. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void twoPlayersAndTwoStorms(GameTestHelper h) {
        StreamTests.Net mine = new StreamTests.Net(h, HEART.west(6));
        StreamTests.Net theirs = new StreamTests.Net(h, HEART.east(6));
        mine.store(Items.WHEAT, 11);
        theirs.store(Items.WHEAT, 22);
        BlockPos ring = mine.ring(3, 0, 0);
        mine.touch(mine.heart, ring);
        ServerPlayer one = scholar(h, Lore.STREAMS);
        ServerPlayer other = scholar(h, Lore.STREAMS);
        Talk first = desk(h);
        Talk second = new Talk(h).at(DESK.north(2), DeskMind.BLOCK.get());
        introduce(h, one, ring, DESK);
        introduce(h, other, theirs.heart, DESK.north(2));
        GameTestSequence then = first.once(h.startSequence(), COUNT, "11");
        second.once(then, COUNT, "22").thenExecute(() -> {
            EngineTests.present(h, one, true);
            PlayerResearchAccess.of(one).forget(Lore.STREAMS.entry);
        });
        String unlearned = "nil whoever introduced this mind has not learned how streams work";
        first.once(then, COUNT, unlearned).thenExecute(() -> EngineTests.present(h, one, false));
        first.once(then, COUNT, unlearned);
        second.once(then, COUNT, "22").thenSucceed();
    }

    /** From the desk into a golem that is built with it, and out again when that dies. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void theIntroductionGoesWithTheMind(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART);
        net.store(Items.WHEAT, 5);
        ServerPlayer scholar = scholar(h, Lore.STREAMS);
        Talk talk = desk(h);
        introduce(h, scholar, HEART, DESK);
        Mob[] golem = new Mob[1];
        GameTestSequence then = talk.once(h.startSequence(), COUNT, "5").thenExecute(() -> {
            h.setBlock(DESK, Blocks.AIR);
            h.setBlock(DESK.below(), Blocks.STONE);
            golem[0] = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(DESK)), Build.WORKER, scholar.getUUID());
            golem[0].setData(LunarHead.MEMORY.get(), LunarMemory.of(talk.id));
            h.getLevel().addFreshEntity(golem[0]);
        });
        talk.until(then, COUNT, "5").thenExecute(() -> {
            golem[0].kill();
        }).thenWaitUntil(() -> h.assertTrue(mind(h) != null, "left no mind")).thenExecute(() -> {
            ItemStack mind = mind(h);
            h.killAllEntitiesOfClass(ItemEntity.class);
            scholar.setItemInHand(InteractionHand.MAIN_HAND, mind);
            BlockPos aside = DESK.west(4);
            h.setBlock(aside.below(), Blocks.STONE);
            h.placeAt(scholar, mind, aside.below(), Direction.UP);
            h.assertBlockPresent(DeskMind.BLOCK.get(), aside);
            h.useBlock(aside, scholar);
        });
        talk.until(then, COUNT, "5").thenSucceed();
    }

    private static ItemStack mind(GameTestHelper h) {
        return h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(DeskMind.BLOCK.get().asItem())).findFirst().orElse(null);
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void aGolemIsIntroducedByItsOwnerOnly(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART);
        net.store(Items.WHEAT, 5);
        ServerPlayer owner = scholar(h, Lore.STREAMS);
        ServerPlayer stranger = scholar(h, Lore.STREAMS);
        Talk talk = new Talk(h);
        h.setBlock(DESK.below(), Blocks.STONE);
        Mob golem = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(DESK)), Build.WORKER, owner.getUUID());
        golem.setData(LunarHead.MEMORY.get(), LunarMemory.of(talk.id));
        h.getLevel().addFreshEntity(golem);
        GameTestSequence then = talk.once(h.startSequence(), COUNT, MUTE).thenExecute(() -> introduce(h, stranger, golem));
        talk.once(then, COUNT, MUTE).thenExecute(() -> introduce(h, owner, golem));
        talk.once(then, COUNT, "5").thenSucceed();
    }

    private static void introduce(GameTestHelper h, ServerPlayer player, Mob golem) {
        Talk.touch(h, player, HEART);
        player.setItemInHand(InteractionHand.MAIN_HAND, Talk.wand());
        player.interactOn(golem, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void isNotIntroducedWhereThePlayerMayNot(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART);
        net.store(Items.WHEAT, 5);
        ServerPlayer scholar = scholar(h, Lore.STREAMS);
        Talk talk = desk(h);
        GameTestSequence then = h.startSequence();
        for (BlockPos closed : List.of(HEART, DESK)) {
            then.thenExecute(() -> {
                Talk.touch(h, scholar, HEART);
                TurtleTests.during((PlayerInteractEvent.RightClickBlock e) -> e.setCanceled(e.isCanceled() || e.getPos().equals(h.absolutePos(closed))
                        && e.getItemStack().isEmpty()), PlayerInteractEvent.RightClickBlock.class, () -> Talk.touch(h, scholar, DESK));
            });
        }
        talk.once(then, "return storm.count('minecraft:wheat')", MUTE).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void findsByNameAndByAspect(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART);
        net.store(Items.WHEAT, 20);
        net.store(Items.WHEAT_SEEDS, 30);
        net.store(Items.COBBLESTONE, 300);
        ItemStack named = new ItemStack(Items.WHEAT, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Old wheat"));
        h.assertTrue(net.storm().contents().insert(named, false, h.getLevel().registryAccess()).isEmpty(), "no room");
        Talk talk = desk(h);
        introduce(h, scholar(h, Lore.STREAMS), HEART, DESK);
        GameTestSequence then = talk.once(h.startSequence(), COUNT, "23");
        String list = " local words = {} for i, kind in ipairs(all) do words[i] = kind.name:gsub('minecraft:', '') .. '=' .. kind.count end"
                + " return table.concat(words, ','), more";
        talk.once(then, "local all, more = storm.find()" + list, "cobblestone=300,wheat_seeds=30,wheat=20,wheat=3 false");
        talk.once(then, "local all, more = storm.find({name = 'wheat'})" + list, "wheat_seeds=30,wheat=20,wheat=3 false");
        talk.once(then, "local all, more = storm.find({name = 'cobble', aspect = 'terra'})" + list, "cobblestone=300 false");
        talk.once(then, "return storm.find({aspect = 'nonsense'})", "ask:1: There is no aspect called nonsense");
        talk.once(then, "return storm.find({colour = 'red'})", "ask:1: Look for things by name or aspect, not by colour");
        talk.once(then, "return storm.find({name = 'wheat'})[3].displayName", "Old wheat");
        talk.once(then, "local l = storm.limits() return l.kinds, l.items, l.mostKinds > 4, l.mostItems > 353", "4 353 true true").thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void hasThingsMade(GameTestHelper h) {
        Shop shop = MakingTests.bakery(h, HEART);
        ServerPlayer baker = scholar(h, Lore.STREAMS, Lore.GREATER_SIGILS);
        Talk talk = desk(h);
        introduce(h, baker, HEART, DESK);
        long worth = shop.worth();
        GameTestSequence then = h.startSequence().thenWaitUntil(() -> equal(h, 3, shop.making().makeable().size()));
        talk.once(then, "job, why = storm.make('minecraft:cake', 2) return job ~= nil, why", "true nil").thenExecute(() -> {
            Job<ItemKey, BlockPos> job = shop.making().jobs().all().getFirst();
            equal(h, baker.getUUID(), job.owner());
        });
        talk.once(then, "return job.status()", "at work 0");
        talk.once(then, "return job.wait()", "true");
        talk.once(then, "return storm.count('minecraft:cake'), job.status()", "2 done 2");
        talk.once(then, "return job.cancel()", "nil done");
        talk.once(then, "job, why, lacks = storm.make('minecraft:cake', 64) return job, why, lacks['minecraft:egg'], lacks['minecraft:hay_block']",
                "nil not enough minecraft:egg, minecraft:hay_block, minecraft:milk_bucket, minecraft:sugar_cane 50 12");
        talk.once(then, "return storm.make('minecraft:stick')", "nil nothing that the storm knows makes minecraft:stick");
        talk.once(then, "return storm.make('minecraft:cake', 0)", "ask:1: Amount 0 out of range, from 1 to 9999");
        talk.once(then, "job = storm.make('minecraft:sugar', 8) return job.cancel(), job.status()", "true ending 0");
        talk.once(then, "return job.wait()", "nil called off").thenWaitUntil(() -> h.assertTrue(shop.quiet(), shop.told()))
                .thenExecute(() -> equal(h, worth, shop.worth())).thenSucceed();
    }

    /** It can ask without end, and still leaves most of the storm to others. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void cannotAskForEverythingAtOnce(GameTestHelper h) {
        Shop shop = MakingTests.bakery(h, HEART);
        Talk talk = desk(h);
        introduce(h, scholar(h, Lore.STREAMS, Lore.GREATER_SIGILS), HEART, DESK);
        GameTestSequence then = h.startSequence().thenWaitUntil(() -> equal(h, 3, shop.making().makeable().size()))
                .thenExecute(() -> shop.net.store(Items.SUGAR_CANE, 64 * 20));
        talk.once(then, "for i = 1, 4 do storm.make('minecraft:sugar', 300) end return storm.make('minecraft:sugar', 1)",
                "nil too much is being made already");
        talk.once(then, "local asks, told = {}, {} for i = 1, 200 do asks[i] = function() told[i] = select(2, storm.find({name = 'sugar'})) end end"
                + " parallel.waitForAll(table.unpack(asks)) local n = 0 for i = 1, 200 do if told[i] == 'the mind has too much to think about' then n = n + 1 end end"
                + " return n > 0 and n < 200", "true").thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void makesNothingThatItsFriendHasNotLearned(GameTestHelper h) {
        Shop shop = MakingTests.bakery(h, HEART);
        Talk talk = desk(h);
        introduce(h, scholar(h, Lore.STREAMS), HEART, DESK);
        GameTestSequence then = h.startSequence().thenWaitUntil(() -> equal(h, 3, shop.making().makeable().size()));
        talk.once(then, "return storm.make('minecraft:sugar')", "nil whoever introduced this mind has not learned the Sigil of Making");
        talk.once(then, "return storm.count('minecraft:egg')", "16").thenSucceed();
    }

    /** The Heart breaks while the storm still thinks. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void theStormGoesInTheMiddle(GameTestHelper h) {
        Shop shop = MakingTests.bakery(h, HEART);
        Talk talk = desk(h);
        introduce(h, scholar(h, Lore.STREAMS, Lore.GREATER_SIGILS), HEART, DESK);
        GameTestSequence then = h.startSequence().thenWaitUntil(() -> equal(h, 3, shop.making().makeable().size()));
        talk.once(then, "job = storm.make('minecraft:sugar', 16) return job.status()", "at work 0").thenExecute(() -> {
            talk.ask("return job.wait()");
        }).thenExecuteAfter(40, () -> h.setBlock(HEART, Blocks.AIR)).thenWaitUntil(() -> equal(h, "nil the storm is gone", talk.answer()));
        talk.once(then, "return job.status()", "nil the storm is gone");
        talk.once(then, "return storm.make('minecraft:sugar', 16)", "nil the storm is gone").thenSucceed();
    }

    /** As far as a Gyre reaches, but in a chunk that nobody keeps awake. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_voice_far", timeoutTicks = PATIENCE)
    public static void aStormThatIsNotLoaded(GameTestHelper h) {
        BlockPos heart = new BlockPos(8, 20, -100);
        GyreTests.ChunkHold all = new GyreTests.ChunkHold(h, heart.offset(-24, 0, -24), heart.offset(24, 0, 24));
        all.hold(true);
        StreamTests.Net net = new StreamTests.Net(h, heart);
        net.storm().become(GyreTests.GYRE);
        net.store(Items.WHEAT, 9);
        Talk talk = desk(h);
        introduce(h, scholar(h, Lore.STREAMS), heart, DESK);
        GameTestSequence then = talk.once(h.startSequence(), COUNT, "9")
                .thenExecute(() -> net.storm().become(StormState.DEFAULT));
        talk.once(then, COUNT, "nil too far from the storm").thenExecute(() -> {
            net.storm().become(GyreTests.GYRE);
            all.hold(false);
        }).thenWaitUntil(() -> h.assertTrue(!h.getLevel().isLoaded(h.absolutePos(heart)), "still loaded"));
        talk.once(then, COUNT, "nil the storm is too far away to hear").thenExecute(() -> {
            h.assertTrue(!h.getLevel().isLoaded(h.absolutePos(heart)), "the question loaded it");
            all.hold(true);
        });
        talk.until(then, COUNT, "9").thenExecute(() -> all.hold(false)).thenSucceed();
    }
}
