package net.minecraft.world.level;

public interface LevelWriter {
    default public boolean addFreshEntity(net.minecraft.world.entity.Entity a0) { throw new AssertionError(); }
    public abstract boolean removeBlock(net.minecraft.core.BlockPos a0, boolean a1);
}
