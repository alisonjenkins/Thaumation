package net.minecraft.world.level.block;

public interface EntityBlock {
    default public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(net.minecraft.world.level.Level a0, net.minecraft.world.level.block.state.BlockState a1, net.minecraft.world.level.block.entity.BlockEntityType<T> a2) { throw new AssertionError(); }
    public abstract net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1);
}
