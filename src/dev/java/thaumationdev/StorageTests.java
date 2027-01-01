package thaumationdev;

import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.network.connection.ConnectionType;
import thaumation.StormCommand;
import thaumation.Thaumation;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.block.StormItemsPayload;
import thaumation.storage.ItemKey;
import thaumation.storage.StormContents;
import thaumation.storage.Vault;

@GameTestHolder(Thaumation.ID)
@PrefixGameTestTemplate(false)
public final class StorageTests {
    private static final BlockPos POS = new BlockPos(2, 1, 2);
    private static final BlockPos OTHER = new BlockPos(4, 1, 4);

    @GameTest(template = "empty")
    public static void handlerNeverLosesOrCopies(GameTestHelper h) {
        place(h, POS);
        IItemHandler items = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(POS), null);
        h.assertTrue(items != null, "no item handler");
        RandomSource r = RandomSource.create(1);
        Map<ItemKey, Long> model = new HashMap<>();
        for (int i = 0; i < 20000; i++) {
            if (r.nextInt(5) < 3) {
                ItemStack in = new ItemStack(BuiltInRegistries.ITEM.byId(1 + r.nextInt(300)));
                in.setCount(1 + r.nextInt(in.getMaxStackSize()));
                if (r.nextBoolean()) {
                    in.set(DataComponents.CUSTOM_NAME, Component.literal("n" + r.nextInt(3)));
                }
                ItemStack before = in.copy();
                equal(h, 0, items.insertItem(r.nextInt(items.getSlots()), in, false).getCount());
                h.assertTrue(ItemStack.matches(before, in), "insert changed the caller's stack");
                model.merge(ItemKey.of(in), (long) in.getCount(), Long::sum);
            } else {
                int slot = r.nextInt(items.getSlots());
                ItemStack would = items.extractItem(slot, 1 + r.nextInt(100), true);
                ItemStack out = items.extractItem(slot, would.getCount(), false);
                h.assertTrue(ItemStack.matches(would, out), "simulated extract differs");
                h.assertTrue(out.getCount() <= Math.max(1, out.getMaxStackSize()), "took more than a stack");
                if (!out.isEmpty()) {
                    model.computeIfPresent(ItemKey.of(out), (k, n) -> n == out.getCount() ? null : n - out.getCount());
                }
            }
        }
        equal(h, model, counts(storm(h, POS).contents()));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void handlerShowsHugeCounts(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        storm.contents().vault().restore(ItemKey.of(new ItemStack(Items.DIRT)), 5_000_000_000L);
        equal(h, Integer.MAX_VALUE, storm.items().getStackInSlot(0).getCount());
        equal(h, 64, storm.items().extractItem(0, Integer.MAX_VALUE, false).getCount());
        equal(h, 4_999_999_936L, storm.contents().vault().total());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyItemSurvivesSaving(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        int kinds = StormCommand.fill(storm, Integer.MAX_VALUE);
        equal(h, BuiltInRegistries.ITEM.size() - 1, kinds);
        storm.contents().vault().restore(ItemKey.of(new ItemStack(Items.DIRT)), 1L << 40);
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        CompoundTag tag = storm.saveWithFullMetadata(reg);
        StormContents copy = new StormContents();
        copy.load(tag, reg);
        equal(h, counts(storm.contents()), counts(copy));
        equal(h, 0, copy.unreadableKinds());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unknownItemsAreKept(GameTestHelper h) {
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        CompoundTag unknown = new CompoundTag();
        CompoundTag item = new CompoundTag();
        item.putString("id", "removedmod:wand");
        unknown.put("item", item);
        unknown.putLong("n", 77);
        ListTag list = new ListTag();
        list.add(unknown);
        CompoundTag tag = new CompoundTag();
        tag.put("items", list);
        EddyHeartBlockEntity storm = place(h, POS);
        storm.contents().load(tag, reg);
        storm.contents().insert(new ItemStack(Items.STICK), false, reg);
        CompoundTag saved = new CompoundTag();
        storm.contents().save(saved, reg);
        h.assertTrue(saved.getList("items", Tag.TAG_COMPOUND).contains(unknown), "unknown item was dropped on save");
        ItemStack packed = breakAndCollect(h, POS);
        replace(h, OTHER, packed);
        equal(h, 1, storm(h, OTHER).contents().unreadableKinds());
        h.succeed();
    }

    /** A count of 200 can be made by commands or mods, but the game can't save it. */
    @GameTest(template = "empty")
    public static void unsaveableItemIsRefused(GameTestHelper h) {
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT, 200))));
        EddyHeartBlockEntity storm = place(h, POS);
        ItemStack rest = storm.items().insertItem(0, box, false);
        h.assertTrue(ItemStack.matches(box, rest), "item should come back unchanged");
        h.assertTrue(storm.contents().isEmpty(), "stored an item that can't be saved");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void handsPutInAndTakeOut(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 40));
        h.useBlock(POS, player);
        h.assertTrue(player.getMainHandItem().isEmpty(), "item still in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 40));
        h.useBlock(POS, player);
        equal(h, 80L, storm.contents().vault().total());
        h.useBlock(POS, player);
        equal(h, 64, player.getMainHandItem().getCount());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.useBlock(POS, player);
        equal(h, 16, player.getMainHandItem().getCount());
        h.assertTrue(storm.contents().isEmpty(), "storm should be empty");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.useBlock(POS, player);
        h.assertTrue(player.getMainHandItem().isEmpty(), "an empty storm gave something");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void hopperFillsIt(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        h.setBlock(POS.above(), Blocks.HOPPER);
        HopperBlockEntity hopper = h.getBlockEntity(POS.above());
        hopper.setItem(0, new ItemStack(Items.APPLE, 5));
        h.succeedWhen(() -> {
            equal(h, 5L, storm.contents().vault().total());
            h.assertTrue(hopper.isEmpty(), "hopper still holds items");
        });
    }

    @GameTest(template = "empty")
    public static void breakingKeepsEverything(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        StormCommand.fill(storm, 5000);
        equal(h, 5000, storm.contents().vault().kinds());
        Map<ItemKey, Long> before = counts(storm.contents());
        ItemStack packed = breakAndCollect(h, POS);
        int bytes = packed.save(h.getLevel().registryAccess()).sizeInBytes();
        h.assertTrue(bytes < 2048, "packed item is " + bytes + " bytes");
        ItemStack copied = packed.copy();
        replace(h, OTHER, packed);
        equal(h, before, counts(storm(h, OTHER).contents()));
        replace(h, POS, copied);
        h.assertTrue(storm(h, POS).contents().isEmpty(), "a copied item copied the contents");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyWayToBreakDropsOnce(GameTestHelper h) {
        Map<String, Runnable> ways = Map.of(
                "survival player", () -> playerBreaks(h, GameType.SURVIVAL),
                "creative player", () -> playerBreaks(h, GameType.CREATIVE),
                "explosion", () -> h.getLevel().getBlockState(h.absolutePos(POS)).onBlockExploded(h.getLevel(), h.absolutePos(POS),
                        new Explosion(h.getLevel(), null, 0, 0, 0, 4, false, Explosion.BlockInteraction.DESTROY)),
                "replaced", () -> h.setBlock(POS, Blocks.STONE),
                "destroyed without drops", () -> h.getLevel().destroyBlock(h.absolutePos(POS), false));
        ways.forEach((name, way) -> {
            h.killAllEntities();
            h.setBlock(POS, Blocks.AIR);
            EddyHeartBlockEntity storm = place(h, POS);
            storm.items().insertItem(0, new ItemStack(Items.EMERALD, 9), false);
            way.run();
            List<ItemEntity> drops = drops(h);
            h.assertTrue(drops.size() == 1, name + " left " + drops.size() + " drops");
            ItemStack drop = drops.get(0).getItem();
            h.assertTrue(drop.has(Thaumation.PACKED.get()), name + " dropped an unpacked storm");
            equal(h, 9L, drop.get(Thaumation.PACKED.get()).items());
        });
        h.killAllEntities();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void survivesTnt(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        storm.items().insertItem(0, new ItemStack(Items.EMERALD, 9), false);
        Vec3 at = h.absoluteVec(POS.getCenter());
        h.getLevel().explode(null, at.x, at.y, at.z, 4, Level.ExplosionInteraction.TNT);
        equal(h, 9L, storm(h, POS).contents().vault().total());
        h.assertTrue(drops(h).isEmpty(), "a storm still standing dropped something");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void emptyStormDropsPlain(GameTestHelper h) {
        place(h, POS);
        ItemStack drop = breakAndCollect(h, POS);
        h.assertTrue(!drop.has(Thaumation.PACKED.get()), "an empty storm was packed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void stormInsideAStorm(GameTestHelper h) {
        place(h, POS).items().insertItem(0, new ItemStack(Items.GOLD_INGOT, 3), false);
        ItemStack inner = breakAndCollect(h, POS);
        place(h, POS).items().insertItem(0, inner, false);
        ItemStack outer = breakAndCollect(h, POS);
        replace(h, POS, outer);
        replace(h, OTHER, storm(h, POS).items().extractItem(0, 1, false));
        equal(h, 3L, storm(h, OTHER).contents().vault().total());
        h.succeed();
    }

    /** The chunk packet must stay small however much is stored: contents go in their own packets. */
    @GameTest(template = "empty")
    public static void chunkPacketStaysSmall(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        StormCommand.fill(storm, 5000);
        int bytes = storm.getUpdateTag(h.getLevel().registryAccess()).sizeInBytes();
        h.assertTrue(bytes < 1024, "update tag is " + bytes + " bytes");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyItemReachesTheClient(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        StormCommand.fill(storm, Integer.MAX_VALUE);
        ItemStack huge = new ItemStack(Items.PAPER);
        huge.set(DataComponents.CUSTOM_NAME, Component.literal("x".repeat(30000)));
        storm.contents().vault().restore(ItemKey.of(huge), 1);
        RegistryAccess reg = h.getLevel().registryAccess();
        List<StormItemsPayload> sent = StormItemsPayload.encode(h.absolutePos(POS), true,
                new Vault.Changes<>(storm.contents().vault().entries(), List.of()), reg);
        Map<Integer, ItemStack> got = new HashMap<>();
        int bytes = 0;
        for (StormItemsPayload p : sent) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), reg, ConnectionType.NEOFORGE);
            StormItemsPayload.STREAM_CODEC.encode(buf, p);
            h.assertTrue(buf.readableBytes() < 1 << 20, "payload of " + buf.readableBytes() + " bytes");
            bytes += buf.readableBytes();
            StormItemsPayload.STREAM_CODEC.decode(buf).forEachAdded(reg, k -> got.put(k.id(), k.stack()));
        }
        Thaumation.LOG.info("SYNC {} kinds in {} payloads, {} bytes", got.size(), sent.size(), bytes);
        equal(h, storm.contents().vault().kinds(), got.size());
        for (Vault.Entry<ItemKey> e : storm.contents().vault().entries()) {
            h.assertTrue(ItemStack.matches(e.key().toStack(1), got.get(e.id())), "client got a different " + e.key().toStack(1));
        }
        h.succeed();
    }

    private static EddyHeartBlockEntity place(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, Thaumation.EDDY_HEART.get());
        return storm(h, pos);
    }

    private static EddyHeartBlockEntity storm(GameTestHelper h, BlockPos pos) {
        return h.getBlockEntity(pos);
    }

    /** Places the item as the game does, through its block entity components. */
    private static void replace(GameTestHelper h, BlockPos pos, ItemStack packed) {
        h.setBlock(pos, Blocks.AIR);
        place(h, pos).applyComponentsFromItemStack(packed);
    }

    private static void playerBreaks(GameTestHelper h, GameType mode) {
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "breaker"));
        player.setGameMode(mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        h.assertTrue(player.gameMode.destroyBlock(h.absolutePos(POS)), "the player could not break it");
    }

    private static ItemStack breakAndCollect(GameTestHelper h, BlockPos pos) {
        h.killAllEntities();
        h.getLevel().destroyBlock(h.absolutePos(pos), true);
        List<ItemEntity> drops = drops(h);
        h.assertTrue(drops.size() == 1, "expected one drop, got " + drops.size());
        ItemStack stack = drops.get(0).getItem().copy();
        h.killAllEntities();
        return stack;
    }

    private static List<ItemEntity> drops(GameTestHelper h) {
        return h.getEntities(EntityType.ITEM, POS, 8).stream().filter(ItemEntity::isAlive).toList();
    }

    private static Map<ItemKey, Long> counts(StormContents c) {
        Map<ItemKey, Long> counts = new HashMap<>();
        for (Vault.Entry<ItemKey> e : c.vault().entries()) {
            if (counts.put(e.key(), e.count()) != null) {
                throw new IllegalStateException("kind stored twice");
            }
        }
        return counts;
    }

    private static void equal(GameTestHelper h, Object expected, Object actual) {
        h.assertTrue(expected.equals(actual), expected instanceof Map<?, ?> m
                ? "contents differ: " + m.size() + " kinds expected, " + ((Map<?, ?>) actual).size() + " found"
                : "expected " + expected + " but got " + actual);
    }
}
