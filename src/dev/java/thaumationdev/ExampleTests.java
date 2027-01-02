package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Lore;
import thaumation.Thaumation;
import thaumation.engine.EngineState;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;
import thaumation.lunar.DeskMind;
import thaumationdev.Minds.Build;

/** The programs in the README do what it says. */
@PrefixGameTestTemplate(false)
public final class ExampleTests {
    private static final int PATIENCE = 20_000;
    private static final BlockPos HEART = new BlockPos(12, 3, 12);
    private static final BlockPos DESK = new BlockPos(12, 2, 9);
    private static final BlockPos ENGINE = new BlockPos(4, 2, 4);
    private static final BlockPos GOLEM = new BlockPos(5, 2, 18);

    private ExampleTests() {
    }

    private static String program(int number) {
        try {
            List<String> all = Pattern.compile("```lua\n(.*?)```", Pattern.DOTALL)
                    .matcher(Files.readString(Path.of(System.getProperty("thaumation.readme")))).results().map(found -> found.group(1)).toList();
            return all.get(number);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ServerPlayer scholar(GameTestHelper h) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        Talk.teach(h, player, Lore.STREAMS, Lore.SPOUTS, Lore.GREATER_SIGILS);
        return player;
    }

    private static Talk introduced(GameTestHelper h, ServerPlayer player) {
        Talk talk = new Talk(h).at(DESK, DeskMind.BLOCK.get());
        Talk.touch(h, player, HEART);
        Talk.touch(h, player, DESK);
        return talk;
    }

    /** This storm cannot bake bread, but it has sugar made in the same way. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_voice", timeoutTicks = PATIENCE)
    public static void keepsTheLarderFull(GameTestHelper h) {
        MakingTests.Shop shop = MakingTests.bakery(h, HEART);
        shop.net.store(Items.SUGAR_CANE, 128);
        Talk talk = introduced(h, scholar(h));
        h.startSequence().thenWaitUntil(() -> equal(h, 3, shop.making().makeable().size()))
                .thenExecute(() -> talk.ask(program(0).replace("minecraft:bread", "minecraft:sugar")))
                .thenWaitUntil(() -> equal(h, 64L, shop.net.stored(Items.SUGAR))).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_engine", timeoutTicks = PATIENCE)
    public static void letsTheSmithRest(GameTestHelper h) {
        new StreamTests.Net(h, HEART);
        ServerPlayer owner = scholar(h);
        EngineTests.calm(h, ENGINE, 400);
        EssentiaEngineBlockEntity engine = EngineTests.place(h, ENGINE, owner);
        EngineTests.fill(h, engine, TTAspects.FABRICO);
        NameTagTests.name(h, owner, ENGINE, NameTagTests.tag("Smith", 1));
        Talk talk = introduced(h, owner);
        h.startSequence().thenExecute(() -> EngineTests.flux(h, DESK, 0.22)).thenExecute(() -> talk.ask(program(1)))
                .thenWaitUntil(() -> equal(h, EngineState.STILLED, engine.shownState()))
                .thenExecute(() -> EngineTests.calm(h, DESK, 400))
                .thenWaitUntil(() -> h.assertTrue(engine.shownState() != EngineState.STILLED, "still at rest")).thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_delivery", timeoutTicks = PATIENCE)
    public static void laysADozenBricks(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, HEART).fuelled();
        net.store(Items.BRICKS, 100);
        h.setBlock(HEART.above(2), Thaumation.STREAM_RING.get());
        net.touch(HEART, HEART.above(2));
        for (int i = 0; i < 16; i++) {
            h.setBlock(GOLEM.below().north(i), Blocks.STONE);
        }
        ServerPlayer owner = scholar(h);
        Talk talk = new Talk(h);
        Mob golem = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(GOLEM)), Build.WORKER, owner.getUUID());
        golem.setData(LunarHead.MEMORY.get(), LunarMemory.of(talk.id));
        h.getLevel().addFreshEntity(golem);
        Talk.touch(h, owner, HEART);
        owner.setItemInHand(InteractionHand.MAIN_HAND, Talk.wand());
        owner.interactOn(golem, InteractionHand.MAIN_HAND);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.startSequence().thenExecute(() -> talk.ask(program(2))).thenWaitUntil(() -> {
            for (int i = 0; i < 12; i++) {
                h.assertBlockPresent(Blocks.BRICKS, GOLEM.north(i));
            }
            equal(h, 88L, net.stored(Items.BRICKS));
        }).thenSucceed();
    }
}
