package thaumationdev;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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

    /** Joins each place to the one after it, as a wand does. */
    static void join(ServerLevel level, String[] words) {
        ServerPlayer player = level.players().getFirst();
        for (int i = 0; i + 2 < words.length; i += 3) {
            BlockPos place = Hands.pos(words, i);
            Wand.touch(player, place);
            if (i > 0) {
                BlockPos before = Hands.pos(words, i - 3);
                if (!storm(level, place).streams().web().joined(before, place)) {
                    throw new IllegalStateException(before + " is not joined to " + place + ", clear: " + Sightline.clear(level, before, place)
                            + ", may: " + Permission.mayOpen(player, storm(level, place).getBlockPos()));
                }
            }
        }
    }

    private static EddyHeartBlockEntity storm(ServerLevel level, BlockPos near) {
        return BlockPos.findClosestMatch(near, 16, 16, pos -> level.getBlockEntity(pos) instanceof EddyHeartBlockEntity)
                .map(pos -> (EddyHeartBlockEntity) level.getBlockEntity(pos)).orElseThrow();
    }
}
