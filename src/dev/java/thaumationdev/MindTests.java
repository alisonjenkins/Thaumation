package thaumationdev;

import static thaumationdev.StorageTests.equal;
import static thaumationdev.TurtleTests.block;
import static thaumationdev.TurtleTests.during;
import static thaumationdev.TurtleTests.dust;
import static thaumationdev.TurtleTests.item;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.mojang.authlib.GameProfile;
import dan200.computercraft.api.ComputerCraftAPI;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarMemory;
import thaumation.lunar.DeskMind;
import thaumationdev.Minds.Build;

/** Lunar Minds on desks, and golems that are given one. */
@PrefixGameTestTemplate(false)
public final class MindTests {
    private static final String BATCH = "lunar_minds";
    private static final int PATIENCE = 20_000;
    private static final BlockPos AT = new BlockPos(5, 2, 5);
    private static final ResourceLocation RESEARCH = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "lunar_mind");
    private static final String GREET = "say(os.getComputerID(), os.getComputerLabel(), term.isColour()) while true do sleep(1) end";

    private MindTests() {
    }

    private static final class Scene {
        final GameTestHelper h;
        final MinecraftServer server;
        final FakePlayer player;
        final int id;

        Scene(GameTestHelper h, String program) {
            this.h = h;
            server = h.getLevel().getServer();
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 11, 1, 11)) {
                h.setBlock(pos, Blocks.STONE);
            }
            id = ComputerCraftAPI.createUniqueNumberedSaveDir(server, "computer");
            Minds.write(server, id, "startup.lua", Minds.SAY + program);
            player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "duster"));
            player.setPos(h.absoluteVec(Vec3.atBottomCenterOf(AT.north(2))));
            PlayerResearchAccess.of(player).learn(RESEARCH);
            h.assertTrue(ResearchManager.complete(player, RESEARCH), "could not finish " + RESEARCH);
        }

        Scene computer(String kind, boolean on) {
            put(AT, block(kind), on);
            return this;
        }

        /** As a computer that was saved with this number. */
        void put(BlockPos at, Block block, boolean on) {
            h.setBlock(at, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
            CompoundTag tag = new CompoundTag();
            tag.putInt("ComputerId", id);
            tag.putString("Label", "Mona");
            tag.putBoolean("On", on);
            h.getBlockEntity(at).loadWithComponents(tag, h.getLevel().registryAccess());
        }

        int number(BlockPos at) {
            CompoundTag saved = h.getBlockEntity(at).saveWithoutMetadata(h.getLevel().registryAccess());
            return saved.contains("ComputerId") ? saved.getInt("ComputerId") : -1;
        }

        String said() {
            return Minds.said(server, id);
        }

        String greetings(int times) {
            return (id + " Mona true\n").repeat(times);
        }

        /** What lies on the ground, and is swept up. */
        ItemStack drop() {
            List<ItemEntity> all = h.getEntities(EntityType.ITEM);
            equal(h, 1, all.size());
            all.getFirst().discard();
            return all.getFirst().getItem();
        }

        ItemStack dig(BlockPos at) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            h.assertTrue(player.gameMode.destroyBlock(h.absolutePos(at)), "could not break the block at " + at);
            return drop();
        }

        void set(ItemStack stack, BlockPos at) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos under = h.absolutePos(at.below());
            player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(under).add(0, 0.5, 0), Direction.UP, under, false));
            h.assertBlockPresent(DeskMind.BLOCK.get(), at);
        }

        /** A mind in the hand, as it comes from a desk. */
        ItemStack mind() {
            put(AT, DeskMind.BLOCK.get(), false);
            ItemStack mind = dig(AT);
            h.assertBlockPresent(Blocks.AIR, AT);
            return mind;
        }

        Mob golem(BlockPos at, Build build, UUID owner) {
            Mob golem = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(at)), build, owner);
            h.getLevel().addFreshEntity(golem);
            return golem;
        }

        void touch(FakePlayer who, Mob golem, ItemStack with) {
            who.setItemInHand(InteractionHand.MAIN_HAND, with);
            who.interactOn(golem, InteractionHand.MAIN_HAND);
        }

        Map<String, Integer> ground() {
            Map<String, Integer> all = new TreeMap<>();
            for (ItemEntity entity : h.getEntities(EntityType.ITEM)) {
                all.merge(entity.getItem().getItem().toString(), entity.getItem().getCount(), Integer::sum);
                entity.discard();
            }
            return all;
        }
    }

    private static int number(Mob golem) {
        return LunarHead.memory(golem).number();
    }

    /** Everything that is saved of a golem's build, colour, rank and accessories, but for its head. */
    private static String restOf(Mob golem) {
        CompoundTag saved = golem.saveWithoutId(new CompoundTag());
        CompoundTag props = saved.getCompound("props").copy();
        props.remove("head");
        return props + " " + saved.get("color") + " " + saved.get("rankXP") + " " + saved.get("accessories") + " " + saved.get("gflags");
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void aComputerWakesWithAllItHad(GameTestHelper h) {
        Scene scene = new Scene(h, GREET).computer("computer_normal", true);
        h.startSequence()
                .thenWaitUntil(() -> equal(h, scene.id + " Mona false\n", scene.said()))
                .thenExecute(() -> {
                    equal(h, 1, dust(h, scene.player, AT));
                    h.assertBlockPresent(DeskMind.BLOCK.get(), AT);
                    equal(h, Direction.WEST, h.getBlockState(AT).getValue(BlockStateProperties.HORIZONTAL_FACING));
                    equal(h, scene.id, scene.number(AT));
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    equal(h, Map.of(), scene.ground());
                })
                .thenWaitUntil(() -> equal(h, scene.id + " Mona false\n" + scene.greetings(1), scene.said()))
                .thenExecute(() -> {
                    equal(h, 2, dust(h, scene.player, AT));
                    ItemStack mind = scene.dig(AT);
                    equal(h, "Mona", mind.getHoverName().getString());
                    equal(h, 0L, Minds.running(scene.server, scene.id));
                    scene.set(mind, AT.south());
                    h.assertTrue(mind.isEmpty(), "the item is still there");
                    equal(h, scene.id, scene.number(AT.south()));
                    scene.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    scene.player.gameMode.useItemOn(scene.player, h.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                            new BlockHitResult(h.absoluteVec(Vec3.atCenterOf(AT.south())), Direction.UP, h.absolutePos(AT.south()), false));
                })
                .thenWaitUntil(() -> {
                    equal(h, scene.id + " Mona false\n" + scene.greetings(2), scene.said());
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void aComputerNobodyUsedGetsANumber(GameTestHelper h) {
        Scene scene = new Scene(h, "");
        h.setBlock(AT, block("computer_advanced"));
        equal(h, 1, dust(h, scene.player, AT));
        h.succeedWhen(() -> h.assertTrue(scene.number(AT) >= 0 && scene.number(AT) != scene.id, "number " + scene.number(AT)));
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void usesNoDustWhenItMayNot(GameTestHelper h) {
        Scene scene = new Scene(h, "").computer("computer_command", false);
        equal(h, 2, dust(h, scene.player, AT));
        h.assertBlockPresent(block("computer_command"), AT);

        scene.computer("computer_advanced", false);
        Runnable nothing = () -> {
            equal(h, 2, scene.player.getMainHandItem().getCount());
            h.assertBlockPresent(block("computer_advanced"), AT);
            equal(h, scene.id, scene.number(AT));
            equal(h, Map.of(), scene.ground());
        };
        during((BlockEvent.BreakEvent e) -> e.setCanceled(e.isCanceled() || e.getPos().equals(h.absolutePos(AT))),
                BlockEvent.BreakEvent.class, () -> dust(h, scene.player, AT));
        nothing.run();

        PlayerResearchAccess.of(scene.player).forget(RESEARCH);
        dust(h, scene.player, AT);
        nothing.run();
        ResearchManager.complete(scene.player, RESEARCH);

        CompoundTag saved = h.getBlockEntity(AT).saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putString("Lock", "secret");
        h.getBlockEntity(AT).loadWithComponents(saved, h.getLevel().registryAccess());
        dust(h, scene.player, AT);
        nothing.run();
        h.succeed();
    }

    /** As the computers beside it, and the redstone. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void speaksToItsNeighbours(GameTestHelper h) {
        Scene scene = new Scene(h, "redstone.setOutput('top', true) sleep(1) "
                + "for _, side in ipairs(peripheral.getNames()) do say(peripheral.getType(side)) end say(redstone.getInput('back')) say('end')");
        int other = ComputerCraftAPI.createUniqueNumberedSaveDir(scene.server, "computer");
        Minds.write(scene.server, other, "startup.lua", Minds.SAY + "sleep(1) say(peripheral.find('computer').getID())");
        h.setBlock(AT.north(), Blocks.CHEST);
        h.setBlock(AT.east(), Blocks.REDSTONE_BLOCK);
        h.setBlock(AT.above(), Blocks.REDSTONE_LAMP);
        scene.put(AT, DeskMind.BLOCK.get(), true);
        h.setBlock(AT.south(), block("computer_advanced"));
        CompoundTag tag = new CompoundTag();
        tag.putInt("ComputerId", other);
        tag.putBoolean("On", true);
        h.getBlockEntity(AT.south()).loadWithComponents(tag, h.getLevel().registryAccess());
        h.succeedWhen(() -> {
            String said = scene.said();
            h.assertTrue(said.contains("minecraft:chest") && said.contains("computer\n") && said.endsWith("true\nend\n"), "heard " + said);
            equal(h, scene.id + "\n", Minds.said(scene.server, other));
            h.assertBlockProperty(AT.above(), BlockStateProperties.LIT, true);
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void oneNumberIsInOnePlace(GameTestHelper h) {
        Scene scene = new Scene(h, GREET);
        ItemStack mind = scene.mind();
        Mob first = scene.golem(AT, Build.ORDINARY, scene.player.getUUID());
        Mob second = scene.golem(AT.south(2), Build.ORDINARY, scene.player.getUUID());
        scene.touch(scene.player, first, mind.copy());
        h.startSequence()
                .thenWaitUntil(() -> equal(h, scene.greetings(1), scene.said()))
                .thenExecute(() -> {
                    scene.touch(scene.player, second, mind.copy());
                    scene.set(mind.copy(), AT.east(2));
                    scene.set(mind.copy(), AT.east(3));
                    h.getBlockEntity(AT.east(2)).setChanged();
                })
                .thenWaitUntil(() -> {
                    List<Integer> numbers = List.of(number(first), number(second), scene.number(AT.east(2)), scene.number(AT.east(3)));
                    equal(h, scene.id, numbers.getFirst());
                    equal(h, 4L, numbers.stream().filter(n -> n >= 0).distinct().count());
                    for (int number : numbers) {
                        equal(h, 1L, Minds.running(scene.server, number));
                    }
                    equal(h, scene.greetings(1), scene.said());
                })
                .thenSucceed();
    }

    /** The body lies there for another second, which is enough for a quick hand. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void theMindOfADeadGolemCanBeUsedAtOnce(GameTestHelper h) {
        Scene scene = new Scene(h, "say(os.getComputerID()) while true do sleep(1) end");
        Mob golem = scene.golem(AT, Build.ARMLESS, scene.player.getUUID());
        golem.setData(LunarHead.MEMORY.get(), LunarMemory.of(scene.id));
        h.startSequence()
                .thenWaitUntil(() -> equal(h, scene.id + "\n", scene.said()))
                .thenExecute(() -> {
                    golem.kill();
                    ItemStack mind = h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem)
                            .filter(s -> s.is(DeskMind.BLOCK.get().asItem())).findFirst().orElseThrow();
                    scene.ground();
                    h.assertTrue(!golem.isRemoved(), "the body is gone already");
                    scene.set(mind, AT.east(2));
                    scene.player.gameMode.useItemOn(scene.player, h.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                            new BlockHitResult(h.absoluteVec(Vec3.atCenterOf(AT.east(2))), Direction.UP, h.absolutePos(AT.east(2)), false));
                })
                .thenWaitUntil(() -> {
                    equal(h, (scene.id + "\n").repeat(2), scene.said());
                    h.assertTrue(golem.isRemoved(), "the body still lies there");
                })
                .thenExecuteAfter(5, () -> {
                    equal(h, scene.id, scene.number(AT.east(2)));
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                })
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void onlyTheHeadOfAGolemChanges(GameTestHelper h) {
        record Case(String material, String head, String arms, String legs, String addon, Map<String, Integer> parts) {
        }
        String clockwork = "thaumaturge:mind_clockwork";
        String biothaumic = "thaumaturge:mind_biothaumic";
        Scene scene = new Scene(h, GREET);
        for (Case c : List.of(
                new Case("thaumium", "basic", "breakers", "climber", "hauler", Map.of(clockwork, 1)),
                new Case("wood", "smart", "fine", "roller", "none", Map.of(biothaumic, 1)),
                new Case("void", "smart_armored", "claws", "flyer", "fighter",
                        Map.of(biothaumic, 1, "thaumaturge:plate_brass", 1, "thaumaturge:plate_void", 1, "minecraft:white_wool", 1)),
                new Case("clay", "scout", "darts", "walker", "armored", Map.of(clockwork, 1, "thaumaturge:module_vision", 1)))) {
            Mob golem = Minds.make(h.getLevel(), h.absoluteVec(Vec3.atBottomCenterOf(AT)),
                    new Build("thaumaturge:" + c.head, c.arms, c.legs, c.addon), scene.player.getUUID());
            CompoundTag saved = golem.saveWithoutId(new CompoundTag());
            saved.getCompound("props").putString("material", "thaumaturge:" + c.material);
            saved.getCompound("props").putInt("rank", 3);
            saved.putInt("rankXP", 41);
            saved.putByte("color", (byte) 5);
            golem.load(saved);
            h.getLevel().addFreshEntity(golem);
            ((IGolemAPI) golem).hands().hold(new ItemStack(Blocks.DIRT, 7));
            String before = restOf(golem);

            ItemStack mind = scene.mind();
            FakePlayer stranger = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "stranger"));
            stranger.setPos(scene.player.position());
            scene.touch(stranger, golem, mind);
            equal(h, 1, mind.getCount());
            h.assertTrue(!LunarHead.isWornBy((IGolemAPI) golem), "a stranger changed a golem");

            scene.touch(scene.player, golem, mind);
            h.assertTrue(mind.isEmpty() && LunarHead.isWornBy((IGolemAPI) golem), "the golem did not take the mind");
            equal(h, before, restOf(golem));
            equal(h, scene.id, number(golem));
            equal(h, "Mona", LunarHead.memory(golem).label().orElse(""));
            equal(h, c.parts, scene.ground());
            equal(h, 7, ((IGolemAPI) golem).hands().contents().stream().mapToInt(ItemStack::getCount).sum());

            ItemStack another = new ItemStack(DeskMind.BLOCK);
            scene.touch(scene.player, golem, another);
            equal(h, 1, another.getCount());
            equal(h, scene.id, number(golem));
            equal(h, Map.of(), scene.ground());
            golem.discard();
        }
        h.succeed();
    }

    /** Also one that nobody has used yet, and in creative mode. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void aGivenMindThinks(GameTestHelper h) {
        Scene scene = new Scene(h, "say(golem.up(), golem.up(), golem.down(), golem.forward())");
        Mob flyer = scene.golem(AT, new Build("thaumaturge:smart", "breakers", "flyer", "hauler"), scene.player.getUUID());
        Mob other = scene.golem(AT.south(3), Build.ORDINARY, scene.player.getUUID());
        scene.touch(scene.player, flyer, scene.mind());
        scene.player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        ItemStack fresh = new ItemStack(DeskMind.BLOCK);
        scene.touch(scene.player, other, fresh);
        h.assertTrue(fresh.isEmpty(), "a creative player keeps the mind");
        h.succeedWhen(() -> {
            equal(h, "true true true true\n", scene.said());
            equal(h, 1L, Minds.running(scene.server, scene.id));
            h.assertTrue(number(other) >= 0 && number(other) != scene.id, "number " + number(other));
        });
    }
}
