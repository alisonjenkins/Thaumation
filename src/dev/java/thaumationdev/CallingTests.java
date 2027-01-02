package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.casters.FocusCaster;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Config;
import thaumation.StormCommand;
import thaumation.Thaumation;
import thaumation.calling.Calling;
import thaumation.storage.ItemKey;
import thaumation.storage.StormState;
import thaumation.stream.SigilItem;
import thaumation.storage.Vault;
import thaumationdev.StreamTests.Net;

/** A sleeping storm is called, and wakes or does not. Whatever happens, it still holds all that it held. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class CallingTests {
    private static final int JAR = 250;
    /** They run without the others, and far enough from each other, as a storm finds every jar in its reach. */
    private static final String CALLING = "calling";

    private CallingTests() {
    }

    /** A Gyre that sleeps and is full to the brim, with all that a Calling needs around it. */
    private static final class Scene {
        final GameTestHelper h;
        final Net net;
        final BlockPos east;
        final BlockPos west;
        final Map<ResourceKey<IAspect>, BlockPos> jars = new HashMap<>();
        final Map<ResourceKey<IAspect>, IEssentiaConduit> held = new HashMap<>();
        final Map<ItemKey, Long> before;
        int answered;

        Scene(GameTestHelper h, int y) {
            this.h = h;
            net = new Net(h, new BlockPos(3, y, 3));
            east = net.heart.east(2);
            west = net.heart.west(2);
            MooringTests.mooring(h, east, MooringTests.ORDO);
            MooringTests.mooring(h, west, MooringTests.ORDO);
            jar(TTAspects.ORDO, net.heart.north(2));
            jar(TTAspects.VACUOS, net.heart.south(2));
            jar(TTAspects.MOTUS, net.heart.north(2).east());
            net.storm().become(GyreTests.GYRE);
            StormCommand.fill(net.storm(), Config.GYRE_KINDS.get());
            long room = net.storm().contents().vault().limits().items() - net.storm().contents().vault().total();
            net.storm().contents().vault().restore(ItemKey.of(new ItemStack(BuiltInRegistries.ITEM.byId(1))), room);
            net.storm().become(GyreTests.ASLEEP);
            before = all();
            newcomer();
        }

        void jar(ResourceKey<IAspect> aspect, BlockPos at) {
            held.put(aspect, MooringTests.jar(h, at, aspect));
            jars.put(aspect, at);
        }

        ServerPlayer newcomer() {
            net.afresh();
            GyreTests.teach(net.player, 1);
            net.player.setPos(Vec3.atBottomCenterOf(h.absolutePos(net.heart.above(2))));
            return net.player;
        }

        Map<ItemKey, Long> all() {
            Map<ItemKey, Long> all = new HashMap<>();
            for (Vault.Entry<ItemKey> entry : net.storm().contents().vault().entries()) {
                all.put(entry.key(), entry.count());
            }
            return all;
        }

        void call() {
            Calling.touchHeart(net.player, net.storm());
        }

        boolean underWay() {
            return net.storm().calling() != null;
        }

        void started() {
            call();
            h.assertTrue(underWay(), "no Calling began");
        }

        /** How much of the essentia is gone. */
        int spent() {
            return held.values().stream().mapToInt(jar -> JAR - jar.heldAmount(Direction.UP)).sum();
        }

        void answerAll(ServerPlayer player) {
            if (underWay()) {
                for (BlockPos mooring : List.copyOf(net.storm().calling().pulled())) {
                    h.assertTrue(Calling.touchMooring(player, mooring), "nothing wanted");
                    answered++;
                }
            }
        }

        float flux() {
            return AuraHelper.getFlux(h.getLevel(), h.absolutePos(net.heart));
        }

        void unharmed(StormState state) {
            equal(h, state, net.storm().state());
            equal(h, before, all());
            h.assertTrue(!underWay(), "still under way");
            // Sigils fall past from tests that stand above this one.
            equal(h, List.of(), h.getEntities(EntityType.ITEM, net.heart, 5).stream().filter(drop -> !(drop.getItem().getItem() instanceof SigilItem)).map(drop -> drop.getItem().toString()).toList());
        }
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void wakesAGyreThatIsFull(GameTestHelper h) {
        Scene s = new Scene(h, 20);
        s.started();
        int pulls = Config.CALLING_PULLS.get();
        h.onEachTick(() -> s.answerAll(s.net.player));
        s.net.when(() -> !s.underWay(), () -> {
            equal(h, pulls, s.answered);
            equal(h, pulls * Config.CALLING_ESSENTIA.get(), s.spent());
            s.unharmed(GyreTests.WAITING);
            s.net.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHER_STAR));
            s.net.use(s.net.heart);
            equal(h, GyreTests.GYRE, s.net.storm().state());
            equal(h, s.before, s.all());
            equal(h, 1, s.net.player.getMainHandItem().getCount());
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void twoPlayersCallTogether(GameTestHelper h) {
        Scene s = new Scene(h, 34);
        s.started();
        ServerPlayer starter = s.net.player;
        ServerPlayer helper = StorageTests.player(h, GameType.SURVIVAL);
        h.onEachTick(() -> s.answerAll(s.answered % 2 == 0 ? helper : starter));
        s.net.when(() -> !s.underWay(), () -> {
            s.unharmed(GyreTests.WAITING);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void forgivesTwoSlips(GameTestHelper h) {
        Scene s = new Scene(h, 48);
        s.started();
        h.onEachTick(() -> {
            if (s.underWay() && s.net.storm().calling().shown().slips() >= Config.CALLING_SLIPS.get()) {
                s.answerAll(s.net.player);
            }
        });
        s.net.when(() -> !s.underWay(), () -> {
            equal(h, (Config.CALLING_PULLS.get() - Config.CALLING_SLIPS.get()) * Config.CALLING_ESSENTIA.get(), s.spent());
            s.unharmed(GyreTests.WAITING);
            h.succeed();
        });
    }

    private static void slipsAwayAfter(GameTestHelper h, int y, int answers) {
        Scene s = new Scene(h, y);
        s.started();
        float[] flux = new float[1];
        h.onEachTick(() -> {
            if (s.underWay()) {
                flux[0] = s.flux();
                if (s.answered < answers) {
                    s.answerAll(s.net.player);
                }
            }
        });
        s.net.when(() -> !s.underWay(), () -> {
            equal(h, s.answered * Config.CALLING_ESSENTIA.get(), s.spent());
            h.assertTrue(s.answered >= answers, "only answered " + s.answered);
            h.assertTrue(s.flux() > flux[0], "no flux");
            s.unharmed(GyreTests.ASLEEP);
            s.started();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void slipsAwayAtOnce(GameTestHelper h) {
        slipsAwayAfter(h, 62, 0);
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void slipsAwayAfterOne(GameTestHelper h) {
        slipsAwayAfter(h, 76, 1);
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void slipsAwayAfterTwo(GameTestHelper h) {
        slipsAwayAfter(h, 90, 2);
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void slipsAwayAfterThree(GameTestHelper h) {
        slipsAwayAfter(h, 104, 3);
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void slipsAwayAtTheVeryEnd(GameTestHelper h) {
        slipsAwayAfter(h, 118, Config.CALLING_PULLS.get() - Config.CALLING_SLIPS.get() - 1);
    }

    @GameTest(template = "empty", batch = CALLING)
    public static void takesNothingIfSomethingIsMissing(GameTestHelper h) {
        Scene s = new Scene(h, 132);
        Consumer<Runnable> refuses = broken -> {
            broken.run();
            s.call();
            equal(h, 0, s.spent());
            s.unharmed(GyreTests.ASLEEP);
        };
        refuses.accept(s.net::afresh);
        s.newcomer();
        ZephyrTests.refusing(Set.of(h.absolutePos(s.net.heart)), new ArrayList<>(), () -> refuses.accept(() -> { }));
        for (BlockPos jar : s.jars.values()) {
            s.newcomer();
            ZephyrTests.refusing(Set.of(h.absolutePos(jar)), new ArrayList<>(), () -> refuses.accept(() -> { }));
        }
        s.newcomer();
        refuses.accept(() -> h.setBlock(s.east, Blocks.AIR));
        refuses.accept(() -> MooringTests.mooring(h, s.east, null));
        h.setBlock(s.east, Blocks.AIR);
        MooringTests.mooring(h, s.east, MooringTests.ORDO);
        for (ResourceKey<IAspect> aspect : List.copyOf(s.jars.keySet())) {
            BlockPos at = s.jars.get(aspect);
            s.held.remove(aspect);
            refuses.accept(() -> h.setBlock(at, Blocks.AIR));
            s.jar(aspect, at);
        }
        s.started();
        h.succeed();
    }

    /** Ends a Calling in which one drink was taken, and looks at what is left of it. */
    private static void endsWith(GameTestHelper h, int y, Consumer<Scene> how) {
        Scene s = new Scene(h, y);
        s.started();
        boolean[] ended = new boolean[1];
        h.onEachTick(() -> {
            if (s.answered == 0) {
                s.answerAll(s.net.player);
            } else if (!ended[0] && s.underWay() && !s.net.storm().calling().pulled().isEmpty()) {
                ended[0] = true;
                float flux = s.flux();
                how.accept(s);
                h.runAfterDelay(12, () -> {
                    h.assertTrue(s.flux() > flux, "no flux");
                    s.unharmed(GyreTests.ASLEEP);
                    h.succeed();
                });
            }
        });
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfTheCallerLeaves(GameTestHelper h) {
        endsWith(h, 146, s -> s.net.player.setPos(s.net.player.position().add(0, Config.CALLING_LEAVE.get() + 4, 0)));
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfTheCallerLogsOut(GameTestHelper h) {
        endsWith(h, 160, s -> s.net.player.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER));
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfTheCallerDies(GameTestHelper h) {
        endsWith(h, 174, s -> s.net.player.setHealth(0));
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfTheJarsAreTaken(GameTestHelper h) {
        endsWith(h, 188, s -> s.jars.values().forEach(jar -> h.setBlock(jar, Blocks.AIR)));
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfAMooringIsTaken(GameTestHelper h) {
        endsWith(h, 202, s -> h.setBlock(s.east, Blocks.AIR));
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfTheHeartIsTaken(GameTestHelper h) {
        endsWith(h, 216, s -> s.net.packAndPlace());
    }

    /** What a restart does, and a chunk that nobody is near. */
    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 600)
    public static void endsIfTheWorldCloses(GameTestHelper h) {
        endsWith(h, 230, s -> MooringTests.reload(h, s.net.heart));
    }

    /** The harm is done once, and not at every start after that. */
    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 100)
    public static void aClosedWorldSpoilsOnce(GameTestHelper h) {
        Scene s = new Scene(h, 244);
        s.started();
        MooringTests.reload(h, s.net.heart);
        h.assertTrue(s.net.storm().saveWithoutMetadata(h.getLevel().registryAccess()).getBoolean("calling"), "forgotten too early");
        s.net.finallyAfter(10, () -> {
            h.assertTrue(!s.net.storm().saveWithoutMetadata(h.getLevel().registryAccess()).contains("calling"), "not forgotten");
            s.unharmed(GyreTests.ASLEEP);
        });
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 400)
    public static void nothingElseHappensMeanwhile(GameTestHelper h) {
        Scene s = new Scene(h, 272);
        s.started();
        Calling first = s.net.storm().calling();
        s.call();
        h.assertTrue(s.net.storm().calling() == first, "begun again");
        ServerPlayer player = s.net.player;
        player.setShiftKeyDown(true);
        s.net.use(s.net.heart);
        player.setShiftKeyDown(false);
        equal(h, GyreTests.ASLEEP, s.net.storm().state());
        h.assertTrue(player.getInventory().isEmpty(), "got the seed");
        h.assertTrue(!Calling.touchMooring(player, h.absolutePos(s.east)), "wanted too early");
        s.net.when(() -> !first.pulled().isEmpty(), () -> {
            BlockPos mooring = first.pulled().getFirst();
            ZephyrTests.refusing(Set.of(h.absolutePos(s.net.heart)), new ArrayList<>(),
                    () -> h.assertTrue(Calling.touchMooring(s.newcomer(), mooring), "ignored"));
            equal(h, 0, s.spent());
            h.assertTrue(s.underWay() && first.pulled().contains(mooring), "answered by somebody who may not");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 400)
    public static void aWandCanPointAtAMooring(GameTestHelper h) {
        Scene s = new Scene(h, 300);
        s.started();
        ServerPlayer player = s.net.player;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.stream()
                .filter(item -> item instanceof FocusCaster).findFirst().orElseThrow()));
        player.setPos(Vec3.atBottomCenterOf(h.absolutePos(s.net.heart.above(6))));
        s.net.when(() -> !s.net.storm().calling().pulled().isEmpty(), () -> {
            BlockPos mooring = s.net.storm().calling().pulled().getFirst();
            player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(mooring).add(0, 9, 0));
            h.assertTrue(!points(player), "pointed beside it");
            player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(mooring));
            h.assertTrue(points(player), "not seen");
            equal(h, Config.CALLING_ESSENTIA.get(), s.spent());
            h.succeed();
        });
    }

    private static boolean points(ServerPlayer player) {
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND)).isCanceled();
    }

    /** An Eddy that was placed asleep wakes as an Eddy. */
    @GameTest(template = "empty", batch = CALLING, timeoutTicks = 1600)
    public static void wakesAnEddyToo(GameTestHelper h) {
        Scene s = new Scene(h, 314);
        s.net.storm().clearContent();
        s.net.store(Items.EMERALD, 64);
        s.net.storm().become(StormState.DEFAULT.as(StormState.Phase.ASLEEP));
        s.started();
        h.onEachTick(() -> s.answerAll(s.net.player));
        s.net.when(() -> !s.underWay(), () -> {
            s.net.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 5));
            s.net.use(s.net.heart);
            equal(h, StormState.DEFAULT, s.net.storm().state());
            equal(h, 5L, s.net.stored(Items.DIAMOND));
            equal(h, 64L, s.net.stored(Items.EMERALD));
            h.succeed();
        });
    }
}
