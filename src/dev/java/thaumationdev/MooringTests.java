package thaumationdev;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.StormCommand;
import thaumation.Thaumation;
import thaumation.block.BrassMooringBlockEntity;
import thaumation.block.Drunk;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.Essence;
import thaumation.storage.Vault;

/** Each test has a height of its own, out of reach of the Hearts in other tests. */
@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class MooringTests {
    private static final Drunk ORDO = new Drunk(Essence.ORDO, 250);
    private static final Drunk VACUOS = new Drunk(Essence.VACUOS, 250);

    private MooringTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void drinksAJarThroughTubes(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 20, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        BrassMooringBlockEntity ordo = mooring(h, heart.east(2), null);
        BrassMooringBlockEntity vacuos = mooring(h, heart.west(2), null);
        for (int i = 1; i <= 2; i++) {
            h.setBlock(heart.offset(2, -i, 0), TTBlocks.TUBE.get());
            h.setBlock(heart.offset(-2, -i, 0), TTBlocks.TUBE.get());
        }
        IEssentiaConduit ordoJar = jar(h, heart.offset(2, -3, 0), TTAspects.ORDO);
        IEssentiaConduit vacuosJar = jar(h, heart.offset(-2, -3, 0), TTAspects.VACUOS);
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(ordo.drunk().amount() >= 20 && ordo.drunk().essence() == Essence.ORDO, "ordo " + ordo.drunk());
            h.assertTrue(vacuos.drunk().amount() >= 20 && vacuos.drunk().essence() == Essence.VACUOS, "vacuos " + vacuos.drunk());
            int onTheWay = 250 - ordo.drunk().amount() - ordoJar.heldAmount(Direction.UP);
            h.assertTrue(onTheWay >= 0 && onTheWay <= 2, onTheWay + " ordo lost or made");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void drinksOneWholeJarAndNoMore(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 40, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        EddyHeartBlockEntity storm = h.getBlockEntity(heart);
        BrassMooringBlockEntity mooring = mooring(h, heart.east(2), null);
        IEssentiaConduit jar = jar(h, heart.offset(2, -1, 0), TTAspects.ORDO);
        StorageTests.equal(h, new Vault.Limits(64, 8192), storm.limits());
        h.startSequence().thenWaitUntil(() -> StorageTests.equal(h, ORDO, mooring.drunk()))
                .thenExecute(() -> {
                    StorageTests.equal(h, 0, jar.heldAmount(Direction.UP));
                    StorageTests.equal(h, new Vault.Limits(112, 8192), storm.limits());
                    jar(h, heart.offset(2, -1, 0), TTAspects.ORDO);
                }).thenIdle(20).thenExecute(() -> {
                    StorageTests.equal(h, 250, jar.heldAmount(Direction.UP));
                    Holder<IAspect> ordo = aspect(h, TTAspects.ORDO);
                    for (Direction side : Direction.values()) {
                        StorageTests.equal(h, 0, mooring.extract(ordo, 1, side, false));
                    }
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void leavesOtherEssentiaAlone(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 60, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        BrassMooringBlockEntity mooring = mooring(h, heart.east(2), null);
        IEssentiaConduit jar = jar(h, heart.offset(2, -1, 0), TTAspects.IGNIS);
        h.runAfterDelay(150, () -> {
            StorageTests.equal(h, 250, jar.heldAmount(Direction.UP));
            StorageTests.equal(h, Drunk.NOTHING, mooring.drunk());
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void poursFromTheHand(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 80, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        BrassMooringBlockEntity mooring = mooring(h, heart.east(2), null);
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        ItemStack phial = new ItemStack(TTItems.PHIAL.get());
        phial = phial.getCapability(EssentiaCapabilities.ITEM_STORAGE).insert(aspect(h, TTAspects.VACUOS), 10).resultingStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, phial.copyWithCount(3));
        use(h, player, heart.east(2));
        StorageTests.equal(h, new Drunk(Essence.VACUOS, 10), mooring.drunk());
        StorageTests.equal(h, 2, player.getMainHandItem().getCount());

        ItemStack jar = new ItemStack(TTBlocks.JAR_NORMAL.get());
        ItemStack wrong = jar.copy().getCapability(EssentiaCapabilities.ITEM_STORAGE).insert(aspect(h, TTAspects.ORDO), 250).resultingStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, wrong.copy());
        use(h, player, heart.east(2));
        h.assertTrue(ItemStack.matches(wrong, player.getMainHandItem()), "the wrong jar changed");
        ItemStack right = jar.copy().getCapability(EssentiaCapabilities.ITEM_STORAGE).insert(aspect(h, TTAspects.VACUOS), 250).resultingStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, right);
        use(h, player, heart.east(2));
        StorageTests.equal(h, VACUOS, mooring.drunk());
        StorageTests.equal(h, 10, player.getMainHandItem().getCapability(EssentiaCapabilities.ITEM_STORAGE).contents().totalAmount());
        StorageTests.equal(h, new Vault.Limits(64, 16384), h.<EddyHeartBlockEntity>getBlockEntity(heart).limits());
        h.succeed();
    }

    /** Two Ordo Moorings: the storm needs one of them for a 65th kind, and both for a 113th. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void staysWhileItsRoomIsInUse(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 100, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        EddyHeartBlockEntity storm = h.getBlockEntity(heart);
        mooring(h, heart.east(2), ORDO);
        mooring(h, heart.west(2), ORDO);
        StorageTests.equal(h, 160, storm.limits().kinds());
        for (int i = 0; i < 113; i++) {
            h.assertTrue(storm.insert(StorageTests.named(Items.STICK, i)).isEmpty(), "refused kind " + i);
        }
        for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
            h.assertTrue(!breaks(h, heart.east(2), mode) && !breaks(h, heart.west(2), mode), mode + " took one in use");
        }
        storm.extract(storm.contents().vault().entries().getFirst().id(), 1);
        h.assertTrue(breaks(h, heart.east(2), GameType.SURVIVAL), "could not take the spare one");
        StorageTests.equal(h, 112, storm.limits().kinds());
        h.assertTrue(!breaks(h, heart.west(2), GameType.SURVIVAL), "took the last one in use");

        List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(heart)).inflate(5));
        StorageTests.equal(h, 1, drops.size());
        StorageTests.equal(h, ORDO, drops.getFirst().getItem().get(Thaumation.DRUNK.get()));
        drops.forEach(ItemEntity::discard);

        h.setBlock(heart.west(2), Blocks.AIR);
        StorageTests.equal(h, 64, storm.limits().kinds());
        StorageTests.equal(h, 112, storm.contents().vault().kinds());
        StorageTests.equal(h, 1, storm.insert(StorageTests.named(Items.STICK, 500)).getCount());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void oneHeartHoldsFour(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 120, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        EddyHeartBlockEntity storm = h.getBlockEntity(heart);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            h.assertTrue(mooring(h, heart.relative(side, 2), VACUOS).heart() != null, side + " was not tied");
        }
        h.assertTrue(mooring(h, heart.above(3), VACUOS).heart() == null, "a fifth was tied");
        StorageTests.equal(h, new Vault.Limits(64, 8192 * 5), storm.limits());
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void needsAHeartInReachAndAClearLine(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 140, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        h.assertTrue(mooring(h, heart.above(8), ORDO).heart() != null, "8 blocks is too far");
        h.assertTrue(mooring(h, heart.below(9), ORDO).heart() == null, "9 blocks is near enough");
        h.setBlock(heart.east(1), Blocks.STONE);
        BrassMooringBlockEntity behind = mooring(h, heart.east(3), ORDO);
        h.assertTrue(behind.heart() == null, "tied through stone");
        h.setBlock(heart.east(1), Blocks.AIR);
        h.succeedWhen(() -> h.assertTrue(behind.heart() != null, "not tied once the way was clear"));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void remembersItsMooringsWhenSaved(GameTestHelper h) {
        BlockPos heart = new BlockPos(2, 160, 2);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        mooring(h, heart.east(2), ORDO);
        EddyHeartBlockEntity storm = h.getBlockEntity(heart);
        for (int i = 0; i < 112; i++) {
            storm.insert(StorageTests.named(Items.STICK, i));
        }
        reload(h, heart);
        reload(h, heart.east(2));
        EddyHeartBlockEntity again = h.getBlockEntity(heart);
        StorageTests.equal(h, 112, again.contents().vault().kinds());
        StorageTests.equal(h, 112, again.limits().kinds());
        h.runAfterDelay(45, () -> {
            StorageTests.equal(h, 112, again.limits().kinds());
            h.assertTrue(!breaks(h, heart.east(2), GameType.SURVIVAL), "took one in use after loading");
            h.succeed();
        });
    }

    /** The limits can shrink under a storm, by the config or a lost Mooring; nothing may be dropped for it. */
    @GameTest(template = "empty")
    public static void keepsMoreThanItsLimitsWhenSaved(GameTestHelper h) {
        BlockPos heart = new BlockPos(1, 1, 1);
        h.setBlock(heart, Thaumation.EDDY_HEART.get());
        StormCommand.fill(h.<EddyHeartBlockEntity>getBlockEntity(heart), 100);
        reload(h, heart);
        EddyHeartBlockEntity storm = h.getBlockEntity(heart);
        StorageTests.equal(h, 100, storm.contents().vault().kinds());
        ItemStack extra = StorageTests.named(Items.STICK, 1);
        StorageTests.equal(h, 1, storm.insert(extra.copy()).getCount());
        StorageTests.equal(h, 100L, storm.contents().vault().total());
        h.succeed();
    }

    /** Replaces the block entity by what would be read from disk. */
    private static void reload(GameTestHelper h, BlockPos pos) {
        var old = h.getBlockEntity(pos);
        CompoundTag saved = old.saveWithFullMetadata(h.getLevel().registryAccess());
        var fresh = BlockEntity.loadStatic(
                h.absolutePos(pos), h.getBlockState(pos), saved, h.getLevel().registryAccess());
        h.getLevel().setBlockEntity(fresh);
    }

    private static boolean breaks(GameTestHelper h, BlockPos pos, GameType mode) {
        ServerPlayer player = StorageTests.player(h, mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        return player.gameMode.destroyBlock(h.absolutePos(pos));
    }

    private static void use(GameTestHelper h, ServerPlayer player, BlockPos pos) {
        BlockPos at = h.absolutePos(pos);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    /** Placed as a player would, so it looks for a Heart at once. */
    private static BrassMooringBlockEntity mooring(GameTestHelper h, BlockPos pos, Drunk drunk) {
        ItemStack item = new ItemStack(Thaumation.BRASS_MOORING_ITEM.get());
        if (drunk != null) {
            item.set(Thaumation.DRUNK.get(), drunk);
        }
        h.setBlock(pos, Thaumation.BRASS_MOORING.get());
        BrassMooringBlockEntity mooring = h.getBlockEntity(pos);
        mooring.applyComponentsFromItemStack(item);
        Thaumation.BRASS_MOORING.get().setPlacedBy(h.getLevel(), h.absolutePos(pos), h.getBlockState(pos),
                StorageTests.player(h, GameType.SURVIVAL), item);
        return mooring;
    }

    private static IEssentiaConduit jar(GameTestHelper h, BlockPos pos, ResourceKey<IAspect> aspect) {
        h.setBlock(pos, TTBlocks.JAR_NORMAL.get());
        IEssentiaConduit jar = EssentiaAccess.conduit(h.getLevel(), h.absolutePos(pos), Direction.UP);
        StorageTests.equal(h, 250, jar.insert(aspect(h, aspect), 250, Direction.UP, false));
        return jar;
    }

    private static Holder<IAspect> aspect(GameTestHelper h, ResourceKey<IAspect> key) {
        return Aspects.resolve(h.getLevel(), key);
    }
}
