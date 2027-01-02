package net.minecraft.world.level.block;

public abstract class HorizontalDirectionalBlock extends net.minecraft.world.level.block.Block {
    protected HorizontalDirectionalBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties a0) { super((net.minecraft.world.level.block.state.BlockBehaviour.Properties) null); }
    protected abstract com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.HorizontalDirectionalBlock> codec();
    public static net.minecraft.world.level.block.state.properties.DirectionProperty FACING;
}
