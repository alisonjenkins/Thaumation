package thaumation.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class Nearby {
    private Nearby() {
    }

    /** Those of the chunks that are loaded, in no order. */
    public static List<BlockEntity> blockEntities(Level level, BlockPos middle, int reach) {
        List<BlockEntity> found = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(middle.getX() - reach); x <= SectionPos.blockToSectionCoord(middle.getX() + reach); x++) {
            for (int z = SectionPos.blockToSectionCoord(middle.getZ() - reach); z <= SectionPos.blockToSectionCoord(middle.getZ() + reach); z++) {
                if (level.hasChunk(x, z)) {
                    for (BlockEntity entity : level.getChunk(x, z).getBlockEntities().values()) {
                        if (entity.getBlockPos().closerThan(middle, reach + 0.01)) {
                            found.add(entity);
                        }
                    }
                }
            }
        }
        return found;
    }
}
