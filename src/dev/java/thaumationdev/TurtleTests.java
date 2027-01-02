package thaumationdev;

import static thaumationdev.StorageTests.equal;

import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.research.scan.ScannedBlock;
import com.leclowndu93150.thaumaturge.api.research.scan.ScannedStack;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.content.golem.GolemProperties;
import com.leclowndu93150.thaumaturge.content.item.CelestialBody;
import com.leclowndu93150.thaumaturge.content.item.CelestialNotesItem;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNoteData;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dan200.computercraft.api.ComputerCraftAPI;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.storage.ItemKey;

/** Salis Mundus on turtles. */
@PrefixGameTestTemplate(false)
public final class TurtleTests {
    private static final String BATCH = "lunar_turtles";
    private static final int PATIENCE = 20_000;
    private static final BlockPos AT = new BlockPos(5, 2, 5);
    private static final ResourceLocation RESEARCH = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "golems_that_read");

    private TurtleTests() {
    }

    private static final class Scene {
        final GameTestHelper h;
        final MinecraftServer server;
        final FakePlayer player;
        final int id;

        Scene(GameTestHelper h, String turtle, String upgrades, String program) {
            this.h = h;
            server = h.getLevel().getServer();
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 11, 1, 11)) {
                h.setBlock(pos, Blocks.STONE);
            }
            id = ComputerCraftAPI.createUniqueNumberedSaveDir(server, "computer");
            Minds.write(server, id, "startup.lua", Minds.SAY + program);
            BlockState state = block(turtle).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
            h.setBlock(AT, state);
            try {
                CompoundTag tag = TagParser.parseTag("{ComputerId:" + id + ",Label:\"Mona\",On:1b,Fuel:500" + upgrades + "}");
                h.getBlockEntity(AT).loadWithComponents(tag, h.getLevel().registryAccess());
            } catch (CommandSyntaxException e) {
                throw new IllegalArgumentException(upgrades, e);
            }
            player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "duster"));
            player.setPos(h.absoluteVec(Vec3.atBottomCenterOf(AT.north(2))));
            finish();
        }

        void finish() {
            PlayerResearchAccess.of(player).learn(RESEARCH);
            h.assertTrue(ResearchManager.complete(player, RESEARCH), "could not finish " + RESEARCH);
        }

        Scene fill() {
            for (int i = 0; i < 16; i++) {
                put(i, new ItemStack(BuiltInRegistries.ITEM.byId(40 + i), i == 3 ? 1 : 64));
            }
            return this;
        }

        void put(int slot, ItemStack stack) {
            ((Container) h.getBlockEntity(AT)).setItem(slot, stack);
        }

        int dust() {
            return TurtleTests.dust(h, player, AT);
        }

        Mob golem() {
            return h.getLevel().getEntitiesOfClass(Mob.class, new AABB(h.absolutePos(AT)), m -> m instanceof IGolemAPI)
                    .stream().findFirst().orElse(null);
        }

        void nothingHappened(Map<String, Integer> before) {
            equal(h, 2, player.getMainHandItem().getCount());
            h.assertTrue(golem() == null, "a golem stands there");
            equal(h, before, things());
            h.assertTrue(h.getBlockEntity(AT) != null, "the turtle is gone");
        }

        /** What the turtle, the golem and the ground hold. */
        Map<String, Integer> things() {
            Map<String, Integer> all = new TreeMap<>();
            if (h.getLevel().getBlockEntity(h.absolutePos(AT)) instanceof Container turtle) {
                for (int i = 0; i < turtle.getContainerSize(); i++) {
                    count(all, turtle.getItem(i));
                }
            }
            if (golem() != null) {
                hands().forEach(s -> count(all, s));
            }
            h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).forEach(s -> count(all, s));
            return all;
        }

        List<ItemStack> hands() {
            return ((IGolemAPI) golem()).hands().contents();
        }

        private static void count(Map<String, Integer> all, ItemStack stack) {
            if (!stack.isEmpty()) {
                all.merge(stack.getItem().toString(), stack.getCount(), Integer::sum);
            }
        }
    }

    /** Crouches and uses dust on a block, and tells how much dust is left of two. */
    static int dust(GameTestHelper h, FakePlayer player, BlockPos at) {
        ItemStack dust = new ItemStack(item("thaumaturge:salis_mundus"), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, dust);
        player.setShiftKeyDown(true);
        player.setPose(Pose.CROUCHING);
        BlockPos pos = h.absolutePos(at);
        player.gameMode.useItemOn(player, h.getLevel(), dust, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        player.setShiftKeyDown(false);
        player.setPose(Pose.STANDING);
        return player.getMainHandItem().getCount();
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    static Block block(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("computercraft:" + name));
    }

    private static String upgrade(String side, String id) {
        return "," + side + "Upgrade:{id:\"" + id + "\"}";
    }

    private static String parts(Mob golem) {
        var build = ((IGolemAPI) golem).properties();
        CompoundTag props = golem.saveWithoutId(new CompoundTag()).getCompound("props");
        return String.join(" ", props.getString("material"), props.getString("head"), props.getString("arms"),
                props.getString("legs"), props.getString("addon")).replace("thaumaturge:", "");
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void aFullTurtleStandsUpAndNothingIsLost(GameTestHelper h) {
        Scene scene = new Scene(h, "turtle_advanced",
                upgrade("Left", "minecraft:diamond_pickaxe") + upgrade("Right", "computercraft:wireless_modem_advanced"),
                "say(turtle ~= nil, golem ~= nil, os.getComputerLabel()) while true do sleep(1) end").fill();
        Map<String, Integer> before = scene.things();
        before.put("computercraft:wireless_modem_advanced", 1);
        h.startSequence()
                .thenWaitUntil(() -> equal(h, "true false Mona\n", Minds.said(scene.server, scene.id)))
                .thenExecute(() -> {
                    equal(h, 16, before.size() - 1);
                    equal(h, 1, scene.dust());
                    equal(h, 0L, Minds.running(scene.server, scene.id));
                    h.assertBlockPresent(Blocks.AIR, AT);
                    Mob golem = scene.golem();
                    equal(h, "brass thaumation:lunar breakers walker hauler", parts(golem));
                    equal(h, scene.player.getUUID(), ((IGolemAPI) golem).ownerIdentity().orElseThrow());
                    equal(h, Direction.WEST, golem.getDirection());
                    equal(h, golem.getMaxHealth(), golem.getHealth());
                    equal(h, 2L, scene.hands().stream().filter(s -> !s.isEmpty()).count());
                    equal(h, before, scene.things());
                    equal(h, scene.id, LunarHead.memory(golem).number());
                    h.assertTrue(!GolemProperties.of(((IGolemAPI) golem).properties()).isKnownBy(PlayerResearchAccess.of(scene.player)),
                            "a Golem Press would make one too");
                })
                .thenWaitUntil(() -> {
                    equal(h, "true false Mona\ntrue true Mona\n", Minds.said(scene.server, scene.id));
                    equal(h, 1L, Minds.running(scene.server, scene.id));
                    equal(h, h.absolutePos(AT), scene.golem().getRestrictCenter());
                })
                .thenExecute(() -> equal(h, before, scene.things()))
                .thenSucceed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void toolsBecomeArms(GameTestHelper h) {
        record Case(boolean fighter, String left, String right, String arms, String dropped) {
        }
        for (Case c : List.of(
                new Case(true, "minecraft:diamond_sword", "minecraft:diamond_axe", "breakers", "minecraft:diamond_sword"),
                new Case(false, "minecraft:diamond_shovel", "minecraft:diamond_pickaxe", "breakers", "minecraft:diamond_pickaxe"),
                new Case(true, "minecraft:diamond_sword", "minecraft:diamond_hoe", "claws", "minecraft:diamond_hoe"),
                new Case(false, "minecraft:diamond_sword", null, "basic", "minecraft:diamond_sword"),
                new Case(false, null, "minecraft:diamond_hoe", "basic", "minecraft:diamond_hoe"),
                new Case(false, null, null, "basic", null))) {
            Scene scene = new Scene(h, "turtle_normal", (c.left == null ? "" : upgrade("Left", c.left))
                    + (c.right == null ? "" : upgrade("Right", c.right)), "");
            if (c.fighter) {
                ResearchTests.learned(scene.player, "golem_combat_adv");
            }
            equal(h, 1, scene.dust());
            equal(h, "iron thaumation:lunar " + c.arms + " walker hauler", parts(scene.golem()));
            equal(h, c.dropped == null ? Map.of() : Map.of(c.dropped, 1), scene.things());
            scene.golem().discard();
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
        h.succeed();
    }

    /** One that nobody has switched on has no number yet, but may have a label. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void aNewTurtleUnderWater(GameTestHelper h) {
        Scene scene = new Scene(h, "turtle_normal", "", "");
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, block("turtle_normal").defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        equal(h, 1, scene.dust());
        h.assertTrue(h.getLevel().getFluidState(h.absolutePos(AT)).is(Fluids.WATER), "the water went with the turtle");
        h.succeedWhen(() -> {
            int number = LunarHead.memory(scene.golem()).number();
            h.assertTrue(number >= 0 && number != scene.id, "number " + number);
        });
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void usesNoDustWhenItCannot(GameTestHelper h) {
        Scene scene = new Scene(h, "turtle_normal", upgrade("Left", "minecraft:diamond_pickaxe"), "").fill();
        Map<String, Integer> before = scene.things();
        AABB here = h.getBounds();

        PlayerResearchAccess.of(scene.player).forget(RESEARCH);
        scene.dust();
        scene.nothingHappened(before);
        scene.finish();

        during((BlockEvent.BreakEvent e) -> e.setCanceled(e.isCanceled() || here.contains(Vec3.atCenterOf(e.getPos()))),
                BlockEvent.BreakEvent.class, scene::dust);
        scene.nothingHappened(before);

        during((EntityJoinLevelEvent e) -> {
            if (e.getEntity() instanceof IGolemAPI && here.contains(e.getEntity().position())) {
                e.setCanceled(true);
            }
        }, EntityJoinLevelEvent.class, scene::dust);
        scene.nothingHappened(before);

        CompoundTag saved = h.getBlockEntity(AT).saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putString("Lock", "secret");
        h.getBlockEntity(AT).loadWithComponents(saved, h.getLevel().registryAccess());
        scene.dust();
        scene.nothingHappened(before);

        saved.remove("Lock");
        h.getBlockEntity(AT).loadWithComponents(saved, h.getLevel().registryAccess());
        equal(h, 1, scene.dust());
        h.succeed();
    }

    /** As an ordinary player would: a box, two moons, and then a note on golems. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void readingIsEarnedStepByStep(GameTestHelper h) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        ResourceLocation moon = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "moons_tongue");
        h.assertTrue(!ResearchManager.unlock(player, moon), "the moon spoke before its category");
        ResearchTests.learned(player, "mind_clockwork", "golem_breaker");
        ResourceLocation base = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "base_thaumation");
        PlayerResearchAccess.of(player).learn(base);
        ResearchManager.complete(player, base);

        h.assertTrue(!ResearchManager.unlock(player, moon), "the moon spoke to one who cannot take notes of it");
        ResearchTests.learned(player, "nodes");
        h.assertTrue(ResearchManager.unlock(player, moon), "could not start " + moon);
        h.assertTrue(!ResearchManager.unlock(player, RESEARCH), "golems read before the moon spoke");
        player.getInventory().add(moon(CelestialBody.MOON_1));
        player.getInventory().add(moon(CelestialBody.MOON_3));
        player.getInventory().add(moon(CelestialBody.SUN));
        h.setBlock(AT, block("computer_normal"));
        ScanningManager.scanSilently(player, List.of(new ScannedBlock(h.absolutePos(AT))));
        ResearchTests.stuck(h, player, moon);
        player.getInventory().add(moon(CelestialBody.MOON_5));
        PlayerResearchAccess.of(player).forget(SEEN);
        ResearchTests.stuck(h, player, moon);
        ScanningManager.scanSilently(player, List.of(new ScannedStack(new ItemStack(item("computercraft:computer_advanced")))));
        ResearchTests.advance(h, player, moon);
        ResearchTests.done(h, player, moon);
        equal(h, 2, player.getInventory().countItem(item("thaumaturge:celestial_notes")));

        h.assertTrue(!ResearchManager.unlock(player, RESEARCH), "golems read before a mind woke");
        ResourceLocation mind = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "lunar_mind");
        h.assertTrue(!ResearchManager.unlock(player, mind), "a mind woke without the Essentia Engine");
        ResourceLocation engine = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "essentia_engine");
        PlayerResearchAccess.of(player).learn(engine);
        ResearchManager.complete(player, engine);
        h.assertTrue(ResearchManager.unlock(player, mind), "could not start " + mind);
        ResearchTests.stuck(h, player, mind);
        PlayerResearchAccess.of(player).learn(ResearchNoteData.learnKey(mind, 0));
        for (var aspect : List.of(TTAspects.COGNITIO, TTAspects.PERMUTATIO, TTAspects.AURAM)) {
            ResearchTests.discover(h, player, aspect);
        }
        ResearchTests.advance(h, player, mind);
        ResearchTests.done(h, player, mind);

        h.assertTrue(!ResearchManager.unlock(player, RESEARCH), "a brass golem for one who knows no brass");
        ResearchTests.learned(player, "mat_stud_brass");
        h.assertTrue(ResearchManager.unlock(player, RESEARCH), "could not start " + RESEARCH);
        PlayerResearchAccess.of(player).learn(ResearchNoteData.learnKey(RESEARCH, 0));
        ResearchTests.stuck(h, player, RESEARCH);
        player.getInventory().add(ResearchTests.phial(h, TTAspects.MOTUS));
        ResearchTests.stuck(h, player, RESEARCH);
        for (var aspect : List.of(TTAspects.COGNITIO, TTAspects.MOTUS, TTAspects.MACHINA)) {
            ResearchTests.discover(h, player, aspect);
        }
        ResearchTests.advance(h, player, RESEARCH);
        ResearchTests.done(h, player, RESEARCH);
        h.succeed();
    }

    private static final ResourceLocation SEEN = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "scanned/computer");

    private static ItemStack moon(CelestialBody body) {
        return CelestialNotesItem.stackOf(body);
    }

    /** A storm opens to nothing but streams and hands. If it ever does, whether computers may look inside is a choice to make. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH, timeoutTicks = PATIENCE)
    public static void anOrdinaryComputerSeesAChestButNotAStorm(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, AT);
        net.storm().contents().vault().insert(ItemKey.of(new ItemStack(Items.DIAMOND)), 64, false);
        MinecraftServer server = h.getLevel().getServer();
        int id = ComputerCraftAPI.createUniqueNumberedSaveDir(server, "computer");
        Minds.write(server, id, "startup.lua", Minds.SAY
                + "sleep(1) for _, side in ipairs(peripheral.getNames()) do say(peripheral.getType(side)) end say('end')");
        h.setBlock(AT.east(2), Blocks.CHEST);
        h.setBlock(AT.east(), block("computer_advanced"));
        CompoundTag tag = new CompoundTag();
        tag.putInt("ComputerId", id);
        tag.putBoolean("On", true);
        h.getBlockEntity(AT.east()).loadWithComponents(tag, h.getLevel().registryAccess());
        h.succeedWhen(() -> equal(h, "minecraft:chest inventory\nend\n", Minds.said(server, id)));
    }

    static <E extends Event> void during(Consumer<E> listener, Class<E> type, Runnable run) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, listener);
        try {
            run.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }
}
