package net.minecraft.world.level;

public interface LevelHeightAccessor {
    default public boolean isOutsideBuildHeight(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
}
