package thaumationdev;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import thaumation.Thaumation;
import thaumation.block.BrassMooringBlock;
import thaumation.block.EddyHeartBlockEntity;
import thaumation.calling.Calling;
import thaumation.storage.StormState;

/** Sleeping storms and the Calling for scripts. */
final class Callings {
    private Callings() {
    }

    private static EddyHeartBlockEntity storm(ServerLevel level, BlockPos heart) {
        return (EddyHeartBlockEntity) level.getBlockEntity(heart);
    }

    /** Full of Ordo and of brass, unless the words say "vacuos" or "runed". */
    static void mooring(ServerLevel level, BlockPos pos, List<String> words) {
        BrassMooringBlock block = words.contains("runed") ? Thaumation.RUNED_MOORING.get() : Thaumation.BRASS_MOORING.get();
        ItemStack item = new ItemStack(block);
        item.set(Thaumation.DRUNK.get(), words.contains("vacuos") ? MooringTests.VACUOS : MooringTests.ORDO);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        level.getBlockEntity(pos).applyComponentsFromItemStack(item);
        block.setPlacedBy(level, pos, level.getBlockState(pos), level.players().getFirst(), item);
    }

    static void become(ServerLevel level, BlockPos heart, String rank, String phase) {
        storm(level, heart).become(new StormState(StormState.Rank.valueOf(rank.toUpperCase()), StormState.Phase.valueOf(phase.toUpperCase())));
    }

    static void begin(ServerLevel level, BlockPos heart) {
        ServerPlayer player = level.players().getFirst();
        GyreTests.teach(player, 1);
        Calling.touchHeart(player, storm(level, heart));
        if (storm(level, heart).calling() == null) {
            throw new IllegalStateException("no Calling began");
        }
    }

    /** Whether a Mooring was there to be touched. */
    static boolean answer(ServerLevel level, BlockPos heart) {
        List<BlockPos> pulled = storm(level, heart).pulled();
        return !pulled.isEmpty() && Calling.touchMooring(level.players().getFirst(), pulled.getFirst());
    }
}
