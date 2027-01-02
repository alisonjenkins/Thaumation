package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.golem.LunarHead;
import thaumation.lunar.Lunar;
import thaumation.lunar.LunarMind;
import thaumationdev.Minds.Build;

/** Golems that do as a Lua program tells them, and as seals tell them when it does not. */
@PrefixGameTestTemplate(false)
public final class LunarTests {
    /** Tests that post work have batches of their own, or golems of other tests go and do it. */
    private static final String LUNAR = "lunar";
    /** The test server ticks as fast as it can, while computers start and run at their own pace. */
    private static final int PATIENCE = 20_000;
    /** For tests that wait until a golem no longer waits for its program, which takes five seconds by the clock. */
    private static final int LONG_PATIENCE = 200_000;
    private static final BlockPos START = new BlockPos(5, 2, 5);
    private static final UUID OWNER = UUID.fromString("2b6f4f0e-51f4-4c2c-8a44-0d5f2f7e1a10");

    private LunarTests() {
    }

    /** A golem on a stone floor two blocks thick, that looks south. */
    private static final class Scene {
        final GameTestHelper h;
        final MinecraftServer server;
        Mob golem;
        int id = -1;

        Scene(GameTestHelper h, Build build, String program) {
            this.h = h;
            server = h.getLevel().getServer();
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 11, 1, 11)) {
                h.setBlock(pos, Blocks.STONE);
            }
            golem = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(START)), build, OWNER);
            if (program != null) {
                id = Minds.teach(golem, program);
            }
        }

        Scene wake() {
            h.getLevel().addFreshEntity(golem);
            return this;
        }

        List<ItemStack> hands() {
            return ((IGolemAPI) golem).hands().contents();
        }

        Scene holds(ItemStack... stacks) {
            for (ItemStack stack : stacks) {
                h.assertTrue(((IGolemAPI) golem).hands().hold(stack).isEmpty(), "the golem could not hold " + stack);
            }
            return this;
        }

        String said() {
            return Minds.said(server, id);
        }

        void saidAll(String... lines) {
            equal(h, String.join("\n", lines) + "\n", said());
        }

        void stands(BlockPos at) {
            Vec3 off = golem.position().subtract(h.absoluteVec(Vec3.atBottomCenterOf(at)));
            h.assertTrue(off.length() < 0.05, "stands " + off + " away from the middle of " + at);
        }

        /** This item in the golem's hands, on the ground and as blocks. */
        int all(Item item) {
            int count = hands().stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum() + onGround(item);
            if (item instanceof BlockItem block) {
                for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 23, 7, 23)) {
                    count += h.getBlockState(pos).is(block.getBlock()) ? 1 : 0;
                }
            }
            return count;
        }

        int onGround(Item item) {
            return h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(s -> s.is(item))
                    .mapToInt(ItemStack::getCount).sum();
        }

        /** As the game does it: the golem is written down, goes, and a new one is made from what was written. */
        void reload() {
            CompoundTag saved = golem.saveWithoutId(new CompoundTag());
            golem.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            h.assertTrue(mind() == null, "the old golem still has a mind");
            Mob back = (Mob) golem.getType().create(h.getLevel());
            back.load(saved);
            golem = back;
            wake();
        }

        FakePlayer owner() {
            return person(h, OWNER, START.west(2));
        }

        LunarMind mind() {
            return Lunar.of(golem);
        }

        /** For programs that say so after their first order. Before that they have the golem only until they have woken. */
        void begun() {
            h.assertTrue(commands() && said().startsWith("begun\n"), "the program does not have the golem");
        }

        boolean commands() {
            return mind() != null && mind().commands();
        }
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void runsAFileOnTheGolemsOwnComputer(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "say(os.getComputerID(), golem ~= nil, turtle ~= nil)").wake();
        h.succeedWhen(() -> {
            scene.saidAll(scene.id + " true true");
            equal(h, 1L, Minds.running(scene.server, scene.id));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void aNewGolemGetsANumberAndAnOrdinaryOneDoesNot(GameTestHelper h) {
        Scene lunar = new Scene(h, Build.WORKER, null).wake();
        Mob plain = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(START.east(3))), Build.ORDINARY, OWNER);
        h.getLevel().addFreshEntity(plain);
        h.runAfterDelay(20, () -> {
            int id = lunar.golem.getData(LunarHead.MEMORY.get()).number();
            h.assertTrue(id >= 0, "no number");
            equal(h, 1L, Minds.running(lunar.server, id));
            equal(h, -1, plain.getData(LunarHead.MEMORY.get()).number());
            h.assertTrue(Lunar.of(plain) == null, "an ordinary golem has a mind");
            h.succeed();
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void oneComputerAfterReload(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "say('up') while true do golem.turnLeft() end").wake();
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("up");
                    h.assertTrue(scene.commands(), "the program does not have the golem");
                })
                .thenExecute(scene::reload)
                .thenWaitUntil(() -> {
                    scene.saidAll("up", "up");
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    equal(h, scene.id, scene.golem.getData(LunarHead.MEMORY.get()).number());
                    h.assertTrue(scene.commands(), "the program does not have the golem again");
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void opensForItsOwnerOnly(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "").wake();
        int[] opened = {0};
        FakePlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "stranger")) {
            @Override
            public OptionalInt openMenu(MenuProvider menu, Consumer<RegistryFriendlyByteBuf> extra) {
                opened[0]++;
                return OptionalInt.of(1);
            }
        };
        h.runAfterDelay(20, () -> {
            player.setPos(scene.golem.position().add(1, 0, 0));
            player.interactOn(scene.golem, InteractionHand.MAIN_HAND);
            equal(h, 0, opened[0]);
            CompoundTag tag = scene.golem.saveWithoutId(new CompoundTag());
            tag.putUUID("Owner", player.getUUID());
            scene.golem.load(tag);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            player.interactOn(scene.golem, InteractionHand.MAIN_HAND);
            equal(h, 0, opened[0]);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.interactOn(scene.golem, InteractionHand.MAIN_HAND);
            equal(h, 1, opened[0]);
            player.setShiftKeyDown(true);
            player.interactOn(scene.golem, InteractionHand.MAIN_HAND);
            equal(h, 1, opened[0]);
            h.succeed();
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void walksFromMiddleToMiddle(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                for i = 1, 3 do say(golem.forward()) end
                say(golem.turnLeft()) say(golem.forward()) say(golem.back())
                say(golem.turnRight()) say(golem.back())
                say(golem.up()) say(golem.down())
                say("end") sleep(1000)
                """).wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "true", "true", "true", "true", "true", "true", "true",
                    "false Only a golem that flies can go up", "false Only a golem that flies can go down", "end");
            scene.stands(START.south(2));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void saysWhyItCannotGo(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                say(golem.detect()) say(golem.forward()) golem.turnRight()
                say(golem.detect()) say(golem.forward()) golem.turnRight()
                say(golem.inspect()) say(select(2, golem.inspectDown()).name)
                say("end") sleep(1000)
                """);
        h.setBlock(START.south(), Blocks.OAK_PLANKS);
        h.setBlock(START.west().below(), Blocks.AIR);
        h.setBlock(START.west().below(2), Blocks.AIR);
        scene.wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "false Something is in the way", "false", "false There is no floor to walk on",
                    "false No block to inspect", "minecraft:stone", "end");
            scene.stands(START);
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void climbsSlabsAndNotBlocks(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                say(golem.forward()) say(golem.forward()) say(golem.forward()) say(golem.forward())
                say("end") sleep(1000)
                """);
        h.setBlock(START.south(), Blocks.STONE_SLAB);
        h.setBlock(START.south(3), Blocks.STONE);
        scene.wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "true", "false Something is in the way", "false Something is in the way", "end");
            scene.stands(START.south(2));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void fliesUpAndDown(GameTestHelper h) {
        Scene scene = new Scene(h, Build.FLYER, """
                say(golem.up()) say(golem.up()) say(golem.forward()) say(golem.down()) say(golem.down()) say(golem.down())
                say("end") sleep(1000)
                """).wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "true", "true", "true", "true", "false Something is in the way", "end");
            scene.stands(START.south());
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void digsAndPlacesUnderItself(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                say(golem.digDown()) say(golem.getItemCount()) say(golem.getItemDetail().name)
                golem.select(2) say(golem.placeDown()) golem.select(1)
                say(golem.forward()) say(golem.digDown()) say(golem.getItemCount())
                say("end") sleep(1000)
                """).holds(new ItemStack(Items.COBBLESTONE, 3), new ItemStack(Items.BRICKS, 1));
        scene.wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "4", "minecraft:cobblestone", "true", "true", "true", "5", "end");
            h.assertBlockPresent(Blocks.BRICKS, START.below());
            equal(h, 0, scene.onGround(Items.COBBLESTONE));
            equal(h, 5, scene.all(Items.COBBLESTONE));
            equal(h, 1, scene.all(Items.BRICKS));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void dropsWhatFullHandsCannotTake(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "say(golem.dig()) say(golem.digUp()) say('end') sleep(1000)")
                .holds(new ItemStack(Items.COBBLESTONE, 63), new ItemStack(Items.BRICKS, 64));
        h.setBlock(START.south(), Blocks.COBBLESTONE);
        h.setBlock(START.above(), Blocks.COBBLESTONE);
        int before = scene.all(Items.COBBLESTONE);
        scene.wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "true", "end");
            equal(h, before, scene.all(Items.COBBLESTONE));
            equal(h, 1, scene.onGround(Items.COBBLESTONE));
            equal(h, 64, scene.all(Items.BRICKS));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void spillsAChestAndKeepsNamedThings(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "say(golem.dig()) say('end') sleep(1000)");
        h.setBlock(START.south(), Blocks.CHEST);
        ItemStack named = new ItemStack(Items.DIAMOND, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        ((net.minecraft.world.Container) h.getBlockEntity(START.south())).setItem(0, named);
        scene.wake();
        h.succeedWhen(() -> {
            scene.saidAll("true", "end");
            equal(h, 5, scene.all(Items.DIAMOND));
            equal(h, 1, scene.all(Items.CHEST));
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void saysWhyItCannotWork(GameTestHelper h) {
        Scene scene = new Scene(h, Build.ARMLESS, """
                say(golem.dig()) say(golem.place()) say(golem.placeUp()) say(golem.getItemCount(1), golem.getItemCount(9), golem.select(9))
                say("end") sleep(1000)
                """).holds(new ItemStack(Items.STICK, 2));
        h.setBlock(START.south(), Blocks.COBBLESTONE);
        scene.wake();
        h.succeedWhen(() -> {
            scene.saidAll("false These arms cannot break blocks", "false That is not a block", "false That is not a block",
                    "2 0 false", "end");
            equal(h, 2, scene.all(Items.STICK));
            h.assertBlockPresent(Blocks.COBBLESTONE, START.south());
        });
    }

    /** What a mod that protects land does. It must see the owner, and nothing may be lost by its no. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_protected", timeoutTicks = PATIENCE)
    public static void asksAsItsOwnerAndTakesNo(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                say(golem.dig()) say(golem.placeUp()) say(golem.getItemCount()) say("end") sleep(1000)
                """).holds(new ItemStack(Items.BRICKS, 7));
        h.setBlock(START.south(), Blocks.COBBLESTONE);
        int[] asked = new int[2];
        // Only here: other tests must not notice if this one fails.
        AABB here = h.getBounds();
        Consumer<BlockEvent.BreakEvent> noBreaking = e -> {
            if (!here.contains(Vec3.atCenterOf(e.getPos()))) {
                return;
            }
            asked[0] += e.getPlayer().getUUID().equals(OWNER) ? 1 : 0;
            e.setCanceled(true);
        };
        Consumer<BlockEvent.EntityPlaceEvent> noPlacing = e -> {
            if (!here.contains(Vec3.atCenterOf(e.getPos()))) {
                return;
            }
            asked[1] += e.getEntity() != null && e.getEntity().getUUID().equals(OWNER) ? 1 : 0;
            e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, noBreaking);
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, noPlacing);
        scene.wake();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(scene.said().endsWith("end\n"), "not done"))
                .thenExecute(() -> {
                    NeoForge.EVENT_BUS.unregister(noBreaking);
                    NeoForge.EVENT_BUS.unregister(noPlacing);
                    scene.saidAll("false That place is protected", "false It cannot be placed here", "7", "end");
                    equal(h, 1, asked[0]);
                    equal(h, 1, asked[1]);
                    equal(h, 7, scene.all(Items.BRICKS));
                    h.assertBlockPresent(Blocks.COBBLESTONE, START.south());
                })
                .thenSucceed();
    }

    /** Anything in any order, with the count taken on every tick. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void neverLosesOrCopiesWhateverItDoes(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                math.randomseed(7)
                local deeds = {"dig", "digUp", "digDown", "place", "placeUp", "placeDown", "turnLeft", "forward", "back"}
                for i = 1, 150 do golem.select(math.random(2)) golem[deeds[math.random(#deeds)]]() end
                say("end") sleep(1000)
                """).holds(new ItemStack(Items.COBBLESTONE, 63), new ItemStack(Items.BRICKS, 62));
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 11, 0, 11)) {
            h.setBlock(pos, Blocks.BEDROCK);
            h.setBlock(pos.above(), Blocks.COBBLESTONE);
        }
        int stones = scene.all(Items.COBBLESTONE);
        scene.wake();
        h.onEachTick(() -> {
            equal(h, stones, scene.all(Items.COBBLESTONE));
            equal(h, 62, scene.all(Items.BRICKS));
        });
        h.succeedWhen(() -> scene.saidAll("end"));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_work_1", timeoutTicks = PATIENCE)
    public static void sealsWaitForTheProgram(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "golem.turnLeft() say('begun') sleep(5) say('end')").wake();
        Task task = Task.atBlock(null, h.absolutePos(START.south(5)));
        h.startSequence()
                .thenWaitUntil(scene::begun)
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), task))
                .thenExecuteFor(70, () -> {
                    h.assertTrue(scene.commands(), "the program lost the golem in its sleep");
                    h.assertFalse(task.isClaimed() || task.isCompleted(), "took a task while a program had it");
                })
                .thenWaitUntil(() -> scene.saidAll("begun", "end"))
                .thenWaitUntil(() -> h.assertTrue(task.isCompleted(), "the task is not done"))
                .thenExecute(() -> h.assertFalse(scene.commands(), "a program still has the golem"))
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_work_2", timeoutTicks = LONG_PATIENCE)
    public static void letsGoOfATaskWhenAProgramStarts(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "while not fs.exists('go') do sleep(0.05) end golem.turnLeft() say('begun') sleep(3) say('end')").wake();
        Task task = Task.atBlock(null, h.absolutePos(new BlockPos(20, 2, 5)));
        for (BlockPos pos : BlockPos.betweenClosed(12, 1, 0, 22, 1, 11)) {
            h.setBlock(pos, Blocks.SOUL_SAND);
        }
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(scene.mind() != null && scene.mind().isOn() && !scene.commands(), "the golem still waits for its program"))
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), task))
                .thenWaitUntil(() -> h.assertTrue(task.isClaimed(), "the task is not taken"))
                .thenExecute(() -> Minds.write(scene.server, scene.id, "go", ""))
                .thenWaitUntil(scene::begun)
                .thenWaitUntil(() -> h.assertFalse(task.isClaimed() || task.isCompleted(), "the task is stuck with the golem"))
                .thenExecute(() -> h.assertTrue(scene.commands(), "the program was over before the golem let go"))
                .thenWaitUntil(() -> scene.saidAll("begun", "end"))
                .thenWaitUntil(() -> h.assertTrue(task.isCompleted(), "the task is not done"))
                .thenSucceed();
    }

    /** A golem that is loaded again must not be called away before its program has said a word, or that begins elsewhere. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_waking", timeoutTicks = LONG_PATIENCE)
    public static void staysWhileItsProgramStarts(GameTestHelper h) {
        Task task = Task.atBlock(null, h.absolutePos(START.south(5)));
        Task later = Task.atBlock(null, h.absolutePos(START.south(5)));
        GolemHelper.addGolemTask(h.getLevel(), task);
        Scene scene = new Scene(h, Build.WORKER, "while true do sleep(0.05) end").wake();
        h.startSequence()
                .thenExecuteFor(60, () -> {
                    h.assertFalse(task.isClaimed() || task.isCompleted(), "called away before its program could speak");
                    scene.stands(START);
                })
                .thenWaitUntil(() -> h.assertFalse(scene.commands(), "a program that wants nothing of it keeps it from its work"))
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), later))
                .thenWaitUntil(() -> h.assertTrue(later.isCompleted(), "the task is not done"))
                .thenSucceed();
    }

    /** What is under it must be what was under it when the world was left. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_near_work", timeoutTicks = LONG_PATIENCE)
    public static void digsWhereItWasLeftThoughWorkIsNear(GameTestHelper h) {
        GolemHelper.addGolemTask(h.getLevel(), Task.atBlock(null, h.absolutePos(START.south(5))));
        digsAndPlacesUnderItself(h);
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_again", timeoutTicks = PATIENCE)
    public static void staysWhileItsProgramStartsAgain(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                if fs.exists("again") then sleep(1) say(golem.turnLeft()) sleep(1000) end
                fs.open("again", "w").close()
                golem.turnLeft() say("begun")
                while not fs.exists("go") do sleep(0.05) end
                os.reboot()
                """).wake();
        Task task = Task.atBlock(null, h.absolutePos(START.south(5)));
        h.startSequence()
                .thenWaitUntil(scene::begun)
                .thenExecute(() -> {
                    GolemHelper.addGolemTask(h.getLevel(), task);
                    h.onEachTick(() -> h.assertFalse(task.isClaimed() || task.isCompleted(), "called away while its program starts again"));
                    Minds.write(scene.server, scene.id, "go", "");
                })
                .thenWaitUntil(() -> scene.saidAll("begun", "true"))
                .thenExecute(() -> scene.stands(START))
                .thenSucceed();
    }

    /** The same with a real seal, which finds work for golems by itself. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_work_3", timeoutTicks = PATIENCE)
    public static void collectsForASealOnceTheProgramEnds(GameTestHelper h) {
        Scene scene = new Scene(h, Build.ARMLESS, "golem.turnLeft() say('begun') sleep(6) say('end')").wake();
        BlockPos sealed = START.south(4).below();
        h.startSequence()
                .thenWaitUntil(scene::begun)
                .thenExecute(() -> {
                    FakePlayer player = new FakePlayer(h.getLevel(), new GameProfile(OWNER, "owner"));
                    player.setPos(h.absoluteVec(Vec3.atCenterOf(START.south(6))));
                    ItemStack seal = GolemHelper.getSealStack(ResourceLocation.parse("thaumaturge:pickup"));
                    player.setItemInHand(InteractionHand.MAIN_HAND, seal);
                    BlockPos at = h.absolutePos(sealed);
                    seal.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
                    h.assertTrue(GolemHelper.getSealEntity(h.getLevel(), new SealPos(at, Direction.UP)) != null, "no seal");
                    h.spawnItem(Items.WHEAT, Vec3.atBottomCenterOf(sealed.above()));
                })
                .thenExecuteFor(90, () -> equal(h, 1, scene.onGround(Items.WHEAT)))
                .thenWaitUntil(() -> scene.saidAll("begun", "end"))
                .thenWaitUntil(() -> {
                    equal(h, 0, scene.onGround(Items.WHEAT));
                    equal(h, 1, scene.all(Items.WHEAT));
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void answersThoughAFetterHoldsIt(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                golem.turnLeft() say('begun') sleep(2) say(golem.forward()) sleep(2) say(golem.forward()) say("end") sleep(1000)
                """);
        h.setBlock(START.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturge:golem_fetter")));
        scene.wake();
        h.startSequence()
                .thenWaitUntil(scene::begun)
                .thenIdle(10)
                .thenExecute(() -> h.setBlock(START.below(2), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> scene.saidAll("begun", "false Something holds the golem fast"))
                .thenExecute(() -> {
                    scene.stands(START);
                    h.setBlock(START.below(2), Blocks.STONE);
                })
                .thenWaitUntil(() -> {
                    scene.saidAll("begun", "false Something holds the golem fast", "true", "end");
                    scene.stands(START.east());
                })
                .thenSucceed();
    }

    /** The bell makes a golem follow its owner, for which Thaumaturge throws all its goals away and begins anew. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR + "_work_4", timeoutTicks = PATIENCE)
    public static void outlastsTheBell(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "golem.turnLeft() say('begun') for i = 1, 19 do golem.turnLeft() end say('end')").wake();
        EntityThaumaturgeGolem golem = (EntityThaumaturgeGolem) scene.golem;
        Task task = Task.atBlock(null, h.absolutePos(START.south(5)));
        h.startSequence()
                .thenWaitUntil(scene::begun)
                .thenIdle(10)
                .thenExecute(() -> {
                    golem.setFollowingOwner(true);
                    golem.applyBuild(golem.properties());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    golem.setFollowingOwner(false);
                    golem.applyBuild(golem.properties());
                })
                .thenWaitUntil(() -> scene.saidAll("begun", "end"))
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), task))
                .thenWaitUntil(() -> h.assertTrue(task.isCompleted(), "the task is not done"))
                .thenSucceed();
    }

    private static final String LOOP = "say('up') while true do golem.turnLeft() end";

    private static FakePlayer person(GameTestHelper h, UUID id, BlockPos at) {
        FakePlayer player = new FakePlayer(h.getLevel(), new GameProfile(id, "golemancer"));
        player.setPos(h.absoluteVec(Vec3.atBottomCenterOf(at)));
        return player;
    }

    /** Crouches, touches the golem, and takes the item that it turns into. */
    private static ItemStack pickUp(GameTestHelper h, FakePlayer player, Mob golem) {
        // Golems look for their owner in the world that they are in.
        h.getLevel().addNewPlayer(player);
        player.setShiftKeyDown(true);
        player.interactOn(golem, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        h.assertTrue(golem.isRemoved(), "the golem is still there");
        ItemEntity item = h.getLevel().getEntitiesOfClass(ItemEntity.class, golem.getBoundingBox().inflate(0.5),
                i -> i.getItem().is(GOLEM.get())).getFirst();
        ItemStack stack = item.getItem();
        item.discard();
        return stack;
    }

    private static final Supplier<Item> GOLEM =
            () -> BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumaturge:golem"));

    /** Null if no golem came of it. */
    private static Mob putDown(GameTestHelper h, FakePlayer player, ItemStack stack, BlockPos at) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos below = h.absolutePos(at.below());
        player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false));
        return h.getLevel().getEntitiesOfClass(Mob.class, new AABB(h.absolutePos(at)), m -> m instanceof IGolemAPI)
                .stream().findFirst().orElse(null);
    }

    private static int number(Mob golem) {
        return LunarHead.memory(golem).number();
    }

    /** In the middle of a program, and by way of a chest that is saved and loaded. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void keepsItsMindWhenCarried(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "os.setComputerLabel('Mona') " + LOOP).wake();
        ItemStack[] stack = {null};
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("up");
                    h.assertTrue(scene.commands(), "the program does not have the golem");
                    equal(h, "Mona", LunarHead.memory(scene.golem).label().orElse(""));
                })
                .thenExecute(() -> {
                    stack[0] = pickUp(h, scene.owner(), scene.golem);
                    equal(h, 0L, Minds.running(scene.server, scene.id));
                    BlockPos at = START.east(3);
                    h.setBlock(at, Blocks.CHEST);
                    ((Container) h.getBlockEntity(at)).setItem(0, stack[0]);
                    CompoundTag saved = h.getBlockEntity(at).saveWithFullMetadata(h.getLevel().registryAccess());
                    ((Container) h.getBlockEntity(at)).clearContent();
                    h.getBlockEntity(at).loadWithComponents(saved, h.getLevel().registryAccess());
                    stack[0] = ((Container) h.getBlockEntity(at)).getItem(0);
                })
                .thenExecuteAfter(5, () -> {
                    scene.golem = putDown(h, scene.owner(), stack[0], START);
                    h.assertTrue(stack[0].isEmpty(), "the item is still there");
                })
                .thenWaitUntil(() -> {
                    scene.saidAll("up", "up");
                    equal(h, scene.id, number(scene.golem));
                    equal(h, "Mona", LunarHead.memory(scene.golem).label().orElse(""));
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    h.assertTrue(scene.commands(), "the program does not have the golem again");
                })
                .thenSucceed();
    }

    /** As in creative mode, also while the first is in a chunk that is not loaded. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void aCopyGetsAMindOfItsOwn(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, LOOP).wake();
        Mob[] copies = new Mob[2];
        ItemStack[] stack = {null};
        h.startSequence()
                .thenWaitUntil(() -> scene.saidAll("up"))
                .thenExecute(() -> {
                    stack[0] = pickUp(h, scene.owner(), scene.golem);
                    scene.golem = putDown(h, scene.owner(), stack[0].copy(), START);
                    copies[0] = putDown(h, scene.owner(), stack[0].copy(), START.south(2));
                })
                .thenWaitUntil(() -> {
                    scene.saidAll("up", "up");
                    h.assertTrue(number(copies[0]) != scene.id && number(copies[0]) >= 0, "two golems have one number");
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    equal(h, 1L, Minds.running(scene.server, number(copies[0])));
                })
                .thenExecute(() -> {
                    scene.golem.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    copies[1] = putDown(h, scene.owner(), stack[0].copy(), START.south(4));
                })
                .thenWaitUntil(() -> h.assertTrue(number(copies[1]) >= 0 && number(copies[1]) != scene.id
                        && number(copies[1]) != number(copies[0]), "a copy took the number of a golem that is not loaded"))
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void twoPlayersPickUpAndPutDownInOneTick(GameTestHelper h) {
        Scene one = new Scene(h, Build.WORKER, LOOP).wake();
        UUID other = UUID.randomUUID();
        Mob two = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(START.south())), Build.WORKER, other);
        int second = Minds.teach(two, LOOP);
        h.getLevel().addFreshEntity(two);
        h.startSequence()
                .thenWaitUntil(() -> {
                    one.saidAll("up");
                    equal(h, "up\n", Minds.said(one.server, second));
                })
                .thenExecute(() -> {
                    FakePlayer b = person(h, other, START.west());
                    ItemStack first = pickUp(h, one.owner(), one.golem);
                    ItemStack last = pickUp(h, b, two);
                    equal(h, one.id, first.get(LunarHead.CARRIED.get()).number());
                    equal(h, second, last.get(LunarHead.CARRIED.get()).number());
                    equal(h, second, number(putDown(h, b, last, START)));
                    equal(h, one.id, number(putDown(h, one.owner(), first, START.south(2))));
                })
                .thenSucceed();
    }

    /** Nor may another golem that comes at the same moment get the mind. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void aForbiddenPlacementKeepsTheMindInTheItem(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, LOOP).wake();
        AABB here = h.getBounds();
        Consumer<PlayerInteractEvent.RightClickBlock> no = e -> {
            if (here.contains(Vec3.atCenterOf(e.getPos()))) {
                e.setCanceled(true);
            }
        };
        h.startSequence()
                .thenWaitUntil(() -> scene.saidAll("up"))
                .thenExecute(() -> {
                    ItemStack stack = pickUp(h, scene.owner(), scene.golem);
                    NeoForge.EVENT_BUS.addListener(no);
                    try {
                        h.assertTrue(putDown(h, scene.owner(), stack, START) == null, "the golem was put down");
                    } finally {
                        NeoForge.EVENT_BUS.unregister(no);
                    }
                    equal(h, scene.id, stack.get(LunarHead.CARRIED.get()).number());
                    Mob stranger = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(START)), Build.WORKER, OWNER);
                    h.getLevel().addFreshEntity(stranger);
                    equal(h, -1, number(stranger));
                    stranger.discard();
                    equal(h, scene.id, number(putDown(h, scene.owner(), stack, START)));
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void leavesItsMindWhenItDies(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "os.setComputerLabel('Mona') " + LOOP).wake();
        Item mind = BuiltInRegistries.ITEM.get(ResourceLocation.parse("thaumation:lunar_mind"));
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("up");
                    equal(h, "Mona", LunarHead.memory(scene.golem).label().orElse(""));
                })
                .thenExecute(() -> scene.golem.kill())
                .thenWaitUntil(() -> {
                    equal(h, 0L, Minds.running(scene.server, scene.id));
                    equal(h, 1, scene.onGround(mind));
                    ItemStack stack = h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem)
                            .filter(s -> s.is(mind)).findFirst().orElseThrow();
                    equal(h, "Mona", stack.getHoverName().getString());
                    h.assertTrue(stack.getComponents().stream().anyMatch(c -> c.toString().contains("computer_id")
                            && c.toString().contains(Integer.toString(scene.id))), "another number: " + stack.getComponents());
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void staysShutDownUntilTouched(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "say('up') os.setComputerLabel('Mona') os.shutdown()").wake();
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("up");
                    equal(h, true, LunarHead.memory(scene.golem).asleep());
                })
                .thenExecute(scene::reload)
                .thenIdle(200)
                .thenExecute(() -> {
                    scene.saidAll("up");
                    equal(h, "Mona", LunarHead.memory(scene.golem).label().orElse(""));
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    scene.owner().interactOn(scene.golem, InteractionHand.MAIN_HAND);
                })
                .thenWaitUntil(() -> scene.saidAll("up", "up"))
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void startsAgainInAnotherDimension(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, LOOP).wake();
        ServerLevel nether = scene.server.getLevel(Level.NETHER);
        Vec3 there = new Vec3(8.5, 100, 8.5);
        nether.setChunkForced(0, 0, true);
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("up");
                    h.assertTrue(scene.commands(), "the program does not have the golem");
                    h.assertTrue(nether.isPositionEntityTicking(BlockPos.containing(there)), "the other side is not loaded");
                })
                .thenExecute(() -> {
                    for (BlockPos pos : BlockPos.betweenClosed(7, 99, 7, 9, 102, 9)) {
                        nether.setBlockAndUpdate(pos, (pos.getY() == 99 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
                    }
                    Mob old = scene.golem;
                    scene.golem = (Mob) old.changeDimension(new DimensionTransition(nether, there, Vec3.ZERO, 0, 0,
                            DimensionTransition.DO_NOTHING));
                    scene.golem.restrictTo(BlockPos.containing(there), 16);
                    h.assertTrue(Lunar.of(old) == null, "the old golem still has a mind");
                })
                .thenWaitUntil(() -> {
                    scene.saidAll("up", "up");
                    equal(h, scene.id, number(scene.golem));
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    h.assertTrue(scene.commands(), "the program does not have the golem again");
                })
                .thenExecute(() -> {
                    scene.golem.discard();
                    nether.setChunkForced(0, 0, false);
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void staysWhereToldWhenTheProgramEnds(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "for i = 1, 4 do golem.forward() end say(golem.stay()) say('end')").wake();
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("true", "end");
                    h.assertTrue(!scene.commands(), "the program still has the golem");
                })
                .thenIdle(300)
                .thenExecute(() -> {
                    equal(h, h.absolutePos(START.south(4)), scene.golem.getRestrictCenter());
                    equal(h, h.absolutePos(START.south(4)), scene.golem.blockPosition());
                })
                .thenSucceed();
    }

    /** Alone, as others would sip from the same aura. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = "lunar_vis", timeoutTicks = PATIENCE)
    public static void sipsVisAndWaitsWhenThereIsLittle(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                for i = 1, 20 do assert(golem.digDown()) assert(golem.placeDown()) end
                for i = 1, 20 do golem.turnLeft() golem.detect() end
                golem.up() say('paid') while not fs.exists('go') do sleep(0.05) end say(golem.forward()) say('end')
                """);
        BlockPos pos = h.absolutePos(START);
        float[] vis = {0};
        int[] sips = {0};
        boolean[] weak = {false};
        int base = AuraHelper.getAuraBase(h.getLevel(), pos);
        // One by one, as more vis flows in from around than the golem sips.
        h.onEachTick(() -> {
            float now = AuraHelper.getVis(h.getLevel(), pos);
            sips[0] += Math.abs(vis[0] - now - 0.05F) < 0.005F ? 1 : 0;
            if (weak[0]) {
                AuraHelper.drainVis(h.getLevel(), pos, now - base / 8F, false);
            }
            vis[0] = AuraHelper.getVis(h.getLevel(), pos);
        });
        h.startSequence()
                .thenExecute(() -> {
                    h.assertTrue(base > 20, "no aura here");
                    AuraHelper.drainVis(h.getLevel(), pos, Float.MAX_VALUE, false);
                    AuraHelper.addVis(h.getLevel(), pos, base);
                    scene.wake();
                })
                .thenWaitUntil(() -> scene.saidAll("paid"))
                .thenExecute(() -> {
                    h.assertTrue(sips[0] <= 40 && sips[0] > 30, "40 deeds cost " + sips[0] + " sips");
                    weak[0] = true;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    sips[0] = 0;
                    Minds.write(scene.server, scene.id, "go", "");
                })
                .thenExecuteFor(100, () -> {
                    scene.saidAll("paid");
                    scene.stands(START);
                    equal(h, 0, sips[0]);
                })
                .thenExecute(() -> {
                    weak[0] = false;
                    AuraHelper.addVis(h.getLevel(), pos, base);
                })
                .thenWaitUntil(() -> scene.saidAll("paid", "true", "end"))
                .thenSucceed();
    }
}
