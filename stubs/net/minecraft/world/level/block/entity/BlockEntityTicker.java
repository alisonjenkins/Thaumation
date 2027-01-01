package net.minecraft.world.level.block.entity;

public interface BlockEntityTicker<T extends net.minecraft.world.level.block.entity.BlockEntity> {
    public abstract void tick(net.minecraft.world.level.Level a0, net.minecraft.core.BlockPos a1, net.minecraft.world.level.block.state.BlockState a2, T a3);
}
