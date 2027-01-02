package thaumationdev;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import thaumation.Thaumation;
import thaumation.block.Sightline;
import thaumation.Permission;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.stream.Choice;
import thaumation.stream.Sigil;
import thaumation.stream.SpoutBlock;
import thaumation.stream.SpoutBlockEntity;
import thaumation.stream.Wand;
import thaumation.storage.ItemKey;

/** Builds streams for the scripts. */
final class Flows {
    private Flows() {
    }

    static void jar(ServerLevel level, BlockPos pos, String aspect) {
        level.setBlockAndUpdate(pos, TTBlocks.JAR_NORMAL.get().defaultBlockState());
        var holder = Aspects.resolve(level, ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(aspect)));
        EssentiaAccess.conduit(level, pos, Direction.UP).insert(holder, 250, Direction.UP, false);
    }

    /** facing sigil amount choices; a choice with "@" before it is an aspect. */
    static void spout(ServerLevel level, BlockPos pos, String[] words) {
        ServerPlayer player = level.players().getFirst();
        Direction facing = Direction.byName(words[0]);
        level.setBlockAndUpdate(pos, Thaumation.SPOUT.get().defaultBlockState().setValue(SpoutBlock.FACING, facing));
        SpoutBlockEntity spout = (SpoutBlockEntity) level.getBlockEntity(pos);
        if (words[1].equals("none")) {
            return;
        }
        List<Choice> choices = new ArrayList<>();
        for (int i = 3; i < words.length; i++) {
            choices.add(words[i].startsWith("@")
                    ? Choice.of(Aspects.resolve(level, ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(words[i].substring(1)))))
                    : Choice.of(ItemKey.of(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(words[i]))))));
        }
        spout.setSigil(player, Sigil.valueOf(words[1].toUpperCase(Locale.ROOT)));
        spout.setChoices(player, choices);
        spout.setAmount(player, Integer.parseInt(words[2]));
    }

    static void why(ServerLevel level, BlockPos pos) {
        SpoutBlockEntity spout = (SpoutBlockEntity) level.getBlockEntity(pos);
        var streams = storm(level, pos).streams();
        LogUtils.getLogger().info("SCRIPT {} waits for {}, {} on their way, thirsty {}", spout.sigil(), spout.waitsFor(), streams.traffic().journeys().size(), streams.thirsty());
    }

    static void count(ServerLevel level, BlockPos heart, String item) {
        Item wanted = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
        EddyHeartBlockEntity storm = (EddyHeartBlockEntity) level.getBlockEntity(heart);
        long stored = storm.contents().vault().entries().stream().filter(e -> e.key().toStack(1).is(wanted)).mapToLong(e -> e.count()).sum();
        long moving = storm.streams().traffic().journeys().stream().filter(j -> j.item().toStack(1).is(wanted)).mapToLong(j -> j.count()).sum();
        long held = 0;
        for (BlockPos pos : BlockPos.betweenClosed(heart.offset(-10, -10, -10), heart.offset(10, 10, 10))) {
            if (level.getBlockEntity(pos) instanceof Container container) {
                held += container.countItem(wanted);
            } else if (!pos.equals(heart) && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) instanceof IItemHandler chest) {
                held += IntStream.range(0, chest.getSlots()).mapToObj(chest::getStackInSlot).filter(s -> s.is(wanted)).mapToInt(ItemStack::getCount).sum();
            }
        }
        LogUtils.getLogger().info("SCRIPT count {}: {} in all, {} in the storm, {} on their way, {} in containers", item, stored + moving + held, stored, moving, held);
    }

    /** Six Rings wind a stream of some eighty blocks between the Heart and ten barrels; without Motus that is minutes of travel. */
    static void crowd(ServerLevel level, BlockPos heart) {
        level.setBlockAndUpdate(heart, Thaumation.EDDY_HEART.get().defaultBlockState());
        BlockPos before = heart;
        for (int i = 0; i < 6; i++) {
            BlockPos ring = heart.offset(i % 2 == 0 ? 7 : -7, 4 + i, i % 2);
            level.setBlockAndUpdate(ring, Thaumation.STREAM_RING.get().defaultBlockState());
            join(level, words(before, ring));
            before = ring;
        }
        for (int i = 0; i < 10; i++) {
            BlockPos spout = heart.offset(i - 11, 0, 4);
            level.setBlockAndUpdate(spout.south(), Blocks.BARREL.defaultBlockState());
            Breezes.stock(level, spout.south(), "minecraft:wooden_sword", 27);
            spout(level, spout, new String[] {"south", "draw", "0"});
            join(level, words(before, spout));
        }
    }

    /** Joins each place to the one after it, as a wand does. */
    static void join(ServerLevel level, String[] words) {
        ServerPlayer player = level.players().getFirst();
        EddyHeartBlockEntity storm = storm(level, Hands.pos(words, 0));
        for (int i = 0; i + 2 < words.length; i += 3) {
            BlockPos place = Hands.pos(words, i);
            Wand.touch(player, place);
            if (i > 0) {
                BlockPos before = Hands.pos(words, i - 3);
                if (!storm.streams().web().joined(before, place)) {
                    throw new IllegalStateException(before + " is not joined to " + place + ", clear: " + Sightline.clear(level, before, place)
                            + ", may: " + Permission.mayOpen(player, storm.getBlockPos()));
                }
            }
        }
    }

    private static String[] words(BlockPos from, BlockPos to) {
        return new String[] {"" + from.getX(), "" + from.getY(), "" + from.getZ(), "" + to.getX(), "" + to.getY(), "" + to.getZ()};
    }

    private static EddyHeartBlockEntity storm(ServerLevel level, BlockPos near) {
        return BlockPos.findClosestMatch(near, 16, 16, pos -> level.getBlockEntity(pos) instanceof EddyHeartBlockEntity)
                .map(pos -> (EddyHeartBlockEntity) level.getBlockEntity(pos)).orElseThrow();
    }
}
