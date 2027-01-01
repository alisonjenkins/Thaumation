package net.minecraft.world.level.block;

public abstract class BaseEntityBlock extends net.minecraft.world.level.block.Block implements net.minecraft.world.level.block.EntityBlock {
    protected BaseEntityBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties a0) { super((net.minecraft.world.level.block.state.BlockBehaviour.Properties) null); }
    protected abstract com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.BaseEntityBlock> codec();
    protected net.minecraft.world.MenuProvider getMenuProvider(net.minecraft.world.level.block.state.BlockState a0, net.minecraft.world.level.Level a1, net.minecraft.core.BlockPos a2) { throw new AssertionError(); }
    protected net.minecraft.world.level.block.RenderShape getRenderShape(net.minecraft.world.level.block.state.BlockState a0) { throw new AssertionError(); }
    protected static <E extends net.minecraft.world.level.block.entity.BlockEntity, A extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<A> createTickerHelper(net.minecraft.world.level.block.entity.BlockEntityType<A> a0, net.minecraft.world.level.block.entity.BlockEntityType<E> a1, net.minecraft.world.level.block.entity.BlockEntityTicker<? super E> a2) { throw new AssertionError(); }
}
