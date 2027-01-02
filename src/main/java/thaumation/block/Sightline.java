package thaumation.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Sightline {
    private Sightline() {
    }

    /** True if nothing solid lies on the straight line between the two blocks. What they are themselves does not matter. */
    public static boolean clear(Level level, BlockPos start, BlockPos end) {
        return clear(level, Vec3.atCenterOf(start), start, end);
    }

    /** From an eye to a block. */
    public static boolean clear(Level level, Vec3 eye, BlockPos end) {
        return clear(level, eye, BlockPos.containing(eye), end);
    }

    /** Whether looking along the line wakes no land that is put away. {@code hasChunksAt} says yes to corners in the wrong order. */
    public static boolean loaded(Level level, BlockPos a, BlockPos b) {
        return level.hasChunksAt(BlockPos.min(a, b), BlockPos.max(a, b));
    }

    private static boolean clear(Level level, Vec3 from, BlockPos start, BlockPos end) {
        Vec3 to = Vec3.atCenterOf(end);
        return BlockGetter.traverseBlocks(from, to, level, (l, pos) -> {
            boolean ignored = pos.equals(start) || pos.equals(end);
            return ignored || l.getBlockState(pos).getCollisionShape(l, pos).clip(from, to, pos) == null ? null : false;
        }, l -> true);
    }
}
