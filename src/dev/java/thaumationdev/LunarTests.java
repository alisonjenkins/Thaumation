package thaumationdev;

import static thaumationdev.StorageTests.equal;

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.golem.LunarHead;
import thaumation.lunar.Lunar;
import thaumation.lunar.LunarMind;
import thaumationdev.Minds.Build;

/** Golems that do as a Lua program tells them, and as seals tell them when it does not. */
@PrefixGameTestTemplate(false)
public final class LunarTests {
    private static final String LUNAR = "lunar";
    /** The test server ticks as fast as it can, while computers start and run at their own pace. */
    private static final int PATIENCE = 20_000;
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

        LunarMind mind() {
            return Lunar.of(golem);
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
            int id = lunar.golem.getData(LunarHead.COMPUTER.get());
            h.assertTrue(id >= 0, "no number");
            equal(h, 1L, Minds.running(lunar.server, id));
            equal(h, -1, plain.getData(LunarHead.COMPUTER.get()));
            h.assertTrue(Lunar.of(plain) == null, "an ordinary golem has a mind");
            h.succeed();
        });
    }

    /** As the game does it: the golem is written down, goes, and a new one is made from what was written. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void oneComputerAfterReload(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "say('up') while true do golem.turnLeft() end").wake();
        h.startSequence()
                .thenWaitUntil(() -> {
                    scene.saidAll("up");
                    h.assertTrue(scene.commands(), "the program does not have the golem");
                })
                .thenExecute(() -> {
                    CompoundTag saved = scene.golem.saveWithoutId(new CompoundTag());
                    scene.golem.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    h.assertTrue(scene.mind() == null, "the old golem still has a mind");
                    Mob back = (Mob) scene.golem.getType().create(h.getLevel());
                    back.load(saved);
                    scene.golem = back;
                    scene.wake();
                })
                .thenWaitUntil(() -> {
                    scene.saidAll("up", "up");
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    equal(h, scene.id, scene.golem.getData(LunarHead.COMPUTER.get()));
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

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void sealsWaitForTheProgram(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "golem.turnLeft() sleep(5) say('end')").wake();
        Task task = Task.atBlock(null, h.absolutePos(START.south(5)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(scene.commands(), "the program does not have the golem"))
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), task))
                .thenExecuteFor(70, () -> {
                    h.assertTrue(scene.commands(), "the program lost the golem in its sleep");
                    h.assertFalse(task.isClaimed() || task.isCompleted(), "took a task while a program had it");
                })
                .thenWaitUntil(() -> scene.saidAll("end"))
                .thenWaitUntil(() -> h.assertTrue(task.isCompleted(), "the task is not done"))
                .thenExecute(() -> h.assertFalse(scene.commands(), "a program still has the golem"))
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void letsGoOfATaskWhenAProgramStarts(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "sleep(3) golem.turnLeft() sleep(3) say('end')").wake();
        Task task = Task.atBlock(null, h.absolutePos(new BlockPos(20, 2, 5)));
        for (BlockPos pos : BlockPos.betweenClosed(12, 1, 0, 22, 1, 11)) {
            h.setBlock(pos, Blocks.SOUL_SAND);
        }
        h.startSequence()
                .thenIdle(30)
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), task))
                .thenWaitUntil(() -> h.assertTrue(task.isClaimed(), "the task is not taken"))
                .thenWaitUntil(() -> h.assertTrue(scene.commands(), "the program does not have the golem"))
                .thenIdle(3)
                .thenExecute(() -> h.assertFalse(task.isClaimed() || task.isCompleted(), "the task is stuck with the golem"))
                .thenWaitUntil(() -> scene.saidAll("end"))
                .thenWaitUntil(() -> h.assertTrue(task.isCompleted(), "the task is not done"))
                .thenSucceed();
    }

    /** The same with a real seal, which finds work for golems by itself. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void collectsForASealOnceTheProgramEnds(GameTestHelper h) {
        Scene scene = new Scene(h, Build.ARMLESS, "golem.turnLeft() sleep(6) say('end')").wake();
        BlockPos sealed = START.south(4).below();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(scene.commands(), "the program does not have the golem"))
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
                .thenWaitUntil(() -> scene.saidAll("end"))
                .thenWaitUntil(() -> {
                    equal(h, 0, scene.onGround(Items.WHEAT));
                    equal(h, 1, scene.all(Items.WHEAT));
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void answersThoughAFetterHoldsIt(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, """
                golem.turnLeft() sleep(2) say(golem.forward()) sleep(2) say(golem.forward()) say("end") sleep(1000)
                """);
        h.setBlock(START.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("thaumaturge:golem_fetter")));
        scene.wake();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(scene.commands(), "the program does not have the golem"))
                .thenIdle(10)
                .thenExecute(() -> h.setBlock(START.below(2), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> scene.saidAll("false Something holds the golem fast"))
                .thenExecute(() -> {
                    scene.stands(START);
                    h.setBlock(START.below(2), Blocks.STONE);
                })
                .thenWaitUntil(() -> {
                    scene.saidAll("false Something holds the golem fast", "true", "end");
                    scene.stands(START.east());
                })
                .thenSucceed();
    }

    /** The bell makes a golem follow its owner, for which Thaumaturge throws all its goals away and begins anew. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = LUNAR, timeoutTicks = PATIENCE)
    public static void outlastsTheBell(GameTestHelper h) {
        Scene scene = new Scene(h, Build.WORKER, "for i = 1, 20 do golem.turnLeft() end say('end')").wake();
        EntityThaumaturgeGolem golem = (EntityThaumaturgeGolem) scene.golem;
        Task task = Task.atBlock(null, h.absolutePos(START.south(5)));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(scene.commands(), "the program does not have the golem"))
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
                .thenWaitUntil(() -> scene.saidAll("end"))
                .thenExecute(() -> GolemHelper.addGolemTask(h.getLevel(), task))
                .thenWaitUntil(() -> h.assertTrue(task.isCompleted(), "the task is not done"))
                .thenSucceed();
    }
}
