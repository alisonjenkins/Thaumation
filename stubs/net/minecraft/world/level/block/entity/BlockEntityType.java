package net.minecraft.world.level.block.entity;

public class BlockEntityType<T extends net.minecraft.world.level.block.entity.BlockEntity> {
    public interface BlockEntitySupplier<T extends net.minecraft.world.level.block.entity.BlockEntity> {
        public abstract T create(net.minecraft.core.BlockPos a0, net.minecraft.world.level.block.state.BlockState a1);
    }
    public static final class Builder<T extends net.minecraft.world.level.block.entity.BlockEntity> {
        public net.minecraft.world.level.block.entity.BlockEntityType<T> build(com.mojang.datafixers.types.Type<?> a0) { throw new AssertionError(); }
        public static <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityType.Builder<T> of(net.minecraft.world.level.block.entity.BlockEntityType.BlockEntitySupplier<? extends T> a0, net.minecraft.world.level.block.Block... a1) { throw new AssertionError(); }
    }
}
