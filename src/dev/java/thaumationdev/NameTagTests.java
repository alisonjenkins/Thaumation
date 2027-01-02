package thaumationdev;

import static thaumationdev.StorageTests.equal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import thaumation.engine.EssentiaEngineBlockEntity;
import thaumation.stream.SpoutBlockEntity;

/** Engines and Spouts that have names. */
@GameTestHolder("thaumation")
@PrefixGameTestTemplate(false)
public final class NameTagTests {
    private static final String BATCH = "name_tags";
    private static final BlockPos ENGINE = new BlockPos(8, 2, 8);

    private NameTagTests() {
    }

    static ItemStack tag(String name, int count) {
        ItemStack tag = new ItemStack(Items.NAME_TAG, count);
        if (name != null) {
            tag.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        return tag;
    }

    static void name(GameTestHelper h, ServerPlayer player, BlockPos at, ItemStack tag) {
        BlockPos pos = h.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, tag);
        player.setPos(Vec3.atBottomCenterOf(pos.above()));
        player.gameMode.useItemOn(player, h.getLevel(), tag, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static int tags(GameTestHelper h) {
        return h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(stack -> stack.is(Items.NAME_TAG)).mapToInt(ItemStack::getCount).sum();
    }

    /** Through any of its parts, and the tag is never lost. */
    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH)
    public static void anEngineIsNamed(GameTestHelper h) {
        ServerPlayer player = StorageTests.player(h, GameType.SURVIVAL);
        EssentiaEngineBlockEntity engine = EngineTests.place(h, ENGINE, player);
        ItemStack tags = tag("Loaves", 3);
        name(h, player, ENGINE.offset(1, 1, 1), tags);
        equal(h, 2, tags.getCount());
        equal(h, "Loaves", engine.name().getString());
        equal(h, "Loaves", engine.readout().getFirst().getString());
        name(h, player, ENGINE, tags);
        equal(h, 2, tags.getCount());
        name(h, player, ENGINE, tag(null, 1));
        equal(h, "Loaves", engine.name().getString());

        player.getInventory().clearContent();
        name(h, player, ENGINE, tag("Cakes", 1));
        equal(h, "Cakes", engine.name().getString());
        equal(h, 1, player.getInventory().countItem(Items.NAME_TAG));
        equal(h, "Loaves", player.getInventory().items.stream().filter(stack -> stack.is(Items.NAME_TAG)).findFirst().orElseThrow().getHoverName().getString());

        engine.loadWithComponents(engine.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        equal(h, "Cakes", engine.name().getString());
        equal(h, 0, tags(h));
        h.setBlock(ENGINE.above(), Blocks.AIR);
        equal(h, 1, tags(h));
        h.succeed();
    }

    @GameTest(template = "room", templateNamespace = "thaumation", batch = BATCH)
    public static void aSpoutIsNamed(GameTestHelper h) {
        StreamTests.Net net = new StreamTests.Net(h, new BlockPos(12, 3, 12));
        BlockPos at = net.spout(4, 0, 0, Direction.EAST);
        SpoutBlockEntity spout = net.spoutAt(at);
        name(h, net.player, at, tag("Larder", 1));
        equal(h, "Larder", spout.name().getString());
        equal(h, "Larder", spout.readout().getFirst().getString());
        h.assertTrue(net.player.getMainHandItem().isEmpty(), "kept the tag");
        spout.loadWithComponents(spout.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        equal(h, "Larder", spout.name().getString());
        h.setBlock(at, Blocks.AIR);
        equal(h, 1, tags(h));
        h.succeed();
    }
}
