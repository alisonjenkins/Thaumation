package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Config;
import thaumation.Thaumation;
import thaumation.block.BrassMooringBlockEntity;
import thaumation.block.Drunk;
import thaumation.storage.StormState;
import thaumationdev.StreamTests.Net;

/** Runed Moorings, and how a Gyre stands between its Moorings. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class RunedTests {
    private RunedTests() {
    }

    private static Net gyre(GameTestHelper h, int height) {
        Net net = new Net(h, new BlockPos(2, height, 2));
        net.storm().become(GyreTests.GYRE);
        return net;
    }

    private static void holdRuned(Net net, Drunk drunk) {
        ItemStack runed = new ItemStack(Thaumation.RUNED_MOORING_ITEM.get(), 1);
        if (drunk != null) {
            runed.set(Thaumation.DRUNK.get(), drunk);
        }
        net.player.setItemInHand(InteractionHand.MAIN_HAND, runed);
    }

    private static ItemStack held(Net net, Item item) {
        return net.player.getInventory().items.stream().filter(stack -> stack.is(item)).findFirst().orElse(ItemStack.EMPTY);
    }

    /** As many kinds as the storm holds with its one Mooring, so that it would be over its limit without it. */
    private static void fill(Net net) {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item.getDefaultInstance().getCount() == 1 && !item.getDefaultInstance().isEmpty())
                .limit(net.storm().limits().kinds()).toList();
        items.forEach(item -> h(net, net.storm().insert(new ItemStack(item)).isEmpty()));
    }

    private static void h(Net net, boolean stored) {
        net.h.assertTrue(stored, "an item did not fit");
    }

    @GameTest(template = "empty")
    public static void theTwoChangePlaces(GameTestHelper h) {
        Net net = gyre(h, 40);
        BlockPos pos = net.heart.east(3);
        MooringTests.mooring(h, pos, MooringTests.ORDO);
        equal(h, 128 + 48, net.storm().limits().kinds());
        fill(net);
        holdRuned(net, null);
        net.use(pos);
        h.assertBlockPresent(Thaumation.RUNED_MOORING.get(), pos);
        equal(h, 128 + 96, net.storm().limits().kinds());
        BrassMooringBlockEntity now = h.getBlockEntity(pos);
        equal(h, MooringTests.ORDO, now.drunk());
        equal(h, h.absolutePos(net.heart), now.heart());
        equal(h, 1, held(net, Thaumation.BRASS_MOORING_ITEM.get()).getCount());
        h.assertTrue(held(net, Thaumation.RUNED_MOORING_ITEM.get()).isEmpty(), "the Runed Mooring was not used up");
        h.assertTrue(!held(net, Thaumation.BRASS_MOORING_ITEM.get()).has(Thaumation.DRUNK.get()), "the essentia was doubled");
        equal(h, 176, net.storm().contents().vault().kinds());
        net.packAndPlace();
        net.finallyAfter(60, () -> {
            equal(h, 128 + 96, net.storm().limits().kinds());
            equal(h, 176, net.storm().contents().vault().kinds());
        });
    }

    @GameTest(template = "empty")
    public static void essentiaInTheHandGoesToTheBrass(GameTestHelper h) {
        Net net = gyre(h, 60);
        BlockPos pos = net.heart.east(3);
        MooringTests.mooring(h, pos, new Drunk(MooringTests.ORDO.essence(), 100));
        holdRuned(net, MooringTests.VACUOS);
        net.use(pos);
        equal(h, 100, h.<BrassMooringBlockEntity>getBlockEntity(pos).drunk().amount());
        equal(h, MooringTests.VACUOS, held(net, Thaumation.BRASS_MOORING_ITEM.get()).get(Thaumation.DRUNK.get()));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anEddyHasNoUseForRunes(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 80, 2));
        BlockPos pos = net.heart.east(3);
        MooringTests.mooring(h, pos, MooringTests.ORDO);
        holdRuned(net, null);
        net.use(pos);
        h.assertBlockPresent(Thaumation.BRASS_MOORING.get(), pos);
        equal(h, 1, net.player.getMainHandItem().getCount());
        h.setBlock(net.heart.west(3), Thaumation.RUNED_MOORING.get());
        net.finallyAfter(30, () -> {
            equal(h, null, h.<BrassMooringBlockEntity>getBlockEntity(net.heart.west(3)).heart());
            equal(h, 64 + 48, net.storm().limits().kinds());
        });
    }

    /** One that stands on when the seed is taken back is kept, and counts again with the next Gyre. */
    @GameTest(template = "empty")
    public static void runesWaitForTheNextGyre(GameTestHelper h) {
        Net net = gyre(h, 100);
        BlockPos pos = net.heart.east(3);
        MooringTests.mooring(h, pos, MooringTests.VACUOS);
        holdRuned(net, null);
        net.use(pos);
        equal(h, 2 * 32_768L, net.storm().limits().items());
        net.storm().become(StormState.DEFAULT);
        equal(h, 8192L, net.storm().limits().items());
        h.runAfterDelay(30, () -> {
            net.storm().become(GyreTests.GYRE);
            equal(h, 2 * 32_768L, net.storm().limits().items());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "wobble")
    public static void aLopsidedGyreGivesOffFlux(GameTestHelper h) {
        Net net = gyre(h, 20);
        BlockPos heart = h.absolutePos(net.heart);
        MooringTests.mooring(h, net.heart.east(3), MooringTests.ORDO);
        // Flux that other tests left here or next to here would stop the wobble from adding any.
        for (int x = -16; x <= 16; x += 16) {
            for (int z = -16; z <= 16; z += 16) {
                EngineTests.calm(h, net.heart.offset(x, 0, z), 400);
            }
        }
        float before = AuraHelper.getFlux(h.getLevel(), heart);
        h.runAfterDelay(60, () -> {
            equal(h, 1, net.storm().lopsided());
            h.assertTrue(AuraHelper.getFlux(h.getLevel(), heart) > before, "no flux, with " + AuraHelper.getFluxSaturation(h.getLevel(), heart) + " in the air");
            MooringTests.mooring(h, net.heart.west(4), MooringTests.VACUOS);
            h.runAfterDelay(30, () -> {
                equal(h, 0, net.storm().lopsided());
                h.succeed();
            });
        });
    }

    /** Flux does not go away by itself, so a storm that nobody looks after must not fill the air with it. */
    @GameTest(template = "empty", timeoutTicks = 1000, batch = "wobble_most")
    public static void aWobbleNeverSpoilsTheAir(GameTestHelper h) {
        Net net = gyre(h, 20);
        for (int i = 0; i < 4; i++) {
            MooringTests.mooring(h, net.heart.offset(3, i, 0), MooringTests.ORDO);
        }
        EngineTests.calm(h, net.heart, 0);
        double usual = Config.GYRE_WOBBLE_FLUX.get();
        Config.GYRE_WOBBLE_FLUX.set(60.0);
        h.runAfterDelay(800, () -> {
            Config.GYRE_WOBBLE_FLUX.set(usual);
            equal(h, 4, net.storm().lopsided());
            double flux = AuraHelper.getFluxSaturation(h.getLevel(), h.absolutePos(net.heart));
            // A little may come from around, but this would be near 1 without an end to it.
            h.assertTrue(flux >= Config.GYRE_WOBBLE_MOST.get() / 2 && flux < .2, "flux " + flux);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "wobble")
    public static void anEddyNeverWobbles(GameTestHelper h) {
        Net net = new Net(h, new BlockPos(2, 60, 2));
        MooringTests.mooring(h, net.heart.relative(Direction.EAST, 3), MooringTests.ORDO);
        h.runAfterDelay(50, () -> {
            equal(h, 0, net.storm().lopsided());
            h.succeed();
        });
    }
}
