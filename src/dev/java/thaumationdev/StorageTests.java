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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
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
    public static void neverLosesOrCopies(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        RandomSource r = RandomSource.create(1);
        Map<ItemKey, Long> model = new HashMap<>();
        for (int i = 0; i < 20000; i++) {
            List<Vault.Entry<ItemKey>> kinds = storm.contents().vault().entries();
            if (kinds.isEmpty() || r.nextInt(5) < 3) {
                ItemStack in = new ItemStack(BuiltInRegistries.ITEM.byId(1 + r.nextInt(30)));
                in.setCount(1 + r.nextInt(in.getMaxStackSize()));
                if (r.nextBoolean()) {
                    in.set(DataComponents.CUSTOM_NAME, Component.literal("n" + r.nextInt(3)));
                }
                ItemStack before = in.copy();
                int stored = in.getCount() - storm.insert(in).getCount();
                h.assertTrue(ItemStack.matches(before, in), "insert changed the caller's stack");
                if (stored > 0) {
                    model.merge(ItemKey.of(in), (long) stored, Long::sum);
                }
            } else {
                ItemStack out = storm.extract(kinds.get(r.nextInt(kinds.size())).id(), 1 + r.nextInt(100));
                h.assertTrue(!out.isEmpty() && out.getCount() <= out.getMaxStackSize(), "took " + out);
                model.computeIfPresent(ItemKey.of(out), (k, n) -> n == out.getCount() ? null : n - out.getCount());
            }
            h.assertTrue(storm.contents().vault().kinds() <= 64 && storm.contents().vault().total() <= 8192, "over the limits");
        }
        equal(h, model, counts(storm.contents()));
        h.succeed();
    }

    /** The same item with other data is another kind. */
    @GameTest(template = "empty")
    public static void limitsComeFromTheConfig(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        for (int i = 0; i < 64; i++) {
            h.assertTrue(storm.insert(named(Items.STICK, i)).isEmpty(), "refused kind " + i);
        }
        equal(h, 1, storm.insert(named(Items.STICK, 64)).getCount());
        for (int left = 8192 - 64; left > 0; left -= 64) {
            equal(h, Math.max(0, 64 - left), storm.insert(named(Items.STICK, 0).copyWithCount(64)).getCount());
        }
        equal(h, 1, storm.insert(named(Items.STICK, 0)).getCount());
        equal(h, 8192L, storm.contents().vault().total());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void takesAtMostAStackOfAHugePile(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        storm.contents().vault().restore(ItemKey.of(new ItemStack(Items.DIRT)), 5_000_000_000L);
        equal(h, 64, storm.extract(storm.contents().vault().entries().getFirst().id(), Integer.MAX_VALUE).getCount());
        equal(h, 4_999_999_936L, storm.contents().vault().total());
        equal(h, 1, storm.insert(new ItemStack(Items.DIRT)).getCount());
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
        StormContents copy = new StormContents(storm.contents().vault()::limits);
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
        ItemStack rest = storm.insert(box);
        h.assertTrue(ItemStack.matches(box, rest), "item should come back unchanged");
        h.assertTrue(storm.contents().isEmpty(), "stored an item that can't be saved");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void handsPutIn(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 40));
        h.useBlock(POS, player);
        h.assertTrue(player.getMainHandItem().isEmpty(), "item still in hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 40));
        h.useBlock(POS, player);
        equal(h, 80L, storm.contents().vault().total());
        h.succeed();
    }

    /** Work that does itself must be paid for, and nothing can be paid yet. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hoppersGetNothing(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        h.setBlock(POS.above(), Blocks.HOPPER);
        HopperBlockEntity hopper = h.getBlockEntity(POS.above());
        hopper.setItem(0, new ItemStack(Items.APPLE, 5));
        h.runAfterDelay(40, () -> {
            h.assertTrue(storm.contents().isEmpty(), "a hopper filled the storm");
            equal(h, 5, hopper.getItem(0).getCount());
            h.succeed();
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
    public static void playersCannotBreakAStormThatHoldsAnything(GameTestHelper h) {
        EddyHeartBlockEntity storm = place(h, POS);
        ServerPlayer player = player(h, GameType.SURVIVAL);
        h.assertTrue(h.getBlockState(POS).getDestroyProgress(player, h.getLevel(), h.absolutePos(POS)) > 0, "an empty storm can't be mined");
        storm.insert(new ItemStack(Items.EMERALD, 9));
        equal(h, 0f, h.getBlockState(POS).getDestroyProgress(player, h.getLevel(), h.absolutePos(POS)));
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            h.assertTrue(!playerBreaks(h, mode), mode + " broke it");
            equal(h, 9L, storm(h, POS).contents().vault().total());
            h.assertTrue(drops(h).isEmpty(), mode + " left a drop");
        }
        storm.extract(storm.contents().vault().entries().getFirst().id(), 9);
        h.assertTrue(playerBreaks(h, GameType.SURVIVAL), "could not break an empty storm");
        h.assertBlockPresent(Blocks.AIR, POS);
        equal(h, 1, drops(h).size());
        h.killAllEntities();
        h.succeed();
    }

    /** No player can break a full storm, but commands and other mods still can. */
    @GameTest(template = "empty")
    public static void everyWayToBreakDropsOnce(GameTestHelper h) {
        Map<String, Runnable> ways = Map.of(
                "explosion", () -> h.getLevel().getBlockState(h.absolutePos(POS)).onBlockExploded(h.getLevel(), h.absolutePos(POS),
                        new Explosion(h.getLevel(), null, 0, 0, 0, 4, false, Explosion.BlockInteraction.DESTROY)),
                "replaced", () -> h.setBlock(POS, Blocks.STONE),
                "destroyed without drops", () -> h.getLevel().destroyBlock(h.absolutePos(POS), false));
        ways.forEach((name, way) -> {
            h.killAllEntities();
            h.setBlock(POS, Blocks.AIR);
            EddyHeartBlockEntity storm = place(h, POS);
            storm.insert(new ItemStack(Items.EMERALD, 9));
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
        storm.insert(new ItemStack(Items.EMERALD, 9));
        Vec3 at = h.absoluteVec(POS.getCenter());
        h.getLevel().explode(null, at.x, at.y, at.z, 30, Level.ExplosionInteraction.TNT);
        equal(h, 9L, storm(h, POS).contents().vault().total());
        h.assertTrue(drops(h).isEmpty(), "a storm still standing dropped something");
        h.succeed();
    }

    /** Moving one would part a Heart from its Moorings, or an Engine from its other parts. */
    @GameTest(template = "empty")
    public static void blockMoversLeaveItAlone(GameTestHelper h) {
        for (String tag : List.of("c:relocation_not_supported", "thaumaturgictinkerer:dislocator_immovable", "buildinggadgets2:deny")) {
            for (Block block : List.of(Thaumation.EDDY_HEART.get(), Thaumation.BRASS_MOORING.get(), Thaumation.RUNED_MOORING.get(), Thaumation.ESSENTIA_ENGINE.get())) {
                h.assertTrue(block.defaultBlockState().is(BlockTags.create(ResourceLocation.parse(tag))), block + " is not in " + tag);
            }
        }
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
        place(h, POS).insert(new ItemStack(Items.GOLD_INGOT, 3));
        ItemStack inner = breakAndCollect(h, POS);
        place(h, POS).insert(inner);
        ItemStack outer = breakAndCollect(h, POS);
        replace(h, POS, outer);
        replace(h, OTHER, storm(h, POS).extract(storm(h, POS).contents().vault().entries().getFirst().id(), 1));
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

    static ItemStack named(Item item, int name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("n" + name));
        return stack;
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

    /** The framework's own mock players have no connection, and Curios sends them packets. */
    static ServerPlayer player(GameTestHelper h, GameType mode) {
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "tester"));
        player.setGameMode(mode);
        return player;
    }

    private static boolean playerBreaks(GameTestHelper h, GameType mode) {
        ServerPlayer player = player(h, mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        return player.gameMode.destroyBlock(h.absolutePos(POS));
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

    static void equal(GameTestHelper h, Object expected, Object actual) {
        h.assertTrue(java.util.Objects.equals(expected, actual), expected instanceof Map<?, ?> m
                ? "contents differ: " + m.size() + " kinds expected, " + ((Map<?, ?>) actual).size() + " found"
                : "expected " + expected + " but got " + actual);
    }
}
