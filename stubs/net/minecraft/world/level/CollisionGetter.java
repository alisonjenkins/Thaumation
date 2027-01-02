package net.minecraft.world.level;

public interface CollisionGetter extends net.minecraft.world.level.BlockGetter {
    default public boolean isUnobstructed(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.core.BlockPos a1, net.minecraft.world.phys.shapes.CollisionContext a2) { throw new AssertionError(); }
    default public boolean noCollision(net.minecraft.world.entity.Entity a0, net.minecraft.world.phys.AABB a1) { throw new AssertionError(); }
    default public java.lang.Iterable<net.minecraft.world.phys.shapes.VoxelShape> getBlockCollisions(net.minecraft.world.entity.Entity a0, net.minecraft.world.phys.AABB a1) { throw new AssertionError(); }
}
