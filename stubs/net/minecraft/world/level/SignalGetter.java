package net.minecraft.world.level;

public interface SignalGetter extends net.minecraft.world.level.BlockGetter {
    default public boolean hasNeighborSignal(net.minecraft.core.BlockPos a0) { throw new AssertionError(); }
}
