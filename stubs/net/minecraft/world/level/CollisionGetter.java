package net.minecraft.world.level;

public interface CollisionGetter extends net.minecraft.world.level.BlockGetter {
    default public boolean isUnobstructed(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.core.BlockPos a1, net.minecraft.world.phys.shapes.CollisionContext a2) { throw new AssertionError(); }
}
