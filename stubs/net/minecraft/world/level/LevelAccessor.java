package net.minecraft.world.level;

public interface LevelAccessor extends net.minecraft.world.level.CommonLevelAccessor, net.minecraft.world.level.LevelTimeAccess {
    default public boolean hasChunk(int a0, int a1) { throw new AssertionError(); }
    public abstract net.minecraft.world.DifficultyInstance getCurrentDifficultyAt(net.minecraft.core.BlockPos a0);
}
